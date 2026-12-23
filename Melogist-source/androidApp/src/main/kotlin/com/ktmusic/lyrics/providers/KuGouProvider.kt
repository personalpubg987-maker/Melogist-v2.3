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
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** KuGou (unofficial endpoints), line-synced. The lyric search itself takes "Artist - Title" + length. */
class KuGouProvider(private val http: LyricsHttp) : LyricsProvider {
    override val id = "kugou"
    override val name = "KuGou"
    override val bestSync = SyncType.LINE

    @OptIn(ExperimentalEncodingApi::class) // needed before Kotlin 2.2
    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val search = http.getJson(
            "https://lyrics.kugou.com/search",
            "ver" to 1,
            "man" to "yes",
            "client" to "pc",
            "keyword" to "${Matching.primaryArtist(query.artist)} - ${Matching.cleanTitle(query.title)}",
            "duration" to query.durationSec?.let { it * 1000 },
        )
        val hit = Matching.best(
            query,
            search["candidates"].array,
            title = { it["song"].string },
            artist = { it["singer"].string },
            durationSec = { it["duration"].number?.div(1000) },
        ) ?: return null

        val content = http.getJson(
            "https://lyrics.kugou.com/download",
            "ver" to 1,
            "client" to "pc",
            "id" to hit["id"].string,
            "accesskey" to hit["accesskey"].string,
            "fmt" to "lrc",
            "charset" to "utf8",
        )["content"].string ?: return null
        val lines = LrcParser.parse(Base64.Mime.decode(content).decodeToString())
        if (Credits.isInstrumentalNotice(lines)) return Lyrics(emptyList(), name, instrumental = true)
        return Credits.strip(lines, query.artist).takeIf { it.isNotEmpty() }?.let { Lyrics(it, name) }
    }
}
