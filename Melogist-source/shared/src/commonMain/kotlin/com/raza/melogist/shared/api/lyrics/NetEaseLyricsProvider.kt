/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * NetEase Cloud Music (unofficial public endpoints), word-timed YRC or line-synced LRC.
 *
 * The catalogue is strong for Chinese, Japanese and Korean releases and covers most
 * international hits too, so it fills the gap the western-only sources leave.
 */
class NetEaseLyricsProvider(
    private val httpClient: HttpClient,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private const val REFERER = "https://music.163.com/"
        private const val DURATION_TOLERANCE_SEC = 6.0
    }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? {
        val cleanedTitle = LyricsMatch.cleanTitle(title)
        val cleanedArtist = LyricsMatch.primaryArtist(artist)
        if (cleanedTitle.isBlank()) return null

        val song = findSong(cleanedTitle, cleanedArtist, album, duration) ?: return null
        val songId = song.id ?: return null

        val lyricBody =
            httpClient
                .prepareGet("https://music.163.com/api/song/lyric") {
                    expectMissingLyrics()
                    header("Referer", REFERER)
                    parameter("id", songId)
                    parameter("lv", 1)
                    parameter("tv", -1)
                    parameter("yv", -1)
                }.readLyricsText() ?: return null

        val root = runCatching { json.parseToJsonElement(lyricBody).jsonObject }.getOrNull() ?: return null

        // Word timing beats line timing: keep it as enhanced LRC, it degrades to plain LRC everywhere else.
        root["yrc"]?.jsonObject?.get("lyric")?.asText()?.let(::yrcToLrc)?.takeIf { it.isNotBlank() }?.let { return it }
        root["lrc"]?.jsonObject?.get("lyric")?.asText()?.let(::cleanLrc)?.takeIf { it.isNotBlank() }?.let { return it }
        val translated = root["tlyric"]?.jsonObject?.get("lyric")?.asText()?.let(::cleanLrc)
        return translated?.takeIf { it.isNotBlank() }
    }

    private class Song(
        val id: String?,
        val name: String?,
        val artist: String?,
        val durationSec: Double?,
    )

    private suspend fun findSong(
        title: String,
        artist: String,
        album: String?,
        duration: Long?,
    ): Song? {
        val query = listOfNotNull(title, artist.ifBlank { null }, album?.ifBlank { null }).joinToString(" ")
        val body =
            httpClient
                .prepareGet("https://music.163.com/api/search/get") {
                    expectMissingLyrics()
                    header("Referer", REFERER)
                    parameter("s", query)
                    parameter("type", 1)
                    parameter("limit", 10)
                    parameter("offset", 0)
                }.readLyricsText() ?: return null

        val songs =
            runCatching {
                json.parseToJsonElement(body)
                    .jsonObject["result"]
                    ?.jsonObject
                    ?.get("songs")
                    ?.jsonArray
                    .orEmpty()
                    .map { element: JsonElement ->
                        val obj = element.jsonObject
                        Song(
                            id = obj["id"]?.jsonPrimitive?.contentOrNull,
                            name = obj["name"]?.jsonPrimitive?.contentOrNull,
                            artist = obj["artists"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }?.joinToString(", "),
                            durationSec = obj["duration"]?.jsonPrimitive?.doubleOrNull?.div(1000.0),
                        )
                    }
            }.getOrNull().orEmpty()

        return LyricsMatch.best(
            wantedTitle = title,
            wantedArtist = artist,
            wantedDurationSec = duration,
            items = songs,
            title = { it.name },
            artist = { it.artist },
            durationSec = { it.durationSec },
            bonus = { if (it.id != null) 1 else 0 },
        )
    }

}

/** Null-safe string read: a changed API field means "not found", never a crash. */
private fun JsonElement?.asText(): String? = (this as? JsonPrimitive)?.contentOrNull

/** NetEase credit prefixes and notices ("作词: ...", "QQ音乐享有...") are not lyrics. */
private val CREDIT_LINE =
    Regex(
        """^\s*(作词|作詞|作曲|编曲|編曲|制作人|製作人|制作|製作|混音|母带|母帶|监制|監製|和声|和聲|吉他|贝斯|貝斯|鼓|键盘|鍵盤|录音|錄音|出品|发行|發行|原词|原詞|原曲|原唱|演唱|翻译|翻譯|译词|譯詞|Lyrics by|Composed by|Produced by|Written by|Arranged by)\s*(?::|：)""",
        RegexOption.IGNORE_CASE,
    )
private val NOTICE_LINE = Regex("""(未經|未经).*(許可|许可|授权|授權)|TME享有|QQ音乐享有""")
private const val INSTRUMENTAL_NOTICE = "纯音乐，请欣赏"

private val YRC_LINE = Regex("""^\[(\d+),(\d+)\](.*)$""")
private val YRC_WORD = Regex("""\((\d+),(\d+),-?\d+\)""")

/**
 * `[start,dur](wordStart,wordDur,0)word(...)` -> enhanced LRC (`[mm:ss.xx]<mm:ss.xx>word`), so the
 * word timing NetEase sends survives into the app's existing lyrics renderer. Credit lines dropped.
 */
internal fun yrcToLrc(yrc: String): String =
    yrc.lineSequence()
        .mapNotNull { raw ->
            val match = YRC_LINE.find(raw.trim()) ?: return@mapNotNull null
            val start = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val body = match.groupValues[3]
            val tags = YRC_WORD.findAll(body).toList()
            val text = YRC_WORD.replace(body, "").replace("  ", " ").trim()
            if (
                text.isEmpty() ||
                CREDIT_LINE.containsMatchIn(text) ||
                NOTICE_LINE.containsMatchIn(text) ||
                INSTRUMENTAL_NOTICE in text
            ) {
                null
            } else if (tags.isEmpty()) {
                "[${lrcStamp(start)}]$text"
            } else {
                buildString {
                    append('[').append(lrcStamp(start)).append(']')
                    tags.forEachIndexed { index, tag ->
                        val wordStart = tag.groupValues[1].toLongOrNull() ?: start
                        val end = tags.getOrNull(index + 1)?.range?.first ?: body.length
                        val word = body.substring(tag.range.last + 1, end)
                        if (word.isNotBlank()) append('<').append(lrcStamp(wordStart)).append('>').append(word)
                    }
                }
            }
        }.joinToString("\n")

/** Drops the credit/notice lines and metadata tags from a plain LRC body. */
internal fun cleanLrc(lrc: String): String =
    lrc.lineSequence()
        .filterNot { it.isBlank() }
        .filterNot { CREDIT_LINE.containsMatchIn(it.substringAfter(']')) }
        .filterNot { NOTICE_LINE.containsMatchIn(it) }
        .filterNot { INSTRUMENTAL_NOTICE in it }
        .joinToString("\n")

/** `[mm:ss.xx]` stamp for a millisecond position. */
internal fun lrcStamp(ms: Long): String {
    val centis = ms.coerceAtLeast(0) / 10
    val minutes = centis / 6000
    val seconds = centis / 100 % 60
    val hundredths = centis % 100
    return "${minutes.pad2()}:${seconds.pad2()}.${hundredths.pad2()}"
}

private fun Long.pad2(): String = if (this < 10) "0$this" else toString()
