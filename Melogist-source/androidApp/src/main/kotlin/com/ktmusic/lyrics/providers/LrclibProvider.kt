package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.boolean
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.number
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.LyricsfileParser
import kotlinx.serialization.json.JsonElement

/**
 * https://lrclib.net — open, community database, no key. About 90 requests/min per IP for an
 * app that identifies itself. Its database can be downloaded and self-hosted.
 */
class LrclibProvider(
    private val http: LyricsHttp,
    private val baseUrl: String = "https://lrclib.net", // point this at your own server to self-host
) : LyricsProvider {
    override val id = "lrclib"
    override val name = "LRCLIB"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val title = Matching.cleanTitle(query.title)
        val artist = Matching.primaryArtist(query.artist)
        val hit = search(query, "track_name" to title, "artist_name" to artist)
            ?: search(query, "q" to "$title $artist")
            ?: return null

        if (hit["instrumental"].boolean == true) return Lyrics(emptyList(), name, instrumental = true)
        if (hit["hasWordSync"].boolean == true) {
            hit["lyricsfile"].string?.let(LyricsfileParser::parse)?.let { return Lyrics(it, name) }
        }
        hit["syncedLyrics"].string?.let(LrcParser::parse)?.takeIf { it.isNotEmpty() }?.let { return Lyrics(it, name) }
        return hit["plainLyrics"].string?.takeIf { it.isNotBlank() }?.let { Lyrics(LrcParser.plain(it), name) }
    }

    private suspend fun search(query: TrackQuery, vararg params: Pair<String, Any?>): JsonElement? =
        Matching.best(
            query,
            http.getJson("$baseUrl/api/search", *params).array,
            title = { it["trackName"].string },
            artist = { it["artistName"].string },
            durationSec = { it["duration"].number },
            bonus = {
                when {
                    it["hasWordSync"].boolean == true -> 10
                    !it["syncedLyrics"].string.isNullOrBlank() -> 8
                    else -> 0
                }
            },
        )
}
