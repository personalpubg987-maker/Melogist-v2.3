package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.boolean
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.number
import com.ktmusic.lyrics.http.string
import com.ktmusic.lyrics.match.Matching
import kotlinx.serialization.json.JsonElement

/**
 * Every fallback for songs YouTube cannot play right now, fastest first. Each one asks the service for an address it
 * hands out itself; none decrypts a stream or signs requests as another app.
 */
fun audioSources(
    http: SourceHttp,
    jamendoClientId: String,
): List<MediaSource> =
    listOfNotNull(
        JioSaavnSource(http),
        NetEaseSource(http),
        QqMusicSource(http),
        KuGouSource(http),
        AudiusSource(http),
        jamendoClientId.takeIf(String::isNotBlank)?.let { JamendoSource(http, it) },
        ArchiveAudioSource(http),
        SoundCloudSource(http),
        CcMixterSource(http),
    )

private const val HOUR_MS = 3_600_000L

private fun inHours(hours: Int) = System.currentTimeMillis() + hours * HOUR_MS

private fun JsonElement?.names(key: String): String = array.mapNotNull { it[key].string }.joinToString(", ")

/** Hindi, Punjabi and Urdu catalogue. Its server signs the address, which is what its own web player asks for too. */
class JioSaavnSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "jiosaavn"
    private val headers = mapOf("Referer" to "https://www.jiosaavn.com/")

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                API,
                "__call" to "search.getResults",
                "cc" to "in",
                "n" to 10,
                "p" to 1,
                "q" to query.searchText(),
                "_format" to "json",
                "ctx" to "wap6",
                "_marker" to 0,
                headers = headers,
            )
        val song =
            query.bestRecording(
                found["results"].array,
                title = { it["song"].string?.unescapeHtml() },
                artist = { it["primary_artists"].string?.unescapeHtml() },
                durationSec = { it["duration"].number },
            ) ?: return null
        val token = song["encrypted_media_url"].string ?: return null
        val url =
            http.api
                .getJson(
                    API,
                    "__call" to "song.generateAuthToken",
                    "url" to token,
                    "bitrate" to 128,
                    "api_version" to 4,
                    "_format" to "json",
                    "ctx" to "web6dot0",
                    "_marker" to 0,
                    headers = headers,
                )["auth_url"]
                .string
                ?.asHttps()
                ?.takeIf { it.startsWith("https://") } ?: return null
        val size = http.mediaSize(url, headers) ?: return null
        if (!isWholeSong(size, 96, song["duration"].number)) return null
        val expires = Regex("[?&]Expires=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1_000)
        return StreamHandle(url, id, "audio/mp4", 128, expires ?: inHours(1), headers)
    }

    private companion object {
        const val API = "https://www.jiosaavn.com/api.php"
    }
}

/** Songs NetEase lets other sites embed. Members-only songs redirect to an error page and count as a miss. */
class NetEaseSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "netease"

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                "https://music.163.com/api/search/get",
                "s" to query.searchText(),
                "type" to 1,
                "limit" to 10,
                headers = mapOf("Referer" to "https://music.163.com/"),
            )
        val song =
            query.bestRecording(
                found["result"]["songs"].array,
                title = { it["name"].string },
                artist = { it["artists"].names("name") },
                durationSec = { it["duration"].number?.div(1_000) },
            ) ?: return null
        val songId = song["id"].string ?: return null
        val url = http.redirectOf("https://music.163.com/song/media/outer/url?id=$songId.mp3")?.asHttps() ?: return null
        if (url.substringBefore('?').endsWith("/404") || !url.startsWith("https://")) return null
        val size = http.mediaSize(url) ?: return null
        if (!isWholeSong(size, 128, song["duration"].number?.div(1_000))) return null
        return StreamHandle(url, id, "audio/mpeg", 128, System.currentTimeMillis() + 20 * 60_000L)
    }
}

class QqMusicSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "qq"
    private val headers = mapOf("Referer" to "https://y.qq.com/")

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val hits =
            http.api.getJson(
                "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg",
                "format" to "json",
                "key" to query.searchText(),
                headers = headers,
            )
        val mids = hits["data"]["song"]["itemlist"].array.mapNotNull { it["mid"].string }
        if (mids.isEmpty()) return null
        val details =
            http.api.getJson(
                "https://c.y.qq.com/v8/fcg-bin/fcg_play_single_song.fcg",
                "format" to "json",
                "songmid" to mids.joinToString(","),
                headers = headers,
            )
        val song =
            query.bestRecording(
                details["data"].array,
                title = { it["name"].string },
                artist = { it["singer"].names("name") },
                durationSec = { it["interval"].number },
            ) ?: return null
        val mid = song["mid"].string?.takeIf { it.all(Char::isLetterOrDigit) } ?: return null
        val request =
            """{"req_0":{"module":"vkey.GetVkeyServer","method":"CgiGetVkey","param":{"guid":"10000","songmid":["$mid"],""" +
                """"songtype":[0],"uin":"0","loginflag":1,"platform":"20"}},"comm":{"uin":0,"format":"json","ct":24,"cv":0}}"""
        val answer = http.api.getJson("https://u.y.qq.com/cgi-bin/musicu.fcg", "format" to "json", "data" to request, headers = headers)
        val data = answer["req_0"]["data"]
        val path = data["midurlinfo"].array.firstOrNull()["purl"].string?.takeIf { it.isNotBlank() } ?: return null
        val server = data["sip"].array.firstNotNullOfOrNull { it.string?.takeIf(String::isNotBlank) } ?: "https://dl.stream.qqmusic.qq.com/"
        val url = (server + path).asHttps()
        val size = http.mediaSize(url, headers) ?: return null
        if (!isWholeSong(size, 48, song["interval"].number)) return null
        return StreamHandle(url, id, if (".mp3" in path) "audio/mpeg" else "audio/mp4", 96, inHours(2), headers)
    }
}

class KuGouSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "kugou"

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                "https://mobileservice.kugou.com/api/v3/search/song",
                "format" to "json",
                "keyword" to query.searchText(),
                "page" to 1,
                "pagesize" to 10,
                "showtype" to 1,
            )
        val song =
            query.bestRecording(
                found["data"]["info"].array,
                title = { it["songname"].string },
                artist = { it["singername"].string?.replace("、", ", ") },
                durationSec = { it["duration"].number },
            ) ?: return null
        val info =
            http.api.getJson("https://m.kugou.com/app/i/getSongInfo.php", "cmd" to "playInfo", "hash" to song["hash"].string.orEmpty())
        val url = info["url"].string?.asHttps()?.takeIf { it.startsWith("https://") } ?: return null
        val kbps = info["bitRate"].number?.let { (it / 1_000).toInt() }?.takeIf { it > 0 } ?: 128
        val size = http.mediaSize(url) ?: return null
        if (!isWholeSong(size, kbps, song["duration"].number)) return null
        return StreamHandle(url, id, "audio/mpeg", kbps, inHours(2))
    }
}

/** Open platform where artists publish their own music. */
class AudiusSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "audius"

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found = http.api.getJson("$API/search", "query" to query.searchText(), "limit" to 10, "app_name" to APP)
        val track =
            query.bestRecording(
                found["data"].array.filter { it["is_streamable"].boolean != false },
                title = { it["title"].string?.withoutArtistPrefix(query) },
                artist = { it["user"]["name"].string },
                durationSec = { it["duration"].number },
            ) ?: return null
        val url =
            http.api.getJson("$API/${track["id"].string}/stream", "app_name" to APP, "no_redirect" to true)["data"].string ?: return null
        http.mediaSize(url) ?: return null
        return StreamHandle(url, id, "audio/mpeg", 320, inHours(1))
    }

    private companion object {
        const val API = "https://api.audius.co/v1/tracks"
        const val APP = "Melogist"
    }
}

/** Creative Commons catalogue. Used only when the build has a client id from developer.jamendo.com. */
class JamendoSource(
    private val http: SourceHttp,
    private val clientId: String,
) : MediaSource {
    override val id = "jamendo"

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                "https://api.jamendo.com/v3.0/tracks/",
                "client_id" to clientId,
                "search" to query.searchText(),
                "limit" to 10,
                "audioformat" to "mp32",
                "format" to "json",
            )
        val track =
            query.bestRecording(
                found["results"].array,
                title = { it["name"].string },
                artist = { it["artist_name"].string },
                durationSec = { it["duration"].number },
            ) ?: return null
        val url = track["audio"].string?.takeIf { it.startsWith("https://") } ?: return null
        return StreamHandle(url, id, "audio/mpeg", 320)
    }
}

class ArchiveAudioSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "archive"

    override suspend fun resolve(query: TrackQuery): StreamHandle? =
        archiveFile(http, query, "audio", listOf(".mp3", ".m4a", ".ogg", ".flac")) { file, creator ->
            Matching.score(query, file["title"].string ?: return@archiveFile false, creator, file.seconds()) != null
        }?.let { (url, _) ->
            val type =
                when (url.substringAfterLast('.')) {
                    "ogg" -> "audio/ogg"
                    "flac" -> "audio/flac"
                    "m4a" -> "audio/mp4"
                    else -> "audio/mpeg"
                }
            StreamHandle(url, id, type)
        }
}

/** "215.34" or "3:35". */
internal fun JsonElement?.seconds(): Double? {
    val text = this["length"].string ?: return null
    if (':' !in text) return text.toDoubleOrNull()
    return text.split(':').fold(0.0) { total, part -> total * 60 + (part.toDoubleOrNull() ?: return null) }
}

