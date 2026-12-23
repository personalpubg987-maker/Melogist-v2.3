package com.raza.melogist.android.playback.sources

import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.match.Matching
import com.ktmusic.lyrics.parse.TtmlParser
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Requests shared by every audio and video source. All of them say which app is asking. */
class SourceHttp(
    client: HttpClient,
    okHttp: OkHttpClient,
    val userAgent: String,
) {
    val api = LyricsHttp(client, userAgent, timeoutMs = 4_000)
    private val plain =
        okHttp
            .newBuilder()
            .callTimeout(4, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    private val following = plain.newBuilder().followRedirects(true).build()

    /** Where [url] redirects to, or null when it does not. */
    suspend fun redirectOf(url: String): String? =
        runInterruptible(Dispatchers.IO) {
            plain.newCall(Request.Builder().url(url).header("User-Agent", userAgent).build()).execute().use { it.header("Location") }
        }

    /** The size of the media at [url], or null when it cannot be played: an error page is not a song. */
    suspend fun mediaSize(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Long? =
        runInterruptible(Dispatchers.IO) {
            val request = Request.Builder().url(url).header("User-Agent", userAgent).header("Range", "bytes=0-1")
            headers.forEach { (name, value) -> request.header(name, value) }
            following.newCall(request.build()).execute().use { response ->
                val type = response.header("Content-Type").orEmpty()
                if (!response.isSuccessful || type.startsWith("text/") || type.startsWith("application/json")) return@use null
                response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                    ?: response.header("Content-Length")?.toLongOrNull()?.takeIf { response.code == 200 }
                    ?: 0L
            }
        }
}

/** Services accept only HTTPS here, and those that still print http:// links serve the same file over HTTPS. */
internal fun String.asHttps(): String = if (startsWith("http://")) "https://" + removePrefix("http://") else this

internal fun TrackQuery.searchText(): String = "${Matching.cleanTitle(title)} ${Matching.primaryArtist(artist)}".trim()

internal fun String.unescapeHtml(): String = TtmlParser.unescape(this)

/**
 * The hit that is this recording, or null. Hits of unknown length are never accepted. When the song's own length is
 * unknown, as for one opened from a link, both names have to be the same instead of only similar.
 */
internal fun <T> TrackQuery.bestRecording(
    items: List<T>,
    title: (T) -> String?,
    artist: (T) -> String?,
    durationSec: (T) -> Double?,
): T? {
    val timed = items.filter { (durationSec(it) ?: 0.0) > 0.0 }
    if ((this.durationSec ?: 0) > 0) return Matching.best(this, timed, title, artist, durationSec)
    val song = Matching.normalize(Matching.cleanTitle(this.title))
    val singer = Matching.normalize(Matching.primaryArtist(this.artist))
    if (song.isEmpty() || singer.isEmpty()) return null
    val same =
        timed.filter {
            Matching.normalize(Matching.cleanTitle(title(it).orEmpty())) == song && " $singer " in " ${Matching.normalize(artist(it).orEmpty())} "
        }
    return Matching.best(this, same, title, artist, durationSec)
}

/** Trial clips are served under the full song's id, so a file too small for its length and bitrate is one of those. */
internal fun isWholeSong(
    sizeBytes: Long,
    kbps: Int,
    seconds: Double?,
): Boolean = sizeBytes == 0L || seconds == null || sizeBytes >= seconds * kbps * 125 * 0.8

/** Titles of uploaded videos: "Artist - Song (Official Video)". Both names and the length have to agree. */
internal fun TrackQuery.isSameVideo(
    videoTitle: String,
    uploader: String,
    videoSeconds: Double?,
): Boolean {
    val wanted = durationSec?.takeIf { it > 0 } ?: return false
    val actual = videoSeconds?.takeIf { it > 0 } ?: return false
    if (kotlin.math.abs(actual - wanted) > 5) return false
    val found = " ${Matching.normalize(videoTitle)} "
    val song = Matching.normalize(Matching.cleanTitle(title))
    val singer = Matching.normalize(Matching.primaryArtist(artist))
    if (song.isEmpty() || singer.isEmpty()) return false
    if (" $song " !in found) return false
    if (" $singer " !in found && " $singer " !in " ${Matching.normalize(uploader)} ") return false
    val ours = " ${Matching.normalize(title)} "
    return OTHER_VERSIONS.none { " $it " in found && " $it " !in ours }
}

private val OTHER_VERSIONS =
    listOf(
        "cover", "live", "remix", "karaoke", "instrumental", "reaction", "acoustic", "slowed", "reverb", "sped up", "nightcore",
        "mashup", "piano", "guitar", "dance", "choreography", "tutorial", "parody", "teaser", "trailer", "8d",
    )
