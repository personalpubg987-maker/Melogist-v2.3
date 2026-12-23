/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * QQ Music (unofficial public endpoints), line-synced LRC.
 *
 * Its suggestions endpoint carries no durations, so song details are fetched first and the
 * match is decided on title + artist + length before any lyric is downloaded.
 */
class QqMusicLyricsProvider(
    private val httpClient: HttpClient,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val referer = mapOf("Referer" to "https://y.qq.com/")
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

        val mids = searchMids(cleanedTitle, cleanedArtist) ?: return null
        val song = findSong(mids, cleanedTitle, cleanedArtist, duration) ?: return null
        val songMid = song.mid ?: return null

        val body =
            httpClient
                .prepareGet("https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg") {
                    expectMissingLyrics()
                    referer.forEach { (key, value) -> header(key, value) }
                    parameter("format", "json")
                    parameter("songmid", songMid)
                    parameter("nobase64", 1)
                }.readLyricsText() ?: return null

        val raw = runCatching { json.parseToJsonElement(body).jsonObject["lyric"]?.jsonPrimitive?.contentOrNull }.getOrNull() ?: return null
        val lrc = cleanLrc(unescapeLyricEntities(raw))
        return lrc.takeIf { it.isNotBlank() }
    }

    private class Song(
        val mid: String?,
        val name: String?,
        val artist: String?,
        val durationSec: Double?,
    )

    private suspend fun searchMids(
        title: String,
        artist: String,
    ): List<String>? {
        val body =
            httpClient
                .prepareGet("https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg") {
                    expectMissingLyrics()
                    referer.forEach { (key, value) -> header(key, value) }
                    parameter("format", "json")
                    parameter("key", "$title $artist".trim())
                }.readLyricsText() ?: return null
        val mids =
            runCatching {
                json.parseToJsonElement(body)
                    .jsonObject["data"]
                    ?.jsonObject
                    ?.get("song")
                    ?.jsonObject
                    ?.get("itemlist")
                    ?.jsonArray
                    .orEmpty()
                    .mapNotNull { it.jsonObject["mid"]?.jsonPrimitive?.contentOrNull }
            }.getOrNull().orEmpty()
        return mids.takeIf { it.isNotEmpty() }
    }

    private suspend fun findSong(
        mids: List<String>,
        title: String,
        artist: String,
        duration: Long?,
    ): Song? {
        val body =
            httpClient
                .prepareGet("https://c.y.qq.com/v8/fcg-bin/fcg_play_single_song.fcg") {
                    expectMissingLyrics()
                    referer.forEach { (key, value) -> header(key, value) }
                    parameter("format", "json")
                    parameter("songmid", mids.joinToString(","))
                }.readLyricsText() ?: return null

        val songs =
            runCatching {
                json.parseToJsonElement(body)
                    .jsonObject["data"]
                    .asArray()
                    .map { element: JsonElement ->
                        val obj = element.jsonObject
                        Song(
                            mid = obj["mid"]?.jsonPrimitive?.contentOrNull,
                            name = obj["name"]?.jsonPrimitive?.contentOrNull,
                            artist =
                                obj["singer"]
                                    ?.jsonArray
                                    ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                                    ?.joinToString(", "),
                            durationSec = obj["interval"]?.jsonPrimitive?.doubleOrNull,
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
        )
    }
}

private fun JsonElement?.asArray(): List<JsonElement> = (this as? kotlinx.serialization.json.JsonArray).orEmpty()

private val ENTITY = Regex("""&(#x[0-9a-fA-F]+|#\d+|amp|lt|gt|quot|apos|nbsp);""")

/** QQ Music returns HTML-escaped lyric bodies; decode them before parsing. */
internal fun unescapeLyricEntities(value: String): String {
    if ('&' !in value) return value
    return ENTITY.replace(value) { match ->
        when (val entity = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            else -> {
                val code =
                    if (entity.startsWith("#x")) {
                        entity.drop(2).toIntOrNull(16)
                    } else {
                        entity.drop(1).toIntOrNull()
                    }
                if (code == null || code < 0) match.value else code.toStringValue()
            }
        }
    }
}

private fun Int.toStringValue(): String = if (this <= 0xFFFF) toChar().toString() else "\uFFFD"
