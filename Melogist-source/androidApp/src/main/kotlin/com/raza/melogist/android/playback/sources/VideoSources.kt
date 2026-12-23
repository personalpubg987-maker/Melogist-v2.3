package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.array
import com.ktmusic.lyrics.http.get
import com.ktmusic.lyrics.http.number
import com.ktmusic.lyrics.http.string

/** Fallbacks for the video of a song YouTube has none for. A doubtful match is skipped rather than shown. */
fun videoSources(http: SourceHttp): List<MediaSource> = listOf(BilibiliSource(http), DailymotionSource(http), ArchiveVideoSource(http))

class BilibiliSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "bilibili"
    private val headers = mapOf("Referer" to "https://www.bilibili.com/")

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                "https://api.bilibili.com/x/web-interface/search/type",
                "search_type" to "video",
                "keyword" to query.searchText(),
                "page" to 1,
                headers = headers,
            )
        val video =
            found["data"]["result"].array.firstOrNull { hit ->
                query.isSameVideo(
                    hit["title"].string.orEmpty().replace(Regex("<[^>]+>"), "").unescapeHtml(),
                    hit["author"].string.orEmpty(),
                    hit["duration"].string?.split(':')?.fold(0.0) { total, part -> total * 60 + (part.toDoubleOrNull() ?: 0.0) },
                )
            } ?: return null
        val bvid = video["bvid"].string ?: return null
        val view = http.api.getJson("https://api.bilibili.com/x/web-interface/view", "bvid" to bvid, headers = headers)
        val cid = view["data"]["cid"].string ?: return null
        val play =
            http.api.getJson(
                "https://api.bilibili.com/x/player/playurl",
                "bvid" to bvid,
                "cid" to cid,
                "qn" to 64,
                "fnval" to 0,
                "platform" to "html5",
                headers = headers,
            )
        val parts = play["data"]["durl"].array
        // A video split into parts would stop at the end of the first.
        val url = parts.singleOrNull()["url"].string?.asHttps()?.takeIf { it.startsWith("https://") } ?: return null
        http.mediaSize(url, headers) ?: return null
        val height =
            when (play["data"]["quality"].number?.toInt()) {
                64 -> 720
                32 -> 480
                else -> 360
            }
        return StreamHandle(url, id, "video/mp4", expiresAtMs = System.currentTimeMillis() + 60 * 60_000L, headers = headers, height = height)
    }
}

class DailymotionSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "dailymotion"

    override suspend fun resolve(query: TrackQuery): StreamHandle? {
        val found =
            http.api.getJson(
                "https://api.dailymotion.com/videos",
                "search" to query.searchText(),
                "fields" to "id,title,duration,owner.screenname",
                "limit" to 10,
            )
        val video =
            found["list"].array.firstOrNull {
                query.isSameVideo(it["title"].string.orEmpty(), it["owner.screenname"].string.orEmpty(), it["duration"].number)
            } ?: return null
        val player = http.api.getJson("https://www.dailymotion.com/player/metadata/video/${video["id"].string}")
        if (player["protected_delivery"].string == "true") return null
        // The playlist lists every resolution, so the player steps down by itself on a slow connection.
        val auto = player["qualities"]["auto"]
        val url = (auto.array.firstOrNull() ?: auto)["url"].string ?: return null
        return StreamHandle(url, id, HLS_MIME_TYPE, expiresAtMs = System.currentTimeMillis() + 60 * 60_000L, height = 480)
    }
}

class ArchiveVideoSource(
    private val http: SourceHttp,
) : MediaSource {
    override val id = "archive_video"

    override suspend fun resolve(query: TrackQuery): StreamHandle? =
        archiveFile(http, query, "movies", listOf(".mp4", ".webm")) { file, creator ->
            query.isSameVideo(file["title"].string ?: file["name"].string.orEmpty(), creator, file.seconds())
        }?.let { (url, file) ->
            StreamHandle(url, id, if (url.endsWith(".webm")) "video/webm" else "video/mp4", height = file["height"].number?.toInt() ?: 480)
        }
}
