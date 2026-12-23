/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.model.LyricsProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/**
 * Keeps a lyrics source out of the rotation while it is rate limited or repeatedly failing.
 *
 * Sources answer 429 with `Retry-After`; ignoring it is what gets clients blocked. A source that
 * fails [failuresBeforeCooldown] times in a row is also skipped for [failureCooldownMs], so one
 * dead host cannot add latency to every lookup. Everything expires on its own, and
 * [reset] (called when connectivity comes back) clears the state immediately.
 *
 * Wall-clock independent: deadlines are measured on a monotonic clock.
 */
class LyricsProviderCooldown(
    private val failuresBeforeCooldown: Int = 3,
    private val failureCooldownMs: Long = 120_000,
    private val defaultRetryAfterSec: Long = 60,
) {
    private val mutex = Mutex()
    private val timeOrigin = TimeSource.Monotonic.markNow()
    private val cooldownUntilMs = mutableMapOf<LyricsProvider, Long>()
    private val consecutiveFailures = mutableMapOf<LyricsProvider, Int>()

    private fun nowMs(): Long = timeOrigin.elapsedNow().inWholeMilliseconds

    /** True while this source must not be asked. */
    suspend fun isCoolingDown(provider: LyricsProvider): Boolean {
        val now = nowMs()
        return mutex.withLock {
            val until = cooldownUntilMs[provider] ?: return@withLock false
            if (until <= now) {
                cooldownUntilMs.remove(provider)
                false
            } else {
                true
            }
        }
    }

    /** Milliseconds left for a cooling source, or 0 when it may be asked. */
    suspend fun remainingCooldownMs(provider: LyricsProvider): Long {
        val now = nowMs()
        return mutex.withLock {
            val until = cooldownUntilMs[provider] ?: return@withLock 0L
            val left = until - now
            if (left <= 0) {
                cooldownUntilMs.remove(provider)
                0L
            } else {
                left
            }
        }
    }

    suspend fun recordSuccess(provider: LyricsProvider) {
        mutex.withLock {
            consecutiveFailures.remove(provider)
            cooldownUntilMs.remove(provider)
        }
    }

    /**
     * Call for any failure. [retryAfterSec] comes from the HTTP response when present and is
     * honoured exactly; otherwise the failure counter decides.
     */
    suspend fun recordFailure(
        provider: LyricsProvider,
        retryAfterSec: Long? = null,
    ) {
        val now = nowMs()
        mutex.withLock {
            if (retryAfterSec != null) {
                val seconds = retryAfterSec.coerceIn(1, 3_600)
                cooldownUntilMs[provider] = now + seconds * 1_000
                return@withLock
            }
            val failures = (consecutiveFailures[provider] ?: 0) + 1
            consecutiveFailures[provider] = failures
            if (failures >= failuresBeforeCooldown) {
                cooldownUntilMs[provider] = now + failureCooldownMs
                consecutiveFailures.remove(provider)
            }
        }
    }

    /** Rate-limit answer without a usable header: use the conservative default. */
    suspend fun recordRateLimited(
        provider: LyricsProvider,
        retryAfterSec: Long? = null,
    ) = recordFailure(provider, retryAfterSec ?: defaultRetryAfterSec)

    /** Forget every cooldown, e.g. when connectivity returns. */
    suspend fun reset() {
        mutex.withLock {
            cooldownUntilMs.clear()
            consecutiveFailures.clear()
        }
    }
}
