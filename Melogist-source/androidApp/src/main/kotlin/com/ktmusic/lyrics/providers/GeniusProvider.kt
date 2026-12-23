package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.Credits
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.TtmlParser
import kotlinx.serialization.json.JsonElement

/**
 * Genius — free plain-text lyrics. Search uses the official API when a (free) token from
 * genius.com/developers is passed to `LyricsKit.create(geniusToken = …)`, otherwise Genius'
 * public search JSON. The lyric text itself comes from the song page HTML. If Genius blocks
 * the request (they do that to some networks) this source answers "not found" and the engine
 * simply moves on — never an error.
 */
class GeniusProvider(
    private val http: LyricsHttp,
    private val apiToken: String? = null,
) : LyricsProvider {
    override val id = "genius"
    override val name = "Genius"
    override val bestSync = SyncType.PLAIN

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val song = search(query) ?: return null
        val url = song.url ?: return null
        val page = http.get(url, headers = BROWSER, missing = setOf(403, 404)) ?: return null
        val text = extractGeniusLyrics(page) ?: return null
        val lines = LrcParser.plain(text)
            .filter { it.text.isNotBlank() && !SECTION.matches(it.text) }
        val cleaned = Credits.strip(lines, query.artist)
        return if (cleaned.isEmpty()) null else Lyrics(cleaned, name, creditUrl = url)
    }

    private suspend fun search(query: TrackQuery): GeniusSong? {
        val q = "${Matching.cleanTitle(query.title)} ${Matching.primaryArtist(query.artist)}"
        val root: JsonElement? = if (apiToken != null) {
            http.getJson(
                "https://api.genius.com/search",
                "q" to q,
                headers = mapOf("Authorization" to "Bearer $apiToken"),
                missing = setOf(401, 403, 404),
            )
        } else {
            http.getJson(
                "https://genius.com/api/search/song",
                "q" to q,
                headers = BROWSER_JSON,
                missing = setOf(401, 403, 404),
            )
        } ?: return null
        val data = root["response"] ?: root
        val hits = when {
            data["hits"] != null -> data["hits"].array
            else -> data["sections"].array.flatMap { it["hits"].array }
        }.mapNotNull { it["result"] }
        val best = Matching.best(
            query,
            hits,
            title = { it["title"].string },
            artist = { it["primary_artist"]["name"].string },
            durationSec = { null },
        ) ?: return null
        return GeniusSong(best["url"].string, best["title"].string, best["primary_artist"]["name"].string)
    }

    private data class GeniusSong(val url: String?, val title: String?, val artist: String?)

    private companion object {
        val BROWSER = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Referer" to "https://genius.com/",
            "Cookie" to "CONSENT=YES+cb",
        )
        val BROWSER_JSON = BROWSER + mapOf("Accept" to "application/json,text/plain,*/*")
        val SECTION = Regex("""\[[^\]]{0,80}\]""")
    }
}

private val CONTAINER = Regex("""data-lyrics-container="true"[^>]*>([\s\S]*?)</div>""")
private val BODY_HTML = Regex(""""body":\s*\{"html":"((?:[^"\\]|\\.)*)"""")

/**
 * Pulls the lyric text out of a Genius song page: the `data-lyrics-container` divs first,
 * the embedded `body.html` JSON second. Returns plain text with real line breaks, or null.
 */
internal fun extractGeniusLyrics(html: String): String? {
    val fromContainers = CONTAINER.findAll(html).joinToString("\n") { geniusFragment(it.groupValues[1]) }
    if (fromContainers.isNotBlank()) return fromContainers.trim()
    val json = BODY_HTML.find(html)?.groupValues?.get(1) ?: return null
    val fragment = geniusFragment(jsonUnescape(json))
    return fragment.trim().takeIf { it.isNotBlank() }
}

private fun geniusFragment(fragment: String): String = fragment
    .replace(Regex("""<br\s*/?>"""), "\n")
    .replace(Regex("""<[^>]*>"""), " ")
    .let { TtmlParser.unescape(it) }
    .replace(Regex("""[ \t]+"""), " ")

/** Minimal JSON string unescaping for the embedded `body.html` blob. */
internal fun jsonUnescape(s: String): String = buildString {
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c != '\\' || i + 1 >= s.length) {
            append(c); i++; continue
        }
        when (val e = s[i + 1]) {
            '"' -> { append('"'); i += 2 }
            '\\' -> { append('\\'); i += 2 }
            '/' -> { append('/'); i += 2 }
            'n' -> { append('\n'); i += 2 }
            'r' -> { append('\r'); i += 2 }
            't' -> { append('\t'); i += 2 }
            'u' -> {
                val hex = s.substring(i + 2, minOf(i + 6, s.length))
                hex.toIntOrNull(16)?.let { code ->
                    // Surrogate pair kept as-is; a lone half is dropped rather than shown as junk.
                    if (code in 0xD800..0xDBFF && i + 7 < s.length && s.substring(i + 6, i + 8) == "\\u") {
                        val low = s.substring(i + 8, minOf(i + 12, s.length)).toIntOrNull(16)
                        if (low != null && low in 0xDC00..0xDFFF) {
                            append(String(Character.toChars(((code - 0xD800) shl 10) + (low - 0xDC00) + 0x10000)))
                            i += 12
                        } else { append(String(Character.toChars(code))); i += 6 }
                    } else if (code !in 0xD800..0xDFFF) {
                        append(String(Character.toChars(code))); i += 6
                    } else i += 6
                } ?: run { append("\\u"); i += 2 }
            }
            else -> { append(c); i++ }
        }
    }
}
