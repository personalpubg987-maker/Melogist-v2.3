/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * LyricsPlus (open-source server, community mirrors) — syllable timing when the mirror has it,
 * line timing otherwise.
 *
 * Mirrors come and go, so every configured mirror is tried in turn; the first that answers wins.
 * A mirror that fails is not cached, so the next lookup tries again.
 */
class LyricsPlusLyricsProvider(
    private val httpClient: HttpClient,
    private val mirrors: List<String> = DEFAULT_MIRRORS,
) {
    companion object {
        /** Only mirrors verified to answer are listed; add your own here if you host one. */
        val DEFAULT_MIRRORS: List<String> = listOf("https://lyricsplus.binimum.org")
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

        var lastError: Throwable? = null
        for (mirror in mirrors) {
            val body =
                try {
                    httpClient
                        .prepareGet("$mirror/v2/lyrics/get") {
                            expectMissingLyrics()
                            parameter("title", cleanedTitle)
                            parameter("artist", cleanedArtist)
                            parameter("album", album?.takeIf { it.isNotBlank() })
                            parameter("duration", duration?.takeIf { it > 0 })
                        }.readLyricsText()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    lastError = e
                    null
                } ?: continue

            parseLyricsPlusBody(body, cleanedTitle, cleanedArtist, duration)?.let { return it }
        }
        lastError?.let { if (it !is LyricsHttpStatusException) throw it }
        return null
    }
}

private val lyricsPlusJson = Json { ignoreUnknownKeys = true }

private val CREDIT_PREFIX =
    Regex(
        """^\s*(作词|作詞|作曲|编曲|編曲|制作|製作|翻译|翻譯|译词|譯詞|Lyrics by|Composed by|Produced by|Written by|Arranged by).*?(?::|：)""",
        RegexOption.IGNORE_CASE,
    )

private fun JsonElement?.asArray(): List<JsonElement> = (this as? JsonArray).orEmpty()

/**
 * Turns a LyricsPlus answer into LRC. Syllable-timed answers become enhanced LRC
 * (`[mm:ss.xx]<mm:ss.xx>word`), which the app's lyrics renderer already understands.
 * Returns null when the answer is another song or holds no usable lines.
 */
internal fun parseLyricsPlusBody(
    body: String,
    title: String,
    artist: String,
    duration: Long?,
): String? {
    val root = runCatching { lyricsPlusJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
    val metadata = root["metadata"]?.jsonObject

    // Its search sometimes answers with a different song; reject that instead of showing it.
    val resultTitle = metadata?.get("title")?.jsonPrimitive?.contentOrNull
    if (resultTitle != null) {
        val accepted =
            LyricsMatch.score(
                title = resultTitle,
                artist = metadata?.get("artist")?.jsonPrimitive?.contentOrNull.orEmpty(),
                songDurationSec = metadata?.get("totalDuration")?.let(::durationValueSec),
                wantedTitle = title,
                wantedArtist = artist,
                wantedDurationSec = duration,
            )
        if (accepted == null) return null
    }

    val lines = root["lyrics"].asArray()
    if (lines.isEmpty()) return null

    val wanted = duration?.takeIf { it > 0 }
    if (wanted != null) {
        val lastStartMs =
            lines.mapNotNull { it.jsonObject["time"]?.jsonPrimitive?.doubleOrNull }.maxOrNull() ?: 0.0
        // A lyric that runs minutes past the track is another recording.
        if (lastStartMs > (wanted + 5) * 1000.0) return null
    }

    val wordTimed = root["type"]?.jsonPrimitive?.contentOrNull.equals("Word", ignoreCase = true)
    val lrc =
        lines
            .mapNotNull { element ->
                val line = element.jsonObject
                val start = line["time"]?.jsonPrimitive?.doubleOrNull?.toLong() ?: return@mapNotNull null
                val text = line["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isEmpty() || CREDIT_PREFIX.containsMatchIn(text)) return@mapNotNull null
                val syllables =
                    if (!wordTimed) {
                        emptyList()
                    } else {
                        line["syllabus"].asArray().mapNotNull { syllable ->
                            val obj = syllable.jsonObject
                            val at = obj["time"]?.jsonPrimitive?.doubleOrNull?.toLong() ?: return@mapNotNull null
                            val word = obj["text"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            if (word.isBlank()) null else at to word
                        }
                    }
                if (syllables.isEmpty()) {
                    "[${lrcStamp(start)}]$text"
                } else {
                    buildString {
                        append('[').append(lrcStamp(start)).append(']')
                        syllables.forEach { (at, word) -> append('<').append(lrcStamp(at)).append('>').append(word) }
                    }
                }
            }.joinToString("\n")
    return lrc.takeIf { it.isNotBlank() }
}

/** `totalDuration` arrives as "3:44.147" or as plain seconds. */
private fun durationValueSec(element: JsonElement): Double? {
    val raw = element.jsonPrimitive.contentOrNull ?: return null
    if (raw.all { it.isDigit() || it == '.' }) return raw.toDoubleOrNull()
    val parts = raw.split(':')
    if (parts.size < 2) return null
    var seconds = 0.0
    for (part in parts) seconds = seconds * 60 + (part.toDoubleOrNull() ?: return null)
    return seconds
}
