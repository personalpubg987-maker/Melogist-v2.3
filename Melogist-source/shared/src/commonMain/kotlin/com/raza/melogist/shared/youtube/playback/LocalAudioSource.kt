package com.raza.melogist.shared.youtube.playback

import com.raza.melogist.shared.model.SongItem

fun interface LocalAudioSource {
    suspend fun resolve(
        videoId: String,
        song: SongItem?,
    ): PlaybackResource?
}
