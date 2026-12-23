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
import com.ktmusic.lyrics.parse.Credits
import com.ktmusic.lyrics.parse.LrcParser
import com.ktmusic.lyrics.parse.TtmlParser

/** QQ Music (unofficial endpoints), line-synced. */
class QqMusicProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "qq"
    override val name = "QQ Music"
    override val bestSync = SyncType.LINE

    private val referer = mapOf("Referer" to "https://y.qq.com/")

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val suggestions = http.getJson(
            "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg",
            "format" to "json",
            "key" to "${Matching.cleanTitle(query.title)} ${Matching.primaryArtist(query.artist)}",
            headers = referer,
        )
        val mids = suggestions["data"]["song"]["itemlist"].array.mapNotNull { it["mid"].string }
        if (mids.isEmpty()) return null

        // Suggestions carry no durations, so fetch song details before matching.
        val details = http.getJson(
            "https://c.y.qq.com/v8/fcg-bin/fcg_play_single_song.fcg",
            "format" to "json",
            "songmid" to mids.joinToString(","),
            headers = referer,
        )
        val song = Matching.best(
            query,
            details["data"].array,
            title = { it["name"].string },
            artist = { s -> s["singer"].array.mapNotNull { it["name"].string }.joinToString(", ") },
            durationSec = { it["interval"].number },
        ) ?: return null

        val lyric = http.getJson(
            "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg",
            "format" to "json",
            "songmid" to song["mid"].string,
            "nobase64" to 1,
            headers = referer,
        )["lyric"].string ?: return null
        val lines = LrcParser.parseAuto(TtmlParser.unescape(lyric))
        if (Credits.isInstrumentalNotice(lines)) return Lyrics(emptyList(), name, instrumental = true)
        return Credits.strip(lines, query.artist).takeIf { it.isNotEmpty() }?.let { Lyrics(it, name) }
    }
}
