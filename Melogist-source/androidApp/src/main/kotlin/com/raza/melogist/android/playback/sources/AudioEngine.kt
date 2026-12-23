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
 * time in parallel, so one dead service never costs its full timeout.
 */
class AudioEngine(
    private val sources: List<MediaSource>,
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
        for (batch in usable.chunked(RACE_SIZE)) race(batch, query)?.let { return it }
        return null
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

    private suspend fun race(
        batch: List<MediaSource>,
        query: TrackQuery,
    ): StreamHandle? =
        coroutineScope {
            val answers = Channel<StreamHandle?>(batch.size)
            val jobs = batch.map { source -> launch { answers.send(ask(source, query)) } }
            try {
                withTimeoutOrNull(RACE_TIMEOUT_MS) {
                    var winner: StreamHandle? = null
                    var remaining = batch.size
                    while (winner == null && remaining-- > 0) winner = answers.receive()
                    winner
                }
            } finally {
                jobs.forEach(Job::cancel)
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
        } catch (_: Exception) {
            null
        }

    private companion object {
        const val RACE_SIZE = 3
        const val RACE_TIMEOUT_MS = 4_000L
        const val EXPIRY_MARGIN_MS = 30_000L
        const val REJECTED_MS = 10 * 60_000L
        const val MAX_HANDLES = 200
    }
}