/** The first file of the search's top items that [accept] takes, in the order of [extensions]. Files of unknown length are skipped. */
internal suspend fun archiveFile(
    http: SourceHttp,
    query: TrackQuery,
    mediaType: String,
    extensions: List<String>,
    accept: (JsonElement, String) -> Boolean,
): Pair<String, JsonElement>? {
    fun words(text: String) = text.replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim()
    val title = words(Matching.cleanTitle(query.title))
    val artist = words(Matching.primaryArtist(query.artist))
    if (title.isEmpty() || artist.isEmpty()) return null
    val found =
        http.api.getJson(
            "https://archive.org/advancedsearch.php",
            "q" to "($title) AND ($artist) AND mediatype:$mediaType",
            "fl[]" to "identifier",
            "rows" to 3,
            "output" to "json",
        )
    for (item in found["response"]["docs"].array) {
        val identifier = item["identifier"].string ?: continue
        val metadata = http.api.getJson("https://archive.org/metadata/$identifier")
        val creator = metadata["metadata"]["creator"].let { it.string ?: it.array.mapNotNull { name -> name.string }.joinToString(", ") }
        val matches =
            metadata["files"].array.filter { file ->
                file.seconds() != null && extensions.any { file["name"].string.orEmpty().endsWith(it, ignoreCase = true) } &&
                    accept(file, file["artist"].string ?: creator)
            }
        val file =
            matches.minByOrNull { file -> extensions.indexOfFirst { file["name"].string.orEmpty().endsWith(it, ignoreCase = true) } } ?: continue
        val path = file["name"].string.orEmpty().split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        return "https://archive.org/download/$identifier/$path" to file
    }
    return null
}

class SoundCloudSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "soundcloud"

    @Volatile private var clientId: String? = null

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val key = clientId ?: findClientId()?.also { clientId = it } ?: return null
        val found =
            http.api.getJson(
                "https://api-v2.soundcloud.com/search/tracks",
                "q" to query.searchText(),
                "limit" to 10,
                "client_id" to key,
                missing = setOf(401, 403, 404),
            )
        if (found == null) {
            // The public id rotates; the next song reads the new one.
            clientId = null
            return null
        }
        val track =
            query.bestRecording(
                // "SNIP" tracks are 30 second previews for people without a subscription.
                found["collection"].array.filter { it["policy"].string != "SNIP" && it["streamable"].boolean != false },
                title = { it["title"].string?.withoutArtistPrefix(query) },
                artist = { it["publisher_metadata"]["artist"].string ?: it["user"]["username"].string },
                durationSec = { it["duration"].number?.div(1_000) },
            ) ?: return null
        val streams = track["media"]["transcodings"].array.filter { it["snipped"].boolean != true }
        val stream =
            streams.firstOrNull { it["format"]["protocol"].string == "progressive" }
                ?: streams.firstOrNull { it["format"]["protocol"].string == "hls" } ?: return null
        val url =
            http.api
                .getJson(
                    stream["url"].string ?: return null,
                    "client_id" to key,
                    "track_authorization" to track["track_authorization"].string,
                )["url"]
                .string ?: return null
        val hls = stream["format"]["protocol"].string == "hls"
        return StreamHandle(url, id, if (hls) HLS_MIME_TYPE else "audio/mpeg", 128, System.currentTimeMillis() + 10 * 60_000L)
    }

    private suspend fun findClientId(): String? {
        val page = http.api.get("https://soundcloud.com/") ?: return null
        val scripts = Regex("""src="(https://a-v2\.sndcdn\.com/assets/[^"]+\.js)"""").findAll(page).map { it.groupValues[1] }.toList()
        for (script in scripts.asReversed().take(4)) {
            Regex("""client_id\s*[:=]\s*"([A-Za-z0-9]{32})"""").find(http.api.get(script).orEmpty())?.let { return it.groupValues[1] }
        }
        return null
    }
}

internal const val HLS_MIME_TYPE = "application/x-mpegURL"

/** Uploads are often called "Artist - Song", which would not equal the song's title. */
private fun String.withoutArtistPrefix(query: TrackQuery): String {
    val artist = Matching.normalize(Matching.primaryArtist(query.artist))
    return if (artist.isNotEmpty() && " - " in this && artist in Matching.normalize(substringBefore(" - "))) substringAfter(" - ") else this
}

class CcMixterSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "ccmixter"
    private val headers = mapOf("Referer" to "https://ccmixter.org/")

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found = http.api.getJson("https://ccmixter.org/api/query", "search" to query.searchText(), "f" to "json", "limit" to 10)

        fun JsonElement?.playable() = this["files"].array.firstOrNull { it["download_url"].string.orEmpty().endsWith(".mp3") }

        val upload =
            query.bestRecording(
                found.array,
                title = { it["upload_name"].string },
                artist = { it["user_real_name"].string ?: it["user_name"].string },
                durationSec = { upload ->
                    upload.playable()["file_format_info"]["ps"].string?.split(':')
                        ?.fold(0.0) { total, part -> total * 60 + (part.toDoubleOrNull() ?: 0.0) }
                },
            ) ?: return null
        val url = upload.playable()["download_url"].string?.asHttps() ?: return null
        http.mediaSize(url, headers) ?: return null
        return StreamHandle(url, id, "audio/mpeg", headers = headers)
    }
}
