package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.TtmlParser

/** https://unison.betterlyrics.org — community word-synced lyrics, keyed by YouTube video id. */
class UnisonProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "unison"
    override val name = "Unison"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val url = "https://unison.betterlyrics.org/lyrics"
        val byVideo = query.videoId?.let { http.getJson(url, "v" to it) }
        val data = (byVideo ?: http.getJson(
            url,
            "song" to Matching.cleanTitle(query.title),
            "artist" to Matching.primaryArtist(query.artist),
            "duration" to query.durationSec,
        ))["data"]
        val text = data["lyrics"].string ?: return null
        if (byVideo == null) {
            val song = data["song"].string ?: return null
            if (Matching.score(query, song, data["artist"].string.orEmpty(), null) == null) return null
        }
        val lines = when (data["format"].string) {
            "ttml" -> TtmlParser.parse(text)
            "plain" -> LrcParser.plain(text)
            else -> LrcParser.parseAuto(text)
        }
        return if (lines.isEmpty()) null else Lyrics(lines, name, creditUrl = url.removeSuffix("/lyrics"))
    }
}
