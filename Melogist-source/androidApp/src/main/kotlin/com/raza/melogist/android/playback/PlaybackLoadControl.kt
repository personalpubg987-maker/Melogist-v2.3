package com.raza.melogist.android.playback

import com.raza.melogist.shared.settings.PerformancePolicy as OptPolicy
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator

private const val AUDIO_BURST_TARGET_BYTES = 4 * 1024 * 1024
private const val AUDIO_BURST_MAX_BUFFER_US = 180_000_000L
private const val AUDIO_BURST_REFILL_DURATION_US = 20_000_000L
private const val VIDEO_BUFFER_FOR_PLAYBACK_MS = 500
private const val VIDEO_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000

internal fun playbackTargetBufferBytes(hasVideo: Boolean): Int =
    if (hasVideo) {
        DefaultLoadControl.DEFAULT_VIDEO_BUFFER_SIZE_FOR_LOCAL_PLAYBACK + DefaultLoadControl.DEFAULT_AUDIO_BUFFER_SIZE
    } else {
        16 * 1024 * 1024
    }

internal fun createPlaybackLoadControl(
    bufferForPlaybackMs: Int = 1_000,
    bufferForPlaybackAfterRebufferMs: Int = 5_000,
): DefaultLoadControl = PlaybackLoadControl(bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs)

private class PlaybackLoadControl(
    bufferForPlaybackMs: Int,
    bufferForPlaybackAfterRebufferMs: Int,
) : DefaultLoadControl(
        DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
        15_000,
        15_000,
        45_000,
        45_000,
        8_000,
        bufferForPlaybackMs,
        12_000,
        bufferForPlaybackAfterRebufferMs,
        C.LENGTH_UNSET,
        false,
        false,
        if (OptPolicy.active(OptPolicy.seek)) 5000 else 0,
        false,
        emptyMap(),
    ) {
    private var audioBudget = playbackTargetBufferBytes(false)
    private var usesAudioBursts = false
    private var loadingAudioBurst = false
    private var usesVideoTracks = false

    override fun onPrepared(playerId: PlayerId) {
        usesAudioBursts = false
        loadingAudioBurst = false
        usesVideoTracks = false
        super.onPrepared(playerId)
    }

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<out ExoTrackSelection?>,
    ) {
        val windowIndex = parameters.timeline.getPeriodByUid(parameters.mediaPeriodId.periodUid, Timeline.Period()).windowIndex
        val scheme =
            parameters.timeline
                .getWindow(windowIndex, Timeline.Window())
                .mediaItem.localConfiguration
                ?.uri
                ?.scheme
        audioBudget = OptPolicy.bufferTarget(false, playbackTargetBufferBytes(false), OptPolicy.lowRam, OptPolicy.active(OptPolicy.bytes))
        usesVideoTracks = trackSelections.any { it?.trackGroup?.type == C.TRACK_TYPE_VIDEO }
        usesAudioBursts = OptPolicy.active(OptPolicy.bursts) &&
            scheme in listOf("http", "https") &&
            trackSelections.any { it?.trackGroup?.type == C.TRACK_TYPE_AUDIO } &&
            !usesVideoTracks
        loadingAudioBurst = false
        super.onTracksSelected(parameters, trackGroups, trackSelections)
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        if (super.shouldStartPlayback(parameters)) return true
        if (!usesVideoTracks) return false
        val bufferedDurationUs =
            Util.getPlayoutDurationForMediaDuration(parameters.bufferedDurationUs, parameters.playbackSpeed)
        val minBufferDurationUs =
            (if (parameters.rebuffering) VIDEO_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS else VIDEO_BUFFER_FOR_PLAYBACK_MS) * 1000L
        val targetMinBufferDurationUs =
            if (parameters.targetLiveOffsetUs != C.TIME_UNSET) {
                minOf(parameters.targetLiveOffsetUs / 2, minBufferDurationUs)
            } else {
                minBufferDurationUs
            }
        return bufferedDurationUs >= targetMinBufferDurationUs
    }

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        if (!usesAudioBursts) return super.shouldContinueLoading(parameters)
        val byteBudgetReached = getAllocator(parameters.playerId).totalBytesAllocated >= audioBudget
        val refillDurationUs =
            Util
                .getMediaDurationForPlayoutDuration(480_000_000L, parameters.playbackSpeed.coerceAtLeast(1f))
                .coerceAtMost(600_000_000L)
        loadingAudioBurst =
            when {
                byteBudgetReached || parameters.bufferedDurationUs >= 600_000_000L -> false
                parameters.bufferedDurationUs < refillDurationUs -> true
                else -> loadingAudioBurst
            }
        return loadingAudioBurst
    }

    override fun calculateTargetBufferBytes(
        parameters: LoadControl.Parameters,
        trackSelectionArray: Array<out ExoTrackSelection?>,
    ): Int = if (trackSelectionArray.any { it?.trackGroup?.type == C.TRACK_TYPE_VIDEO }) playbackTargetBufferBytes(true) else audioBudget
}
