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
import com.ktmusic.lyrics.parse.YrcParser
import io.ktor.http.parameters
import java.io.IOException

/**
 * NetEase Cloud Music (unofficial endpoints). With [useAmll], the matched song id is first
 * looked up in AMLL TTML DB, a community word-synced database hosted on GitHub.
 */
class NetEaseProvider(private val http: LyricsHttp, private val useAmll: Boolean = true) : LyricsProvider {
    override val id = "netease"
    override val name = "NetEase"
    override val bestSync = SyncType.WORD

    private val referer = mapOf("Referer" to "https://music.163.com/")

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val found = http.postForm(
            "https://music.163.com/api/search/get",
            parameters {
                append("s", "${Matching.cleanTitle(query.title)} ${Matching.primaryArtist(query.artist)}")
                append("type", "1")
                append("limit", "10")
                append("offset", "0")
            },
            referer,
        )
        val song = Matching.best(
            query,
            found["result"]["songs"].array,
            title = { it["name"].string },
            artist = { s -> s["artists"].array.mapNotNull { it["name"].string }.joinToString(", ") },
            durationSec = { s -> s["duration"].number?.div(1000) },
        ) ?: return null
        val songId = song["id"].string ?: return null

        if (useAmll) amll(songId)?.let { return it }

        val body = http.getJson("https://music.163.com/api/song/lyric?id=$songId&lv=1&tv=-1&yv=-1", headers = referer)
        val words = body["yrc"]["lyric"].string?.let(YrcParser::parse).orEmpty().let { Credits.strip(it, query.artist) }
        if (words.isNotEmpty()) return Lyrics(words, name)
        val lrc = body["lrc"]["lyric"].string?.let(LrcParser::parseAuto).orEmpty()
        if (Credits.isInstrumentalNotice(lrc)) return Lyrics(emptyList(), name, instrumental = true)
        return Credits.strip(lrc, query.artist).takeIf { it.isNotEmpty() }?.let { Lyrics(it, name) }
    }

    private suspend fun amll(songId: String): Lyrics? {
        val ttml = try {
            http.get("https://raw.githubusercontent.com/amll-dev/amll-ttml-db/refs/heads/main/ncm-lyrics/$songId.ttml")
        } catch (e: IOException) {
            null // GitHub blocked or limited: NetEase itself still works
        } ?: return null
        val lines = TtmlParser.parse(ttml)
        return if (lines.isEmpty()) null
        else Lyrics(lines, "AMLL TTML DB", creditUrl = "https://github.com/amll-dev/amll-ttml-db")
    }
}
