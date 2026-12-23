package com.raza.melogist.shared.playback

import kotlin.random.Random
import kotlin.test.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ReleasePlaybackTest {
    private class Player : SleepTimerPlayer {
        override var isAvailable = true
        override val currentPositionMs = 100L
        override val durationMs = 20100L
        override val playbackProgress = MutableStateFlow(currentPositionMs to durationMs)
        override var pauseAtEndOfMediaItems = false
        var pauses = 0
        var volume = 1f
        override fun pause() { pauses++ }
        override fun cancelCrossfadeTransition() = Unit
        override fun setSleepTimerGain(gain: Float) { check(gain in 0f..1f); volume = gain }
    }

    @Test fun timerCancelsAndRestoresGain() = runTest {
        val p = Player()
        val timer = SleepTimerController(this, p, { currentTime })
        timer.start(10000, true)
        advanceTimeBy(5000); runCurrent(); assertEquals(0.5f, p.volume)
        timer.cancel(); advanceTimeBy(6000); assertEquals(0, p.pauses); assertEquals(1f, p.volume)
        timer.start(1000, false); advanceTimeBy(1001); assertEquals(1, p.pauses); assertFalse(timer.state.value.isActive)
        timer.onDestroy()
    }

    @Test fun timerHandlesReplacementAndEndOfTrack() = runTest {
        val p = Player()
        val timer = SleepTimerController(this, p, { currentTime })
        repeat(200) { timer.start(500, true) }
        timer.start(1000, true, true); advanceTimeBy(1100)
        assertEquals(0, p.pauses); assertTrue(p.pauseAtEndOfMediaItems)
        p.playbackProgress.value = 10100L to 20100L; runCurrent(); assertEquals(0.5f, p.volume)
        timer.onEndOfMediaItem(); timer.onEndOfMediaItem(); assertEquals(1, p.pauses)
        assertFalse(p.pauseAtEndOfMediaItems); assertEquals(1f, p.volume); timer.onDestroy()
    }

    @Test fun invalidTimerIntervalAndExtremeDuration() = runTest {
        val p = Player()
        val timer = SleepTimerController(this, p, { currentTime + 1000 }, 0)
        timer.start(Long.MAX_VALUE, false); runCurrent()
        assertTrue(timer.state.value.isActive); assertEquals(0, p.pauses)
        timer.start(30, true); advanceTimeBy(31); assertEquals(1, p.pauses); timer.cancel()
    }

    @Test fun duplicateSeekIsIgnored() {
        val seek = MusicVideoSeekLifecycle()
        assertNull(seek.beginSeek()); seek.setForeground(true)
        val old = assertNotNull(seek.beginSeek()); seek.cancelSeek()
        val next = assertNotNull(seek.beginSeek()); assertFalse(seek.completeSeek(old, true)); assertTrue(seek.seekInFlight)
        assertTrue(seek.completeSeek(next, true)); assertFalse(seek.completeSeek(next, true, false)); assertTrue(seek.positionSynchronized)
        seek.setForeground(false); assertFalse(seek.positionSynchronized)
    }

    @Test fun normalizationOnlyAppliesFiniteBoosts() {
        var previous = Short.MIN_VALUE
        for (i in Short.MIN_VALUE.toInt()..Short.MAX_VALUE.toInt()) {
            val v = i.toShort()
            for (g in listOf(Float.NaN, Float.POSITIVE_INFINITY, 0f, 1f)) check(normalizationBoostPcm16(v,g) == v)
            val amplified = normalizationBoostPcm16(v, 2f)
            check(amplified >= previous)
            check(if (i >= 0) amplified >= 0 else amplified < 0)
            if (i in -14000..14000) check(amplified.toInt() == 2 * i)
            previous = amplified
        }
    }

    @Test fun positionsNeverWrap() {
        val rng = Random(219)
        repeat(50000) {
            val d = rng.nextLong(1, Long.MAX_VALUE)
            val start = rng.nextLong()
            val result = interpolatePlaybackPosition(start, rng.nextLong(), Float.fromBits(rng.nextInt()), d)
            check(result in start.coerceIn(0,d)..d)
        }
        assertEquals(60000L, correctedNativeDurationMs(60000L, 120000L))
        assertEquals(60100L, correctedNativeDurationMs(60000L, 60100L))
    }

    @Test fun muteDoesNotResumeManualPause() {
        val c = PauseOnMuteController(); var pauses = 0; var resumes = 0
        fun change(mute: Boolean, playing: Boolean) = c.onVolumeChanged(mute, true, playing, { pauses++ }, { resumes++ })
        c.reset(false); change(true,true); change(true,false); c.cancelResume(); change(false,false)
        assertEquals(1,pauses); assertEquals(0,resumes)
        change(true,true); change(false,false); change(false,false); assertEquals(1,resumes)
    }

    @Test fun watchdogResetsAtTrackChange() {
        val w = PlaybackProgressWatchdog()
        assertFalse(w.observe(1,0,50000,true,0)); assertTrue(w.observe(1,0,50000,true,12000))
        assertFalse(w.observe(1,0,50000,true,25000)); assertFalse(w.observe(2,0,50000,true,30000))
        assertFalse(w.observe(2,0,50000,false,60000)); assertFalse(w.observe(2,49999,50000,true,90000))
        assertFalse(w.observe(2,49999,50000,true,130000))
    }

    @Test fun historyAndSilenceBoundaries() {
        var now = 0L; val h = ListeningHistoryClock { now }
        h.update(true,false); now = 100; h.setHistoryPaused(true); now = 500; h.setHistoryPaused(false); now = 510
        assertEquals(110L,h.elapsedMs()); h.reset(); assertEquals(0L,h.elapsedMs())
        val det = InstantSilenceDetector(48000); repeat(95999){det.frame(0)};assertFalse(det.isSilent)
        det.frame(255); assertTrue(det.isSilent); det.frame(256); assertFalse(det.isSilent)
        assertNull(instantSilenceSeekTarget(0,15000)); assertEquals(19500L,instantSilenceSeekTarget(18000,20000))
    }

    @Test fun bufferRangesDoNotBridgeGaps() {
        val r = listOf(900L to 1200L, 250L to 400L, 100L to 260L, 300L to 250L)
        repeat(100) { assertEquals(400L,loadedPlaybackBufferEndMs(120L,2000L,r.shuffled(Random(it)))) }
        assertEquals(350L,loadedPlaybackBufferEndMs(120L,350L,r))
    }
}
