/*
 * Melogist (C) 2026 — Internet Archive (archive.org) source
 * Licensed under GPL-3.0
 */

package com.raza.melogist.shared.api.archive

import com.raza.melogist.shared.model.AlbumTiny
import com.raza.melogist.shared.model.ArtistTiny
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.decodeURLPart
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

const val ARCHIVE_ID_PREFIX = "ia:"

private const val ARCHIVE_SEARCH_URL = "https://archive.org/advancedsearch.php"
private const val ARCHIVE_METADATA_URL = "https://archive.org/metadata"
private const val ARCHIVE_DOWNLOAD_URL = "https://archive.org/download"
private const val ARCHIVE_IMAGE_URL = "https://archive.org/services/img"
private const val ARCHIVE_USER_AGENT = "Melogist/1.2 (Android; Internet Archive source)"

/** One searchable collection/item on archive.org. */
data class ArchiveAlbum(
    val identifier: String,
    val title: String,
    val creator: String,
    val year: String?,
    val coverUrl: String,
)

/** One playable audio file inside an archive.org item. */
data class ArchiveTrack(
    val song: SongItem,
    val identifier: String,
    val fileName: String,
)

/**
 * Internet Archive (archive.org) search + playback metadata.
 *
 * Song ids produced here are prefixed with [ARCHIVE_ID_PREFIX] so the stream resolver can tell
 * them apart from YouTube video ids and hand back a direct download URL instead of extracting.
 */
object InternetArchiveClient {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val client: HttpClient by lazy { createHttpClient() }

    /** Derivative streaming formats first: they are small, seekable and phone friendly. */
    private val preferredFormats =
        listOf(
            "vbr mp3",
            "128kbps mp3",
            "mp3",
            "ogg vorbis",
            "vbr m4a",
            "mp4 audio",
            "flac",
            "64kbps mp3",
            "1200bps mp3",
            "apple lossless",
        )

    private val audioExtensions = listOf("mp3", "ogg", "oga", "opus", "m4a", "mp4", "flac", "wav", "aac")

    fun cover(identifier: String): String = "$ARCHIVE_IMAGE_URL/$identifier"

    fun download(identifier: String, fileName: String): String =
        "$ARCHIVE_DOWNLOAD_URL/${identifier.encodeURLPathPart()}/${fileName.encodeURLPathPart()}"

    fun songId(identifier: String, fileName: String): String =
        ARCHIVE_ID_PREFIX + identifier + ":" + fileName.encodeURLParameter(spaceToPlus = false)

    fun isArchiveId(id: String): Boolean = id.startsWith(ARCHIVE_ID_PREFIX)

    /** Splits an [songId] back into its archive.org identifier and file name. */
    fun parse(id: String): Pair<String, String>? {
        if (!isArchiveId(id)) return null
        val body = id.removePrefix(ARCHIVE_ID_PREFIX)
        val separator = body.indexOf(':')
        if (separator <= 0 || separator >= body.lastIndex) return null
        val identifier = body.substring(0, separator)
        val encoded = body.substring(separator + 1)
        val fileName = runCatching { encoded.decodeURLPart() }.getOrDefault(encoded)
        if (identifier.isBlank() || fileName.isBlank()) return null
        return identifier to fileName
    }

    fun userAgent(): String = ARCHIVE_USER_AGENT

