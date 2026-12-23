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
 * BiniLyrics (lyrics-api.binimum.org) — keyless, no published limit. It fronts the lrc.red
 * catalogue: the search answers (directly or via redirect) with the same result shape, and
 * every hit carries an lrc.red TTML URL that is usually word-timed. lrc.red's terms still
 * apply to that TTML: identify the app in the User-Agent and show the credit link.
 */
class BinilyricsProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "binilyrics"
    override val name = "BiniLyrics"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val title = Matching.cleanTitle(query.title)
        val artist = Matching.primaryArtist(query.artist)
        val hit = search(query, "track" to title, "artist" to artist, "duration" to query.durationSec)
            ?: search(query, "q" to "$title $artist")
            ?: return null
        val url = hit["lyricsUrl"].string ?: return null
        val ttml = http.get(url) ?: return null
        val lines = TtmlParser.parse(ttml)
        return if (lines.isEmpty()) null else Lyrics(lines, name, creditUrl = url.removeSuffix(".ttml"))
    }

    private suspend fun search(query: TrackQuery, vararg params: Pair<String, Any?>): JsonElement? =
        Matching.best(
            query,
            http.getJson("https://lyrics-api.binimum.org/", *params)["results"].array,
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
