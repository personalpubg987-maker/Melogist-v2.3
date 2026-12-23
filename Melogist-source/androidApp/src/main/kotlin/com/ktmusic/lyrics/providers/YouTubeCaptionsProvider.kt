package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.TtmlParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * YouTube's own captions — free, no key, no published limit, line-timed. Flow: use the
 * app's videoId when it has one, else find the video from a results search; read the watch
 * page for its captionTracks; fetch the chosen track's transcript. Captions are picked
 * manual-over-auto and English-first. A blocked or rate-limited answer is thrown so the
 * engine can back off and try the next source.
 */
class YouTubeCaptionsProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "ytcaptions"
    override val name = "YouTube captions"
    override val bestSync = SyncType.LINE

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val videoId = query.videoId ?: searchVideo(query) ?: return null
        val page = http.get(
            "https://www.youtube.com/watch",
            "v" to videoId,
            headers = BROWSER,
            missing = setOf(404),
        ) ?: return null
        val tracks = CAPTIONS.find(page)?.groupValues?.get(1)?.let { raw ->
            runCatching { Json.parseToJsonElement(raw) }.getOrNull()
        }?.array ?: return null
        val baseUrl = tracks.minWithOrNull(
            compareBy<JsonElement> { it["kind"].string == "asr" } // manual captions first
                .thenBy { if (it["languageCode"].string == "en") "a" else "z" }, // English first
        )?.get("baseUrl")?.string ?: return null
        val transcript = http.get(baseUrl, headers = BROWSER) ?: return null
        val lines = parseTimedText(transcript)
        return if (lines.isEmpty()) null else Lyrics(lines, name)
    }

    private suspend fun searchVideo(query: TrackQuery): String? {
        val q = "${Matching.cleanTitle(query.title)} ${Matching.primaryArtist(query.artist)}"
        val page = http.get(
            "https://www.youtube.com/results",
            "search_query" to q,
            headers = BROWSER,
            missing = setOf(404),
        ) ?: return null
        return VIDEO_ID.find(page)?.groupValues?.get(1)
    }

    private companion object {
        // youtube.com answers best to a plain browser identity; the app UA stays for lyric APIs.
        val BROWSER = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            "Accept-Language" to "en-US,en;q=0.9",
            "Cookie" to "CONSENT=YES+cb",
        )
        val CAPTIONS = Regex("\"captionTracks\":(\\[\\s*\\{.*?\\}\\s*\\])", RegexOption.DOT_MATCHES_ALL)
        val VIDEO_ID = Regex("\"videoId\":\"([\\w-]{11})\"")
    }
}

/** YouTube's `<transcript>` XML; falls back to TTML parsing for other caption formats. */
internal fun parseTimedText(xml: String): List<LyricLine> {
    val out = mutableListOf<LyricLine>()
    for (m in TEXT_REGEX.findAll(xml)) {
        val (start, dur, body) = m.destructured
        val text = TtmlParser.unescape(body.replace(Regex("<[^>]*>"), " ")).trim()
        if (text.isEmpty()) continue
        val at = (start.toDoubleOrNull() ?: continue) * 1000
        val length = (dur.toDoubleOrNull() ?: 0.0) * 1000
        out += LyricLine(text, Math.round(at), Math.round(at + length))
    }
    if (out.isEmpty() && "<" in xml) return TtmlParser.parse(xml)
    return out
}

private val TEXT_REGEX = Regex("""<text start="([\d.]+)" dur="([\d.]+)">([\s\S]*?)</text>""")
