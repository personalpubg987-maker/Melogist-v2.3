package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.Credits
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.QrcParser
import com.ktmusic.lyrics.parse.TtmlParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.IOException

/**
 * BetterLyrics "Portato" — QQ Music word-timed QRC through Better Lyrics-compatible hosts.
 * Hosts are tried in order: Portato (keyless), the open boidu.dev mirror (keyless), then
 * api.betterlyrics.org (needs the optional Better Lyrics key; without one its cache-miss
 * 401 counts as "not found"). Answers come back as `{"lyrics": "<QrcInfos…>"}` or
 * `{"ttml": …}`; raw QRC/LRC bodies are accepted too.
 */
class PortatoProvider(
    private val http: LyricsHttp,
    private val apiKey: String? = null,
    private val hosts: List<String> = listOf(
        "https://api.portato.app",
        "https://lyrics-api.boidu.dev",
        "https://api.betterlyrics.org",
    ),
) : LyricsProvider {
    override val id = "portato"
    override val name = "BetterLyrics Portato"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val title = Matching.cleanTitle(query.title)
        val artist = Matching.primaryArtist(query.artist)
        // Portato reads name/artist; the Better Lyrics API reads s/a/al/d — send both.
        val params = arrayOf(
            "s" to title, "a" to artist, "al" to query.album, "d" to query.durationSec,
            "name" to title, "artist" to artist,
        )
        var lastError: IOException? = null
        var anyMiss = false
        for (host in hosts) {
            val headers = if (apiKey != null && "betterlyrics.org" in host) mapOf("X-API-Key" to apiKey) else emptyMap()
            try {
                val body = http.get("$host/qq/getLyrics", *params, headers = headers, missing = setOf(401, 403, 404))
                if (body == null) { anyMiss = true; continue }
                parse(query, body)?.let { return it }
                anyMiss = true
            } catch (e: IOException) {
                lastError = e
            }
        }
        // Every host unreachable = outage (let the engine back off); a real miss = not found.
        if (!anyMiss && lastError != null) throw lastError
        return null
    }

    private fun parse(query: TrackQuery, raw: String): Lyrics? {
        val text = unwrap(raw) ?: return null
        val lines: List<LyricLine> = when {
            "QrcInfos" in text -> {
                val content = QCRC_CONTENT.find(text)?.groupValues?.get(1)
                    ?.replace("\\n", "\n")?.replace("\\\"", "\"")
                    ?: text
                QrcParser.parse(content)
            }
            text.trimStart().startsWith("<tt") -> TtmlParser.parse(text)
            else -> LrcParser.parseAuto(text)
        }
        val cleaned = Credits.strip(lines, query.artist).filter { it.text.isNotBlank() }
        return if (cleaned.isEmpty()) null else Lyrics(cleaned, name, creditUrl = "https://better-lyrics.boidu.dev/")
    }

    private fun unwrap(raw: String): String? {
        val body = raw.trim()
        if (!body.startsWith("{")) return body.takeIf { it.isNotBlank() }
        return runCatching {
            val json = Json.parseToJsonElement(body).jsonObject
            listOf("lyrics", "qrc", "ttml", "content").firstNotNullOfOrNull { key ->
                (json[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private companion object {
        val QCRC_CONTENT = Regex("LyricContent=\"([\\s\\S]*?)\"")
    }
}
