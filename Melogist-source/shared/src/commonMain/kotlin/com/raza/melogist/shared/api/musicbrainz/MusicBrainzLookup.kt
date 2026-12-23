/*
 * Melogist — optional MusicBrainz recording lookup
 * Licensed under GPL-3.0-or-later.
 */
package com.raza.melogist.shared.api.musicbrainz

import com.raza.melogist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A candidate, not a verified match for the user's track. */
data class RecordingCandidate(val title: String, val artists: String, val date: String?, val id: String, val isrcs: List<String>)

object MusicBrainzLookup {
    private val client: HttpClient by lazy { createHttpClient() }
    private val json = Json { ignoreUnknownKeys = true }

    /** Called only after the user explicitly requests a lookup. */
    suspend fun search(title: String, artist: String): List<RecordingCandidate> {
        require(title.isNotBlank())
        // A plain search query avoids treating song titles as Lucene field expressions.
        val query = listOf(title.trim(), artist.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val encoded = query.encodeURLParameter(spaceToPlus = false)
        val response = client.get("https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=5") {
            header("User-Agent", "Melogist/2.1 (https://github.com/gtav527724-sys/Melogist)")
            header("Accept", "application/json")
        }
        check(response.status.isSuccess()) { "MusicBrainz returned ${response.status.value}" }
        return parse(response.bodyAsText())
    }

    internal fun parse(payload: String): List<RecordingCandidate> {
        val root = json.parseToJsonElement(payload) as? JsonObject ?: return emptyList()
        val recordings = root["recordings"] as? JsonArray ?: return emptyList()
        return recordings.mapNotNull { item ->
            val record = item as? JsonObject ?: return@mapNotNull null
            val id = record.string("id")?.takeIf { it.matches(Regex("[0-9a-fA-F-]{36}")) } ?: return@mapNotNull null
            val title = record.string("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val credits = (record["artist-credit"] as? JsonArray).orEmpty().mapNotNull { credit ->
                val entry = credit as? JsonObject ?: return@mapNotNull null
                entry.string("name") ?: (entry["artist"] as? JsonObject)?.string("name")
            }.joinToString(", ")
            val isrcs = (record["isrcs"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            RecordingCandidate(title, credits, record.string("first-release-date"), id, isrcs)
        }
    }
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
