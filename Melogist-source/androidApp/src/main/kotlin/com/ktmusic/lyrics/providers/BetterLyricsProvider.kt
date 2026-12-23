package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.TtmlParser
import java.io.IOException

/**
 * https://docs.betterlyrics.org — syllable-timed TTML. Hosts are tried in order: the official
 * API (cached songs are free; songs not yet cached need an API key, and without one a 401
 * counts as "not found"), then the open boidu.dev mirror which answers keyless today.
 * If every host is unreachable the last error is thrown so the engine can back off.
 */
class BetterLyricsProvider(
    private val http: LyricsHttp,
    private val apiKey: String? = null,
    private val hosts: List<String> = listOf(
        "https://api.betterlyrics.org",
        "https://lyrics-api.boidu.dev",
    ),
) : LyricsProvider {
    override val id = "betterlyrics"
    override val name = "BetterLyrics"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val params = arrayOf(
            "s" to Matching.cleanTitle(query.title),
            "a" to Matching.primaryArtist(query.artist),
            "al" to query.album,
            "d" to query.durationSec,
        )
        var lastError: IOException? = null
        var anyMiss = false
        for (host in hosts) {
            try {
                val body = http.getJson(
                    "$host/getLyrics",
                    *params,
                    headers = apiKey?.let { mapOf("X-API-Key" to it) }.orEmpty(),
                    missing = setOf(401, 403, 404),
                )
                if (body == null) { anyMiss = true; continue }
                val lines = body["ttml"].string?.let(TtmlParser::parse).orEmpty()
                if (lines.isNotEmpty()) return Lyrics(lines, name, creditUrl = "https://better-lyrics.boidu.dev/")
                anyMiss = true
            } catch (e: IOException) {
                lastError = e
            }
        }
        if (!anyMiss && lastError != null) throw lastError
        return null
    }
}
