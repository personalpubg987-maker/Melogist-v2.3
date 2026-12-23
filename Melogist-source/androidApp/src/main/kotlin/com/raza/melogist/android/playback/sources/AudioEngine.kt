package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.RateLimitedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/** A playable address for one song or video. [expiresAtMs] is 0 when the service does not state a limit. */
data class StreamHandle(
    val url: String,
    val sourceId: String,
    val mimeType: String,
    val qualityKbps: Int? = null,
    val expiresAtMs: Long = 0L,
    val headers: Map<String, String> = emptyMap(),
    val height: Int? = null,
)

/** A service that may have a song. Null means it does not; anything thrown counts as a failure and is kept quiet. */
interface MediaSource {
    val id: String

    suspend fun resolve(query: TrackQuery): StreamHandle?
}

/**
 * Finds a song at the first service that has it. [sources] are in order of preference and asked [RACE_SIZE] at a
 * time in parallel, so one dead service never holds up the rest.
 */
class AudioEngine(
    private val sources: List<MediaSource>,
    private val log: (String) -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Key(
        val query: TrackQuery,
        val sourceId: String,
    )

    private val cooldownUntil = ConcurrentHashMap<String, Long>()
    private val rejectedUntil = ConcurrentHashMap<Key, Long>()
    private val handles =
        object : LinkedHashMap<Key, StreamHandle>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, StreamHandle>?) = size > MAX_HANDLES
        }

    suspend fun resolve(query: TrackQuery): StreamHandle? {
        val now = clock()
        val usable =
            sources.filter {
                (cooldownUntil[it.id] ?: 0L) <= now && (rejectedUntil[Key(query, it.id)] ?: 0L) <= now
            }
        for (source in usable) cached(Key(query, source.id))?.let { return it }
        return race(usable, query)
    }

    /** Playback of this handle failed or stalled: [resolve] skips its source for this song from now on. */
    fun reject(
        query: TrackQuery,
        sourceId: String,
    ) {
        val key = Key(query, sourceId)
        synchronized(handles) { handles.remove(key) }
        val now = clock()
        if (rejectedUntil.size > MAX_HANDLES) rejectedUntil.values.removeAll { it <= now }
        rejectedUntil[key] = now + REJECTED_MS
    }

    private fun cached(key: Key): StreamHandle? =
        synchronized(handles) {
            val handle = handles[key] ?: return null
            if (handle.expiresAtMs == 0L || handle.expiresAtMs - EXPIRY_MARGIN_MS > clock()) return handle
            handles.remove(key)
            null
        }

    /**
     * Asks [RACE_SIZE] sources at once and three more whenever those have all answered or [STAGGER_MS] has passed. Slow ones
     * are not cut off meanwhile: on a poor connection the first to answer may well be from the first group.
     */
    private suspend fun race(
        usable: List<MediaSource>,
        query: TrackQuery,
    ): StreamHandle? =
        withTimeoutOrNull(RACE_TIMEOUT_MS) {
            coroutineScope {
                val answers = Channel<StreamHandle?>(Channel.UNLIMITED)
                val waiting = ArrayDeque(usable)
                val jobs = mutableListOf<Job>()
                var pending = 0
                try {
                    while (true) {
                        repeat(minOf(RACE_SIZE, waiting.size)) {
                            val source = waiting.removeFirst()
                            pending++
                            jobs += launch { answers.send(ask(source, query)) }
                        }
                        val winner =
                            withTimeoutOrNull(if (waiting.isEmpty()) RACE_TIMEOUT_MS else STAGGER_MS) {
                                var found: StreamHandle? = null
                                while (found == null && pending > 0) {
                                    found = answers.receive()
                                    pending--
                                }
                                found
                            }
                        if (winner != null) return@coroutineScope winner
                        if (waiting.isEmpty()) return@coroutineScope null
                    }
                    @Suppress("UNREACHABLE_CODE")
                    null
                } finally {
                    jobs.forEach(Job::cancel)
                }
            }
        }

    private suspend fun ask(
        source: MediaSource,
        query: TrackQuery,
    ): StreamHandle? =
        try {
            source.resolve(query)?.also { synchronized(handles) { handles[Key(query, source.id)] = it } }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (limited: RateLimitedException) {
            cooldownUntil[source.id] = clock() + limited.retryAfterSec * 1_000
            null
        } catch (error: Exception) {
            log("${source.id} failed: ${error::class.simpleName} ${error.message?.take(120)}")
            null
        }

    private companion object {
        const val RACE_SIZE = 3
        const val STAGGER_MS = 2_500L
        const val RACE_TIMEOUT_MS = 15_000L
        const val EXPIRY_MARGIN_MS = 30_000L
        const val REJECTED_MS = 10 * 60_000L
        const val MAX_HANDLES = 200
    }
}