    /** Searches audio items. Returns an empty list when the query is blank or the API misbehaves. */
    suspend fun search(query: String, rows: Int = 25): List<ArchiveAlbum> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val url =
            ARCHIVE_SEARCH_URL +
                "?q=" +
                "$trimmed AND mediatype:(audio)".encodeURLParameter(spaceToPlus = false) +
                "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=creator&fl%5B%5D=year" +
                "&sort%5B%5D=" +
                "downloads desc".encodeURLParameter(spaceToPlus = false) +
                "&rows=${rows.coerceIn(1, 100)}&page=1&output=json"
        val payload = runCatching { client.get(url).bodyAsText() }.getOrNull() ?: return emptyList()
        val docs =
            runCatching { json.parseToJsonElement(payload).jsonObject["response"]?.jsonObject?.get("docs")?.jsonArray }
                .getOrNull() ?: return emptyList()
        return docs.mapNotNull { element ->
            val doc = element as? JsonObject ?: return@mapNotNull null
            val identifier = doc.text("identifier") ?: return@mapNotNull null
            if (identifier.isBlank()) return@mapNotNull null
            ArchiveAlbum(
                identifier = identifier,
                title = doc.text("title") ?: identifier,
                creator = doc.text("creator") ?: "",
                year = doc.text("year"),
                coverUrl = cover(identifier),
            )
        }
    }

    /** Lists the playable audio files of one archive.org item, best format first. */
    suspend fun tracks(identifier: String): List<ArchiveTrack> {
        val payload = runCatching { client.get("$ARCHIVE_METADATA_URL/${identifier.encodeURLPathPart()}").bodyAsText() }.getOrNull()
            ?: return emptyList()
        val root = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return emptyList()
        val files = root["files"]?.jsonArray ?: return emptyList()

        val meta = root["metadata"]?.jsonObject
        val itemTitle = meta?.text("title") ?: identifier
        val itemCreator = meta?.text("creator") ?: meta?.text("uploader") ?: "Internet Archive"
        val itemYear = meta?.text("date")?.take(4)?.toIntOrNull()

        data class Candidate(
            val fileName: String,
            val format: String,
            val title: String?,
            val artist: String?,
            val duration: Long?,
        )

        val candidates =
            files.mapNotNull { element ->
                val file = element as? JsonObject ?: return@mapNotNull null
                val name = file.text("name") ?: return@mapNotNull null
                if (name.contains('/')) return@mapNotNull null
                val extension = name.substringAfterLast('.', "").lowercase()
                if (extension !in audioExtensions) return@mapNotNull null
                val format = file.text("format") ?: extension
                // Skip lossless/original rips when a streaming derivative exists for the same item.
                Candidate(
                    fileName = name,
                    format = format,
                    title = file.text("title"),
                    artist = file.text("artist") ?: file.text("creator"),
                    duration = parseDuration(file.text("length")),
                )
            }

        if (candidates.isEmpty()) return emptyList()

        // archive.org keeps the same track in several formats (a FLAC original plus MP3/OGG
        // derivatives), so pick the best-ranked format per file stem: no duplicates, album order kept.
        val chosen =
            candidates
                .groupBy { it.fileName.substringBeforeLast('.').lowercase() }
                .map { (_, group) -> group.minByOrNull { candidate -> formatRank(candidate.format) } ?: group.first() }
                .sortedBy { it.fileName.lowercase() }
                .take(MAX_TRACKS)

        return chosen.mapIndexed { index, candidate ->
            ArchiveTrack(
                identifier = identifier,
                fileName = candidate.fileName,
                song =
                    SongItem(
                        id = songId(identifier, candidate.fileName),
                        title = candidate.title?.takeIf { it.isNotBlank() } ?: candidate.fileName.substringBeforeLast('.'),
                        thumbnail = cover(identifier),
                        artists = listOf(ArtistTiny(id = null, name = candidate.artist?.takeIf { it.isNotBlank() } ?: itemCreator)),
                        album = AlbumTiny(id = identifier, name = itemTitle),
                        duration = candidate.duration,
                        year = itemYear,
                        trackNumber = index + 1,
                        totalTrackCount = chosen.size,
                        queueSourceTitle = itemTitle,
                    ),
            )
        }
    }

    private const val MAX_TRACKS = 200

    private fun formatRank(format: String): Int {
        val lower = format.lowercase()
        val index = preferredFormats.indexOfFirst { lower.contains(it) }
        return if (index < 0) preferredFormats.size else index
    }

    /** archive.org reports length as "245.67" seconds or "4:05" / "1:02:03". */
    internal fun parseDuration(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        value.toDoubleOrNull()?.let { seconds ->
            return if (seconds > 0) seconds.toLong() else null
        }
        if (!value.contains(':')) return null
        val parts = value.split(':')
        if (parts.size < 2 || parts.size > 3) return null
        var total = 0L
        for (part in parts) {
            val number = part.toDoubleOrNull() ?: return null
            total = total * 60 + number.toLong()
        }
        return total.takeIf { it > 0 }
    }

    /** archive.org returns some fields as a plain string and others as an array of strings. */
    private fun JsonObject.text(key: String): String? {
        val element = get(key) ?: return null
        return when (element) {
            is JsonArray -> element.firstNotNullOfOrNull { (it as? JsonElement)?.primitiveText() }
            else -> element.primitiveText()
        }?.takeIf { it.isNotBlank() }
    }

    private fun JsonElement.primitiveText(): String? =
        runCatching { jsonPrimitive.content }.getOrNull()?.takeIf { it.isNotBlank() && it != "null" }
}
