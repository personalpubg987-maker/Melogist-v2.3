package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.number
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.TtmlParser
import kotlinx.serialization.json.JsonElement

/**
 * https://lrc.red — free, no key, large catalogue, often word-timed.
 * Its terms: identify your app in the User-Agent (with contact) and show a link back.
 */
class LrcRedProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "lrcred"
    override val name = "lrc.red"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val title = Matching.cleanTitle(query.title)
        val artist = Matching.primaryArtist(query.artist)
        val hit = search(query, "track" to title, "artist" to artist, "duration" to query.durationSec)
            ?: search(query, "q" to "$title $artist")
            ?: return null
        val isrc = hit["isrc"].string?.takeIf { it.all(Char::isLetterOrDigit) } ?: return null
        val ttml = http.get("https://lrc.red/s/$isrc.ttml") ?: return null
        val lines = TtmlParser.parse(ttml)
        return if (lines.isEmpty()) null else Lyrics(lines, name, creditUrl = "https://lrc.red/s/$isrc")
    }

    private suspend fun search(query: TrackQuery, vararg params: Pair<String, Any?>): JsonElement? =
        Matching.best(
            query,
            http.getJson("https://lrc.red/api/v1", *params)["results"].array,
            title = { it["track_name"].string },
            artist = { it["artist_name"].string },
            durationSec = { it["duration"].number },
            bonus = {
                when (it["timing_type"].string) {
                    "word", "syllable" -> 10
                    "line" -> 8
                    else -> 0
                }
            },
        )
}
