package com.ktmusic.lyrics

import com.ktmusic.lyrics.http.RateLimitedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/** One source's answer, for a "Lyrics source" picker like the one in your screenshot. */
sealed interface ProviderResult {
    val provider: LyricsProvider

    data class Found(override val provider: LyricsProvider, val lyrics: Lyrics) : ProviderResult
    data class NotFound(override val provider: LyricsProvider) : ProviderResult
    data class Failed(override val provider: LyricsProvider, val error: Throwable) : ProviderResult
    data class CoolingDown(override val provider: LyricsProvider, val retryAtMs: Long) : ProviderResult
}

/**
 * Asks sources in your order, [batchSize] at a time in parallel, and stops as soon as nothing
 * further down could give a better result. Fewer requests = you almost never hit anyone's limit.
 */
class LyricsEngine(
    val providers: List<LyricsProvider>,
    private val preferWordSync: Boolean = true,
    private val batchSize: Int = 3,
    private val cacheSize: Int = 300,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val cooldownUntil = ConcurrentHashMap<String, Long>()
    private val failures = ConcurrentHashMap<String, Int>()
    private val cache = object : LinkedHashMap<String, Lyrics?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Lyrics?>?) = size > cacheSize
    }

    /**
     * Automatic mode: the best lyrics following [order] (provider ids; leave a source out to turn it off).
     * Word-synced beats line-synced beats plain text; on a tie the source earlier in [order] wins.
     */
    suspend fun lyricsFor(query: TrackQuery, order: List<String> = providers.map { it.id }): Lyrics? {
        val key = "${query.videoId}|${query.title}|${query.artist}|${query.durationSec}|$order"
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }

        val active = order.mapNotNull { id -> providers.firstOrNull { it.id == id } }
        val target = quality(SyncType.WORD)
        var best: Lyrics? = null
        var bestRank = Int.MAX_VALUE
        var somethingFailed = false

        for (batch in active.chunked(batchSize)) {
            val useful = batch.filter { quality(it.bestSync) > quality(best) }
            if (useful.isEmpty()) continue
            val results = coroutineScope { useful.map { async { ask(it, query) } }.awaitAll() }
            for (result in results) when (result) {
                is ProviderResult.Found -> {
                    val q = quality(result.lyrics)
                    val rank = active.indexOf(result.provider)
                    if (q > quality(best) || (q == quality(best) && rank < bestRank)) {
                        best = result.lyrics
                        bestRank = rank
                    }
                }
                is ProviderResult.Failed, is ProviderResult.CoolingDown -> somethingFailed = true
                is ProviderResult.NotFound -> Unit
            }
            if (quality(best) >= target) break
        }

        // Don't cache an answer that might only be worse because a source was offline or rate limited.
        if (!somethingFailed || quality(best) >= target) synchronized(cache) { cache[key] = best }
        return best
    }

    /** Ask every source at once and emit each answer as it arrives (for the source picker). */
    fun searchAll(query: TrackQuery): Flow<ProviderResult> = channelFlow {
        providers.forEach { provider -> launch { send(ask(provider, query)) } }
    }

    /** Call when the network comes back, so sources that failed while offline are asked again. */
    fun resetCooldowns() {
        cooldownUntil.clear()
        failures.clear()
    }

    private suspend fun ask(provider: LyricsProvider, query: TrackQuery): ProviderResult {
        cooldownUntil[provider.id]?.let { if (it > clock()) return ProviderResult.CoolingDown(provider, it) }
        return try {
            val lyrics = provider.fetch(query)
            failures.remove(provider.id)
            if (lyrics == null || (lyrics.lines.isEmpty() && !lyrics.instrumental)) ProviderResult.NotFound(provider)
            else ProviderResult.Found(provider, lyrics)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RateLimitedException) {
            // Obey Retry-After (plus a little jitter); ignoring it gets apps banned.
            cooldownUntil[provider.id] = clock() + e.retryAfterSec * 1000 + Random.nextLong(250, 1500)
            ProviderResult.Failed(provider, e)
        } catch (e: Exception) {
            // Circuit breaker: after 3 failures in a row, skip a dead source for 2 minutes.
            if ((failures.merge(provider.id, 1, Int::plus) ?: 0) >= 3) {
                cooldownUntil[provider.id] = clock() + 120_000
                failures.remove(provider.id)
            }
            ProviderResult.Failed(provider, e)
        }
    }

    private fun quality(lyrics: Lyrics?): Int = when {
        lyrics == null -> 0
        lyrics.instrumental && lyrics.lines.isEmpty() -> 1
        else -> quality(lyrics.sync)
    }

    private fun quality(sync: SyncType): Int = when (sync) {
        SyncType.PLAIN -> 2
        SyncType.LINE -> 3
        SyncType.WORD -> if (preferWordSync) 4 else 3
    }
}
