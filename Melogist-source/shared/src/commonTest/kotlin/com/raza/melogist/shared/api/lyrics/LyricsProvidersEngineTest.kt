package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.model.LyricsProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The parts of the new engines that can be proven without a network: conversion, matching, cooldown. */
class LyricsProvidersEngineTest {
    @Test
    fun netEaseYrcKeepsWordTimingAsEnhancedLrc() {
        val yrc =
            """
            {"t":0,"c":[{"tx":"作词: Someone"}]}
            [27360,1290](27360,240,0)I've (27600,90,0)been (27690,600,0)here
            [30000,800](30000,800,0)纯音乐，请欣赏
            """.trimIndent()

        val lrc = yrcToLrc(yrc)

        assertEquals("[00:27.36]<00:27.36>I've <00:27.60>been <00:27.69>here", lrc)
    }

    @Test
    fun lrcStampsAndCreditFiltering() {
        assertEquals("01:00.50", lrcStamp(60_500))
        assertEquals("00:00.00", lrcStamp(-5))

        val cleaned =
            cleanLrc(
                """
                [00:01.00]作词: Someone
                [00:02.00]QQ音乐享有本翻译作品的著作权
                [00:03.00]Proper lyric line
                """.trimIndent(),
            )
        assertEquals("[00:03.00]Proper lyric line", cleaned)
    }

    @Test
    fun qqEntitiesAreDecoded() {
        assertEquals("Tom & Jerry <3", unescapeLyricEntities("Tom &amp; Jerry &lt;3"))
        assertEquals("A", unescapeLyricEntities("&#65;"))
        assertEquals("plain text", unescapeLyricEntities("plain text"))
    }


    @Test
    fun lyricsPlusSyllablesBecomeEnhancedLrc() {
        val body =
            """
            {"type":"Word","metadata":{"title":"Pasoori","artist":"Shae Gill, Ali Sethi",
            "totalDuration":"3:44.147"},"lyrics":[{"time":5591,"duration":2390,
            "text":"Agg lavan","syllabus":[{"time":5591,"duration":414,"text":"Agg "},
            {"time":6005,"duration":576,"text":"lavan"}]}]}
            """.trimIndent()

        assertEquals(
            "[00:05.59]<00:05.59>Agg <00:06.00>lavan",
            parseLyricsPlusBody(body, "Pasoori", "Ali Sethi", 224),
        )
        // Another song's answer is refused instead of shown.
        assertNull(parseLyricsPlusBody(body, "Kahani Suno", "Kaifi Khalil", 289))
    }

    @Test
    fun lyricsPlusLineTimedAnswerStaysLineSynced() {
        val body =
            """{"type":"Line","metadata":{"title":"Song","artist":"Artist"},"lyrics":[{"time":1000,"text":"first"},{"time":2500,"text":"作詞: someone"}]}"""
        assertEquals("[00:01.00]first", parseLyricsPlusBody(body, "Song", "Artist", null))
    }

    @Test
    fun matchingRejectsOtherVersionsAndWrongArtists() {
        val exact =
            LyricsMatch.score(
                title = "Tum Hi Ho",
                artist = "Arijit Singh",
                songDurationSec = 261.9,
                wantedTitle = "Tum Hi Ho (From \"Aashiqui 2\")",
                wantedArtist = "Arijit Singh",
                wantedDurationSec = 262,
            )
        assertNotNull(exact)

        assertNull(
            LyricsMatch.score(
                title = "Tum Hi Ho (Remix)",
                artist = "Arijit Singh",
                songDurationSec = 262.0,
                wantedTitle = "Tum Hi Ho",
                wantedArtist = "Arijit Singh",
                wantedDurationSec = 262,
            ),
        )
        assertNull(
            LyricsMatch.score(
                title = "Tum Hi Ho",
                artist = "Arijit Singh",
                songDurationSec = 237.0,
                wantedTitle = "Tum Hi Ho",
                wantedArtist = "Arijit Singh",
                wantedDurationSec = 262,
            ),
        )
        assertNull(
            LyricsMatch.score(
                title = "Tum Hi Ho",
                artist = "Someone Else",
                songDurationSec = null,
                wantedTitle = "Tum Hi Ho",
                wantedArtist = "Arijit Singh",
                wantedDurationSec = null,
            ),
        )
    }

