/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.android.playback

import android.os.SystemClock
import com.raza.melogist.shared.api.lyrics.LyricsUtils
import com.raza.melogist.shared.model.LyricsEntry
import com.raza.melogist.shared.repository.LyricsRepository
import com.raza.melogist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Mirrors the synced lyrics line the player screen shows into the playback notification.
 *
 * Only lyrics already cached by the app are used: this never starts a provider lookup, never
 * touches the network and never writes to the database, so leaving it enabled cannot change how
 * lyrics are fetched, stored or rendered anywhere else. The same helpers the lyrics view uses
 * decide the current line ([LyricsUtils.findCurrentLineIndex]) and the timing offset
 * ([LyricsUtils.combinedLyricsOffsetMs]), so the notification stays in step with the UI.
 */
internal class NotificationLyricsSync(
    private val scope: CoroutineScope,
    private val lyricsRepository: LyricsRepository,
    private val currentPositionMs: () -> Long,
    private val onLineChanged: (String?) -> Unit,
) {
    private var songId: String? = null
    private var lines: List<LyricsEntry> = emptyList()
    private var offsetMs: Int = 0
    private var lastLine: String? = null
    private var loadJob: Job? = null
    private var tickJob: Job? = null
    private var lastCacheCheckMs = 0L

    fun start() {
        if (tickJob != null) return
        tickJob =
            scope.launch {
                while (isActive) {
                    tick()
                    delay(TICK_INTERVAL_MS)
                }
            }
    }

    fun stop() {
        tickJob?.cancel()
        tickJob = null
        loadJob?.cancel()
        loadJob = null
        songId = null
        lines = emptyList()
        publish(null)
    }

    /** Called when the playing song changes; null clears the line. */
    fun onSongChanged(id: String?) {
        if (id == songId) return
        songId = id
        lines = emptyList()
        offsetMs = 0
        lastCacheCheckMs = 0L
        publish(null)
        loadJob?.cancel()
        if (id == null) return
        loadJob = scope.launch { load(id) }
    }

    private suspend fun load(id: String) {
        try {
            val cached = lyricsRepository.getCachedLyrics(id)
            val parsed =
                cached
                    ?.lyrics
                    ?.takeIf { it.isNotBlank() }
                    ?.let(LyricsUtils::parseLyrics)
                    .orEmpty()
            val offset = lyricsRepository.getLyricsOffset(id)
            if (songId != id) return
            // Only line- or word-synced lyrics can follow playback; unsynced text stays off the notification.
            lines = parsed.takeIf { LyricsUtils.hasPlaybackTiming(it) }.orEmpty()
            offsetMs = offset
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // An unreadable cached row simply leaves the notification on the artist line.
        }
    }

    private fun tick() {
        val id = songId ?: return
        val now = SystemClock.elapsedRealtime()
        if (lines.isEmpty()) {
            // Lyrics cached after the track started (for example while the lyrics screen is open)
            // are picked up on a slow local re-check instead of a provider fetch.
            if (loadJob?.isActive != true && now - lastCacheCheckMs >= CACHE_RECHECK_INTERVAL_MS) {
                lastCacheCheckMs = now
                loadJob = scope.launch { load(id) }
            }
            return
        }
        val position =
            LyricsUtils.lyricsPositionForOffset(
                currentPositionMs(),
                LyricsUtils.combinedLyricsOffsetMs(offsetMs, Settings.shared.globalLyricsOffsetMs),
            )
        val index = LyricsUtils.findCurrentLineIndex(lines, position)
        val line = lines.getOrNull(index)?.text?.trim()?.takeIf { it.isNotEmpty() }
        publish(line)
    }

    private fun publish(line: String?) {
        if (line == lastLine) return
        lastLine = line
        onLineChanged(line)
    }

    private companion object {
        const val TICK_INTERVAL_MS = 400L
        const val CACHE_RECHECK_INTERVAL_MS = 5_000L
    }
}
