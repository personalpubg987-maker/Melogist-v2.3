package com.raza.melogist.android

import com.ktmusic.lyrics.LyricsKit
import com.ktmusic.lyrics.TrackQuery
import com.raza.melogist.android.playback.sources.MediaSource
import com.raza.melogist.android.playback.sources.SourceHttp
import com.raza.melogist.android.playback.sources.audioSources
import com.raza.melogist.android.playback.sources.videoSources
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Asks every real service once and writes what each answered to LIVE_REPORT. Services come and go, so it never fails. */
class LiveSourcesTest {
    private val songs =
        listOf(
            TrackQuery("Tum Hi Ho", "Arijit Singh", "Aashiqui 2", 262, "IJq0yyWug1k"),
            TrackQuery("Blinding Lights", "The Weeknd", "After Hours", 200, "4NRXx6U8ABQ"),
            TrackQuery("晴天", "周杰伦", "叶惠美", 269),
            TrackQuery("Pasoori", "Ali Sethi, Shae Gill", null, 224, "5Eqb_-j3FDA"),
            TrackQuery("Strobe", "deadmau5", null, 634),
            TrackQuery("Never Gonna Give You Up", "Rick Astley", null, 213, "dQw4w9WgXcQ"),
        )

    @Test
    fun report() {
        val file = System.getenv("LIVE_REPORT").orEmpty()
        assumeTrue(file.isNotEmpty())
        val client = HttpClient(OkHttp)
        val http = SourceHttp(client, OkHttpClient(), APP_USER_AGENT)
        val lines =
            runBlocking(Dispatchers.IO) {
                val audio = audioSources(http, BuildConfig.JAMENDO_CLIENT_ID).map { async { "audio " + tryMedia(it) } }
                val video = videoSources(http).map { async { "video " + tryMedia(it) } }
                val engine = LyricsKit.create(client, APP_USER_AGENT)
                val lyrics =
                    LYRICS_IDS.map { id ->
                        async {
                            val found =
                                songs.firstNotNullOfOrNull { song ->
                                    runCatching { withTimeoutOrNull(12_000) { engine.lyricsFor(song, listOf(id)) } }.getOrNull()?.let { song to it }
                                }
                            "lyrics $id: " + (found?.let { (song, it) -> "OK ${it.sync} ${it.lines.size} lines (${song.title})" } ?: "no result")
                        }
                    }
                (audio + video + lyrics).awaitAll()
            }
        File(file).writeText(lines.joinToString("\n"))
    }

    private suspend fun tryMedia(source: MediaSource): String {
        var problem = "no match"
        val found =
            songs.mapNotNull { song ->
                val started = System.nanoTime()
                try {
                    val handle = withTimeoutOrNull(15_000) { source.resolve(song) } ?: return@mapNotNull null
                    "${song.title} ${handle.qualityKbps ?: handle.height ?: ""} ${(System.nanoTime() - started) / 1_000_000} ms"
                } catch (error: Exception) {
                    problem = "${error::class.simpleName}: ${error.message?.take(120)}"
                    null
                }
            }
        return "${source.id}: " + if (found.isEmpty()) problem else "OK ${found.size}/${songs.size} (${found.joinToString()})"
    }

    private companion object {
        val LYRICS_IDS =
            listOf(
                "lrcred", "binilyrics", "betterlyrics", "portato", "lyricsplus", "unison", "ytcaptions", "kugou", "lrclib", "genius", "netease", "qq",
            )
    }
}
