/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.shared.api.lyrics

import com.raza.melogist.shared.model.LyricsProvider
import com.raza.melogist.shared.model.LyricsWithProvider
import com.raza.melogist.shared.network.QuietHttpFailures
import io.ktor.client.HttpClient
import kotlinx.coroutines.withContext

interface LyricsFetcher {
    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
        provider: LyricsProvider,
        isVideoContext: Boolean = false,
        singleAttempt: Boolean = false,
    ): LyricsWithProvider?

    suspend fun getLyricsResults(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
        provider: LyricsProvider,
        isVideoContext: Boolean = false,
    ): List<LyricsWithProvider> = listOfNotNull(getLyrics(title, artist, duration, album, videoId, provider, isVideoContext))
}

class LyricsClient(
    httpClient: HttpClient,
    youtubeLyricsApi: YouTubeLyricsApi,
    private val lyprioLyricsProvider: LyprioLyricsProvider?,
) : LyricsFetcher {
    // Only add other adapters to this deployment allowlist after confirming access and retention terms.
    private val authorized = emptySet<LyricsProvider>()
    internal fun enabled(provider:LyricsProvider) = provider==LyricsProvider.AUTO || provider==LyricsProvider.USER ||
        provider==LyricsProvider.LRCLIB || provider in authorized
    private val betterLyricsProvider = BetterLyricsProvider(httpClient)
    private val unisonLyricsProvider = UnisonProvider(httpClient)
    private val limusicLyricsProvider = LimusicLyricsProvider(httpClient)
    private val lrcLibProvider = LrcLibLyricsProvider(httpClient)
    private val lrcredLyricsProvider = LrcredLyricsProvider(httpClient)
    private val simpMusicProvider = SimpMusicLyricsProvider(httpClient)
    private val kuGouLyricsProvider = KuGouLyricsProvider(httpClient)
    private val paxsenixLyricsProvider = PaxsenixLyricsProvider(httpClient)
    private val youtubeLyricsProvider = YouTubeLyricsProvider(youtubeLyricsApi)
    private val youtubeSubtitleLyricsProvider = YouTubeSubtitleLyricsProvider(youtubeLyricsApi)
    private val netEaseLyricsProvider = NetEaseLyricsProvider(httpClient)
    private val qqMusicLyricsProvider = QqMusicLyricsProvider(httpClient)
    private val lyricsPlusLyricsProvider = LyricsPlusLyricsProvider(httpClient)

    // 429 Retry-After and repeated failures take a dead source out of the rotation for a while.
    private val cooldown = LyricsProviderCooldown()

    // Lyrics sources fail for many outside reasons; their errors and timeouts are not worth logging.
    override suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
        isVideoContext: Boolean,
        singleAttempt: Boolean,
    ): LyricsWithProvider? =
        withContext(QuietHttpFailures) { fetchLyrics(title, artist, duration, album, videoId, provider, isVideoContext, singleAttempt) }

    private suspend fun fetchLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
        isVideoContext: Boolean,
        singleAttempt: Boolean = false,
    ): LyricsWithProvider? {
        if (!enabled(provider)) return null
        if (cooldown.isCoolingDown(provider)) return null
        val durationSec = (duration ?: 0L) / 1000
        val lyrics =
            try {
                fetchFromProvider(provider, title, artist, duration, album, videoId, isVideoContext, singleAttempt, durationSec)
            } catch (e: LyricsHttpStatusException) {
                if (e.statusCode == 429) cooldown.recordRateLimited(provider) else cooldown.recordFailure(provider)
                throw e
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Never change what callers see: only remember that this source failed.
                cooldown.recordFailure(provider)
                throw e
            }
        if (lyrics != null) cooldown.recordSuccess(provider)
        return lyrics
    }

    // Every lyrics source, in one place; the cooldown wrapper above only decides whether to ask.
    private suspend fun fetchFromProvider(
        provider: LyricsProvider,
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        isVideoContext: Boolean,
        singleAttempt: Boolean,
        durationSec: Long,
    ): LyricsWithProvider? {
        return when (provider) {
            LyricsProvider.AUTO, LyricsProvider.USER -> {
                null
            }

            // Only the engine speaks to these.
            LyricsProvider.BINILYRICS, LyricsProvider.PORTATO, LyricsProvider.GENIUS -> {
                null
            }

            LyricsProvider.LYPRIO -> {
                val lyprio = checkNotNull(lyprioLyricsProvider) { "Lyprio is not configured" }
                lyprio.getLyrics(title, artist, duration, album, videoId)
            }

            LyricsProvider.BETTERLYRICS -> {
                result("BetterLyrics") { betterLyricsProvider.getLyrics(title, artist, duration, album) }
            }

            LyricsProvider.LRCRED -> {
                result("lrc.red") { lrcredLyricsProvider.getLyrics(title, artist, duration, album, videoId, singleAttempt = singleAttempt) }
            }

            LyricsProvider.UNISON -> {
                result("Unison") { unisonLyricsProvider.getLyrics(title, artist, duration, album, videoId, isVideoContext) }
            }

            LyricsProvider.LIMUSIC -> {
                result("Limusic") { videoId?.let { limusicLyricsProvider.getLyrics(it, title, artist, isVideoContext) } }
            }

            LyricsProvider.SIMPMUSIC -> {
                result("SimpMusic") { videoId?.let { simpMusicProvider.getLyrics(it, duration) } }
            }

            LyricsProvider.LRCLIB -> {
                withContext(kotlinx.coroutines.Dispatchers.Default) { lrcLibProvider.resolve(title, artist, duration, album, singleAttempt) }
            }

            LyricsProvider.KUGOU -> {
                result("KuGou") { kuGouLyricsProvider.getLyrics(title, artist, durationSec.toInt(), album) }
            }

            LyricsProvider.PAXSENIX -> {
                result("Paxsenix") { paxsenixLyricsProvider.getLyrics(title, artist, duration, album) }
            }

            LyricsProvider.YOUTUBESUBTITLE -> {
                result("YouTube Subtitle") { videoId?.let { youtubeSubtitleLyricsProvider.getLyricsOrNull(it) } }
            }

            LyricsProvider.YOUTUBE -> {
                result("YouTube Music") { videoId?.let { youtubeLyricsProvider.getLyrics(it) } }
            }

            LyricsProvider.NETEASE -> {
                result("NetEase") { netEaseLyricsProvider.getLyrics(title, artist, duration, album) }
            }

            LyricsProvider.QQ -> {
                result("QQ Music") { qqMusicLyricsProvider.getLyrics(title, artist, duration, album) }
            }

            LyricsProvider.LYRICSPLUS -> {
                result("LyricsPlus") { lyricsPlusLyricsProvider.getLyrics(title, artist, duration, album) }
            }
        }
    }

    override suspend fun getLyricsResults(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
        isVideoContext: Boolean,
    ): List<LyricsWithProvider> =
        withContext(QuietHttpFailures) {
            if (enabled(provider) && provider==LyricsProvider.LYPRIO && lyprioLyricsProvider!=null) {
                lyprioLyricsProvider.getLyricsResults(title,artist,duration,album,videoId).map { LyricsWithProvider(it,"Lyprio") }
            } else listOfNotNull(fetchLyrics(title, artist, duration, album, videoId, provider, isVideoContext))
        }

    /** Call when connectivity comes back so sources that failed while offline are asked again. */
    suspend fun resetProviderCooldowns() = cooldown.reset()

    private suspend fun result(
        provider: String,
        fetch: suspend () -> String?,
    ): LyricsWithProvider? = fetch()?.let { LyricsWithProvider(it, provider) }
}
