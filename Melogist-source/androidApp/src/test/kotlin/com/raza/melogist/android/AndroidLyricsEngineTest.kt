package com.raza.melogist.android

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord
import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.TrackQuery
import com.raza.melogist.shared.api.lyrics.LyricsUtils
import com.raza.melogist.shared.model.LyricsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidLyricsEngineTest {
    private val query = TrackQuery("Song", "Singer", durationSec = 200)

    @Test
    fun junkIsRemovedAndTimingsAreKept() {
        val cleaned =
            cleanLyrics(
                Lyrics(
                    listOf(
                        LyricLine("[ar:Singer]", 0),
                        LyricLine("Written by: Somebody", 500),
                        LyricLine("<b>First line</b> of the song", 1_000),
                        LyricLine("First line of the song", 1_000),
                        LyricLine("[00:05.00]Second line", 5_000),
                        LyricLine("Visit https://example.com", 9_000),
                    ),
                    "LRCLIB",
                ),
            )
        assertEquals(listOf("First line of the song", "Second line"), cleaned?.lines?.map { it.text }?.distinct())
        assertEquals(listOf(1_000L, 5_000L), cleaned?.lines?.map { it.startMs }?.distinct())
    }

    @Test
    fun garbageIsNotLyrics() {
        assertNull(cleanLyrics(Lyrics(listOf(LyricLine("""{"code": 404}""")), "Genius")))
        assertNull(cleanLyrics(Lyrics(emptyList(), "Genius")))
    }

    @Test
    fun savedLyricsReadBackWithTheirTiming() {
        val synced =
            Lyrics(
                listOf(
                    LyricLine("Hello world", 1_000, 2_000, listOf(LyricWord("Hello ", 1_000, 1_400), LyricWord("world", 1_400, 2_000))),
                    LyricLine("Another line here", 3_000),
                ),
                "lrc.red",
                creditUrl = "https://lrc.red/song",
            )
        val entries = LyricsUtils.parseLyrics(synced.toMlx(query, LyricsProvider.LRCRED))
        assertEquals(listOf("Hello world", "Another line here"), entries.map { it.text.trim() }.filter { it.isNotEmpty() })
        assertTrue(LyricsUtils.hasPlaybackTiming(entries))
        assertEquals(1_000L, entries.first { it.text.isNotBlank() }.time)

        val plain = Lyrics(listOf(LyricLine("Hello world"), LyricLine("Another line here")), "Genius")
        assertFalse(LyricsUtils.hasPlaybackTiming(LyricsUtils.parseLyrics(plain.toMlx(query, LyricsProvider.GENIUS))))
    }
}
