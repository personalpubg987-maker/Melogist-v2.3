package com.ktmusic.lyrics

import com.ktmusic.lyrics.http.RateLimitedException
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.Credits
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.LyricsfileParser
import com.ktmusic.lyrics.parse.QrcParser
import com.ktmusic.lyrics.parse.TtmlParser
import com.ktmusic.lyrics.parse.YrcParser
import com.ktmusic.lyrics.providers.extractGeniusLyrics
import com.ktmusic.lyrics.providers.jsonUnescape
import com.ktmusic.lyrics.providers.parseTimedText
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CoreTest {
    @Test
    fun lrcWithRepeatedStampsAndWordTags() {
        val lines = LrcParser.parse("[ar:x]\n[00:10.00][00:20.00]Chorus\n[00:15.50]<00:15.50>Hello <00:16.00>world<00:16.90>")
        assertEquals(listOf(10_000L, 15_500L, 20_000L), lines.map { it.startMs })
        assertEquals("Hello world", lines[1].text)
        assertEquals(16_900L, lines[1].words.last().endMs)
    }

    @Test
    fun ttmlKeepsSyllablesBackgroundAndSkipsTranslation() {
        val ttml = """<tt><head><metadata/></head><body><div>
            <p begin="1.000" end="3.000"><span begin="1.000" end="1.2">e</span><span begin="1.2" end="1.5">nough</span> <span begin="1:00.0" end="1:00.5">now</span> <span ttm:role="x-bg"><span begin="2.0" end="2.5">(now)</span></span><span ttm:role="x-translation">ab</span></p>
        </div></body></tt>"""
        val line = TtmlParser.parse(ttml).single()
        assertEquals("enough now (now)", line.text)
        assertEquals(listOf("e", "nough ", "now ", "(now)"), line.words.map { it.text })
        assertEquals(60_000L, line.words[2].startMs)
        assertEquals(true, line.words.last().isBackground)
    }

    @Test
    fun yrcAndLyricsfile() {
        val yrc = YrcParser.parse("{\"t\":0}\n[27360,1290](27360,240,0)I've (27600,90,0)been")
        assertEquals("I've been", yrc.single().text)
        assertEquals(27_600L, yrc.single().words[1].startMs)

        val file = "version: '1.0'\nlines:\n- text: Agg laavaan\n  start_ms: 5485\n  end_ms: 6214\n  words:\n  - text: 'Agg '\n    start_ms: 5485\n  - text: \"laavaan\"\n    start_ms: 5603\nplain: |\n  Agg laavaan\n"
        val parsed = assertNotNull(LyricsfileParser.parse(file))
        assertEquals("Agg laavaan", parsed.single().text)
        assertEquals(listOf("Agg ", "laavaan"), parsed.single().words.map { it.text })
    }

    @Test
    fun headerAndSpaceWordsAreCleaned() {
        val yrc = YrcParser.parse("[0,900](0,300,0)Kahani(300,100,0) (400,500,0)Suno")
        assertEquals(listOf("Kahani ", "Suno"), yrc.single().words.map { it.text })
        val lines = LrcParser.parse("[00:00.00]Kahani Suno - Kaifi Khalil\n[00:01.44]Kaifi Khalil\n[00:20.89]Kahani suno")
        assertEquals(listOf("Kahani suno"), Credits.strip(lines, "Kaifi Khalil").map { it.text })
    }

    @Test
    fun matchingRejectsWrongVersionsAndArtists() {
        val query = TrackQuery("Tum Hi Ho (From \"Aashiqui 2\")", "Arijit Singh", durationSec = 262)
        assertNotNull(Matching.score(query, "Tum Hi Ho", "Arijit Singh", 261.9))
        assertNull(Matching.score(query, "Tum Hi Ho (Remix)", "Arijit Singh", 262.0))
        assertNull(Matching.score(query, "Tum Hi Ho", "Arijit Singh", 237.0))
        assertNull(Matching.score(query.copy(durationSec = null), "Tum Hi Ho", "Someone Else", null))
        assertNotNull(Matching.score(TrackQuery("Pasoori", "Ali Sethi"), "Pasoori | Coke Studio", "Shae Gill, Ali Sethi", null))
    }

    @Test
    fun engineStopsEarlyPrefersWordSyncAndBacksOff() = runBlocking {
        val calls = mutableListOf<String>()
        fun fake(id: String, sync: SyncType, answer: () -> Lyrics?) = object : LyricsProvider {
            override val id = id
            override val name = id
            override val bestSync = sync
            override suspend fun fetch(query: TrackQuery): Lyrics? {
                synchronized(calls) { calls += id }
                return answer()
            }
        }
        val line = Lyrics(listOf(LyricLine("a", 1), LyricLine("b", 2)), "line")
        val word = Lyrics(listOf(LyricLine("a b", 1, words = listOf(LyricWord("a ", 1), LyricWord("b", 2)))), "word")
        var now = 0L
        val engine = LyricsEngine(
            listOf(
                fake("limited", SyncType.WORD) { throw RateLimitedException("x", 30) },
                fake("line", SyncType.LINE) { line },
                fake("word", SyncType.WORD) { word },
                fake("lineOnly", SyncType.LINE) { line },
                fake("never", SyncType.WORD) { null },
            ),
            batchSize = 3,
            clock = { now },
        )
        assertEquals("word", engine.lyricsFor(TrackQuery("t", "a"))?.source)
        assertEquals(setOf("limited", "line", "word"), calls.toSet()) // second batch never asked

        calls.clear()
        engine.lyricsFor(TrackQuery("other", "a"))
        assertEquals(false, "limited" in calls) // still cooling down (Retry-After)

        now = 40_000
        calls.clear()
        engine.lyricsFor(TrackQuery("third", "a"))
        assertEquals(true, "limited" in calls)
    }

    @Test
    fun qrcWordTimedFromPortato() {
        val qrc = "[ti:Shape of You]\n[ar:Ed Sheeran]\n" +
            "[9551,2435]The (9551,236)club (9787,487)isn't (10274,271)the (10545,175)best\n" +
            "[11996,1990]So (11996,221)the (12217,223)bar (12440,113)is (12553,367)where (12920,304)I (13224,334)go"
        val lines = QrcParser.parse(qrc)
        assertEquals(2, lines.size) // [ti:] / [ar:] headers skipped
        assertEquals(9_551L, lines[0].startMs)
        assertEquals("The club isn't the best", lines[0].text)
        assertEquals(listOf("The ", "club ", "isn't ", "the ", "best"), lines[0].words.map { it.text })
        assertEquals(10_720L, lines[0].words.last().endMs)
        assertEquals("So the bar is where I go", lines[1].text)
    }

    @Test
    fun youtubeTranscriptXmlBecomesTimedLines() {
        val xml = """<transcript>
            <text start="1.5" dur="2.25">Hello &amp; hi</text>
            <text start="4.0" dur="1">Bye</text>
            <text start="6.0" dur="1">   </text>
        </transcript>"""
        val lines = parseTimedText(xml)
        assertEquals(listOf(1_500L, 4_000L), lines.map { it.startMs })
        assertEquals("Hello & hi", lines[0].text)
        assertEquals(3_750L, lines[0].endMs)
        assertEquals(2, lines.size) // blank caption dropped
    }

    @Test
    fun geniusPageLyricsAreExtractedAndCleaned() {
        val html = """<div class="Lyrics__Container" data-lyrics-container="true">First line<br/>Second line &amp; more</div>
            <div class="AdWrapper"></div>
            <div data-lyrics-container="true">Third <a href="/x">line</a></div>"""
        assertEquals("First line\nSecond line & more\nThird line", extractGeniusLyrics(html))

        val embedded = """{"body":{"html":"Embedded<br/>line &#39;two&#39;"}}"""
        assertEquals("Embedded\nline 'two'", extractGeniusLyrics(embedded))

        assertEquals("a\nb", jsonUnescape("a\\nb"))
        assertEquals("q\"uote", jsonUnescape("q\\\"uote"))
        assertEquals("é", jsonUnescape("\\u00e9"))
        assertNull(extractGeniusLyrics("<html>nothing here</html>"))
    }
}