    @Test
    fun titlesAreCleanedBeforeMatching() {
        assertEquals("Pasoori", LyricsMatch.cleanTitle("Pasoori | Coke Studio | Season 14"))
        assertEquals("Song", LyricsMatch.cleanTitle("Song (Official Video)"))
        assertEquals("Ali Sethi", LyricsMatch.primaryArtist("Ali Sethi, Shae Gill"))
        assertEquals("Kaifi Khalil", LyricsMatch.cleanArtist("Kaifi Khalil - Topic"))
    }

    @Test
    fun bestCandidatePrefersTheRightSong() {
        class Hit(val title: String, val artist: String, val duration: Double)

        val hits =
            listOf(
                Hit("Kahani Suno 2.0", "Kaifi Khalil", 200.0),
                Hit("Kahani Suno", "Kaifi Khalil", 289.0),
                Hit("Kahani Suno", "Some Cover Band", 289.0),
            )
        val best =
            LyricsMatch.best(
                wantedTitle = "Kahani Suno",
                wantedArtist = "Kaifi Khalil",
                wantedDurationSec = 289,
                items = hits,
                title = { it.title },
                artist = { it.artist },
                durationSec = { it.duration },
            )
        assertEquals("Kaifi Khalil", best?.artist)
        assertEquals(289.0, best?.duration)
    }

    @Test
    fun cooldownHonoursRateLimitsFailuresAndReset() =
        runTest {
            val cooldown = LyricsProviderCooldown(failuresBeforeCooldown = 3)
            val provider = LyricsProvider.NETEASE

            assertFalse(cooldown.isCoolingDown(provider))

            cooldown.recordRateLimited(provider)
            assertTrue(cooldown.isCoolingDown(provider))

            cooldown.reset()
            assertFalse(cooldown.isCoolingDown(provider))

            // Two failures are tolerated, the third takes the source out of rotation.
            cooldown.recordFailure(provider)
            cooldown.recordFailure(provider)
            assertFalse(cooldown.isCoolingDown(provider))
            cooldown.recordFailure(provider)
            assertTrue(cooldown.isCoolingDown(provider))

            // A success clears the counter again.
            cooldown.recordSuccess(provider)
            assertFalse(cooldown.isCoolingDown(provider))
        }

    @Test
    fun newProviderIdsRoundTripThroughSettings() {
        assertEquals(LyricsProvider.NETEASE, LyricsProvider.parseTokenFromSettings("NetEase"))
        assertEquals(LyricsProvider.QQ, LyricsProvider.parseTokenFromSettings("QQ Music"))
        assertEquals(LyricsProvider.LYRICSPLUS, LyricsProvider.parseTokenFromSettings("LyricsPlus"))
        assertTrue(LyricsProvider.NETEASE in LyricsProvider.userConfigurable)
        assertTrue(LyricsProvider.QQ in LyricsProvider.userConfigurable)
        assertTrue(LyricsProvider.LYRICSPLUS in LyricsProvider.userConfigurable)

        // A stored order written before these engines existed still enables them.
        val stored = LyricsProvider.userConfigurable.joinToString(",") { it.name }
        val parsed = LyricsProvider.parseUserOrderFromStoredCsv(stored)
        assertTrue(LyricsProvider.NETEASE in parsed)
        assertTrue(LyricsProvider.QQ in parsed)
        assertTrue(LyricsProvider.LYRICSPLUS in parsed)
    }

    @Test
    fun traditionalChineseCreditLinesAreNotLyrics() {
        // Traditional-script credits appear on NetEase/QQ catalogs as often as simplified ones.
        val cleaned =
            cleanLrc(
                """
                [00:01.00]作詞: Someone
                [00:02.00]編曲：Someone Else
                [00:03.00]Proper lyric line
                """.trimIndent(),
            )
        assertEquals("[00:03.00]Proper lyric line", cleaned)

        val yrc =
            """
            [1000,900](1000,450,0)作詞: (1450,450,0)Someone
            [2000,900](2000,900,0)Proper lyric line
            """.trimIndent()
        assertEquals("[00:02.00]<00:02.00>Proper lyric line", yrcToLrc(yrc))
    }
}
