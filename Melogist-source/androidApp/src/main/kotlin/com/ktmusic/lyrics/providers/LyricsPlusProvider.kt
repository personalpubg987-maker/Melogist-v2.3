package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.LyricLine
import com.ktmusic.lyrics.LyricWord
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
import com.ktmusic.lyrics.parse.Credits
import com.ktmusic.lyrics.parse.TtmlParser
import com.ktmusic.lyrics.parse.foldSpaces
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import kotlin.math.abs

/**
 * LyricsPlus (open source server, community-hosted mirrors). Mirrors come and go: on 22 Dec 2026
 * only the binimum one answered. Add more here if you host or find one.
 */
class LyricsPlusProvider(
    private val http: LyricsHttp,
    private val mirrors: List<String> = listOf("https://lyricsplus.binimum.org"),
) : LyricsProvider {
    override val id = "lyricsplus"
    override val name = "LyricsPlus"
    override val bestSync = SyncType.WORD

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        var lastError: IOException? = null
        for (mirror in mirrors) {
            try {
                val body = http.getJson(
                    "$mirror/v2/lyrics/get",
                    "title" to Matching.cleanTitle(query.title),
                    "artist" to Matching.primaryArtist(query.artist),
                    "album" to query.album,
                    "duration" to query.durationSec,
                )
                return body?.let { parse(query, it) }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("No LyricsPlus mirror configured")
    }

    private fun parse(query: TrackQuery, body: JsonElement): Lyrics? {
        val meta = body["metadata"]
        // Its search sometimes returns a different song, so check what we can.
        val title = meta["title"].string
        if (title != null && Matching.score(query, title, meta["artist"].string.orEmpty(), null) == null) return null
        val wordTimed = body["type"].string.equals("Word", ignoreCase = true)
        val lines = body["lyrics"].array.map { l ->
            val start = l["time"].number?.toLong() ?: 0
            val words = if (!wordTimed) emptyList() else l["syllabus"].array.map { w ->
                val at = w["time"].number?.toLong() ?: start
                LyricWord(w["text"].string.orEmpty(), at, at + (w["duration"].number?.toLong() ?: 0), w["isBackground"].boolean == true)
            }.foldSpaces()
            LyricLine(l["text"].string.orEmpty().trim(), start, start + (l["duration"].number?.toLong() ?: 0), words)
        }.let { Credits.strip(it, query.artist) }
        if (lines.isEmpty()) return null
        val wanted = query.durationSec?.takeIf { it > 0 }
        if (wanted != null) {
            val total = meta["totalDuration"].string?.let(TtmlParser::time)
            if (total != null && abs(total / 1000.0 - wanted) > 5) return null
            if (total == null && (lines.last().startMs ?: 0) > (wanted + 5) * 1000L) return null
        }
        val source = meta["source"].string
        return Lyrics(lines, if (source == null) name else "$name ($source)", creditUrl = meta["sourceUrl"].string)
    }
}
