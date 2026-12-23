package com.ktmusic.lyrics

import com.ktmusic.lyrics.http.LyricsHttp
import com.ktmusic.lyrics.providers.BetterLyricsProvider
import com.ktmusic.lyrics.providers.BinilyricsProvider
import com.ktmusic.lyrics.providers.GeniusProvider
import com.ktmusic.lyrics.providers.KuGouProvider
import com.ktmusic.lyrics.providers.LrcRedProvider
import com.ktmusic.lyrics.providers.LrclibProvider
import com.ktmusic.lyrics.providers.LyricsPlusProvider
import com.ktmusic.lyrics.providers.NetEaseProvider
import com.ktmusic.lyrics.providers.PortatoProvider
import com.ktmusic.lyrics.providers.QqMusicProvider
import com.ktmusic.lyrics.providers.UnisonProvider
import com.ktmusic.lyrics.providers.YouTubeCaptionsProvider
import com.ktmusic.lyrics.providers.YouTubeMusicProvider
import io.ktor.client.HttpClient

object LyricsKit {
    /**
     * All sources in the default order — the order they are asked in, word-timed first:
     * lrc.red, BiniLyrics, BetterLyrics, Portato, LyricsPlus, Unison, YouTube captions,
     * YouTube Music, KuGou, LRCLIB, Genius, NetEase (with AMLL), QQ Music.
     *
     * @param userAgent identify your app: "MyApp/1.0 (https://github.com/you/myapp; you@email.com)".
     *   LRCLIB and lrc.red require it, and LRCLIB gives identified apps double the rate limit.
     * @param youTubeLyrics your app's existing YouTube Music lyrics call (videoId -> text), if it has one.
     * @param betterLyricsApiKey optional: frees BetterLyrics / Portato cache-miss 401s.
     * @param geniusToken optional free token from genius.com/developers (improves Genius search).
     * @param lrclibUrl point this at your own LRCLIB mirror if you self-host.
     */
    fun create(
        client: HttpClient,
        userAgent: String,
        youTubeLyrics: (suspend (videoId: String) -> String?)? = null,
        betterLyricsApiKey: String? = null,
        geniusToken: String? = null,
        preferWordSync: Boolean = true,
        lrclibUrl: String = "https://lrclib.net",
    ): LyricsEngine {
        val http = LyricsHttp(client, userAgent)
        return LyricsEngine(
            providers = listOfNotNull(
                // Batch 1: word-timed, fast, open
                LrcRedProvider(http),
                BinilyricsProvider(http),
                BetterLyricsProvider(http, betterLyricsApiKey),
                // Batch 2: word-timed
                PortatoProvider(http, betterLyricsApiKey),
                LyricsPlusProvider(http),
                UnisonProvider(http),
                // Batch 3: line-timed
                YouTubeCaptionsProvider(http),
                youTubeLyrics?.let { YouTubeMusicProvider(it) },
                KuGouProvider(http),
                // Batch 4: reliable fallbacks
                LrclibProvider(http, lrclibUrl),
                GeniusProvider(http, geniusToken),
                NetEaseProvider(http),
                // Batch 5
                QqMusicProvider(http),
            ),
            preferWordSync = preferWordSync,
        )
    }
}
