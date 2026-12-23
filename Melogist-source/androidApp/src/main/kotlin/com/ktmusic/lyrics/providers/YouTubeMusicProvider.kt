package com.ktmusic.lyrics.providers

import com.ktmusic.lyrics.Lyrics
import com.ktmusic.lyrics.LyricsProvider
import com.ktmusic.lyrics.SyncType
import com.ktmusic.lyrics.TrackQuery
import com.ktmusic.lyrics.parse.LrcParser

/**
 * Plugs in the YouTube Music lyrics call your app already has (Metrolist-style apps use InnerTube).
 * Return plain text or LRC, or null.
 */
class YouTubeMusicProvider(private val lookup: suspend (videoId: String) -> String?) : LyricsProvider {
    override val id = "youtube"
    override val name = "YouTube Music"
    override val bestSync = SyncType.LINE

    override suspend fun fetch(query: TrackQuery): Lyrics? {
        val text = query.videoId?.let { lookup(it) }?.takeIf { it.isNotBlank() } ?: return null
        return Lyrics(LrcParser.parseAuto(text), name)
    }
}
