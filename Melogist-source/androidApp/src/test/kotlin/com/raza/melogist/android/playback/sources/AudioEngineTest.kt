package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.RateLimitedException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AudioEngineTest {
    private val song = TrackQuery("Tum Hi Ho", "Arijit Singh", durationSec = 262)

    private class Fake(
        override val id: String,
        private val waitMs: Long = 0L,
        private val expiresAtMs: Long = 0L,
        private val failure: Exception? = null,
        private val has: Boolean = true,
    ) : MediaSource {
        var calls = 0

        override suspend fun resolve(query: TrackQuery): StreamHandle? {
            calls++
            delay(waitMs)
            failure?.let { throw it }
            return if (has) StreamHandle("https://$id/song", id, "audio/mpeg", expiresAtMs = expiresAtMs) else null
        }
    }

    @Test
    fun fastestOfTheFirstThreeWins() =
        runTest {
            val slow = Fake("slow", waitMs = 3_000)
            val quick = Fake("quick", waitMs = 200)
            val later = Fake("later")
            val engine = AudioEngine(listOf(slow, Fake("broken", failure = IOException("down")), quick, later), clock = { currentTime })
            assertEquals("quick", engine.resolve(song)?.sourceId)
            assertEquals(200, currentTime)
            assertEquals(0, later.calls)
        }

    @Test
    fun slowSourcesAreStillWaitedForWhileOthersJoin() =
        runTest {
            val slow = List(3) { Fake("slow$it", waitMs = 6_000) }
            assertEquals("slow0", AudioEngine(slow + Fake("without", has = false), clock = { currentTime }).resolve(song)?.sourceId)
            assertEquals(6_000, currentTime)
        }

    @Test
    fun deadSourcesFallThroughWithoutThrowing() =
        runTest {
            val dead = List(3) { Fake("dead$it", failure = IOException("down")) }
            assertEquals("last", AudioEngine(dead + Fake("last"), clock = { currentTime }).resolve(song)?.sourceId)
            assertNull(AudioEngine(dead, clock = { currentTime }).resolve(song))
        }

    @Test
    fun rejectedSourceIsSkippedForThatSongOnly() =
        runTest {
            val engine = AudioEngine(listOf(Fake("first"), Fake("second", waitMs = 100)), clock = { currentTime })
            assertEquals("first", engine.resolve(song)?.sourceId)
            engine.reject(song, "first")
            assertEquals("second", engine.resolve(song)?.sourceId)
            assertEquals("first", engine.resolve(song.copy(title = "Channa Mereya"))?.sourceId)
        }

    @Test
    fun handlesAreReusedUntilShortlyBeforeTheyExpire() =
        runTest {
            val source = Fake("source", expiresAtMs = 100_000)
            val engine = AudioEngine(listOf(source), clock = { currentTime })
            repeat(2) { engine.resolve(song) }
            assertEquals(1, source.calls)
            delay(71_000)
            engine.resolve(song)
            assertEquals(2, source.calls)
        }

    @Test
    fun rateLimitedSourceIsLeftAloneForAsLongAsItAsked() =
        runTest {
            val source = Fake("busy", failure = RateLimitedException("busy", 60))
            val engine = AudioEngine(listOf(source), clock = { currentTime })
            repeat(2) { engine.resolve(song) }
            assertEquals(1, source.calls)
            delay(61_000)
            engine.resolve(song)
            assertEquals(2, source.calls)
        }

    @Test
    fun onlyTheSameVideoIsAccepted() {
        assertTrue(song.isSameVideo("Arijit Singh - Tum Hi Ho (Official Video)", "T-Series", 264.0))
        assertTrue(song.isSameVideo("Tum Hi Ho", "Arijit Singh", 262.0))
        assertFalse(song.isSameVideo("Tum Hi Ho", "someone", 262.0))
        assertFalse(song.isSameVideo("Arijit Singh - Tum Hi Ho (Cover)", "someone", 262.0))
        assertFalse(song.isSameVideo("Arijit Singh - Tum Hi Ho", "T-Series", 300.0))
        assertFalse(song.isSameVideo("Arijit Singh - Tum Hi Ho", "T-Series", null))
    }

    @Test
    fun songsOfUnknownLengthNeedTheSameNames() {
        fun TrackQuery.pick(vararg hits: Triple<String, String, Double?>) = bestRecording(hits.toList(), { it.first }, { it.second }, { it.third })
        val linked = TrackQuery("Blinding Lights (Official Video)", "The Weeknd")
        val right = Triple("Blinding Lights", "The Weeknd", 200.0)
        assertEquals(right, linked.pick(Triple("Blinding Lights Tribute", "The Weeknd", 200.0), Triple("Blinding Lights", "Cover Band", 200.0), right))
        assertNull(linked.pick(Triple("Blinding Lights", "The Weeknd", null)))
        assertNull(song.pick(Triple("Tum Hi Ho", "Arijit Singh", 300.0)))
    }

    @Test
    fun trialClipsAreNotWholeSongs() {
        assertFalse(isWholeSong(960_000, 128, 262.0))
        assertTrue(isWholeSong(4_200_000, 128, 262.0))
    }
}
