package com.raza.melogist.android.playback

import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.playback.PlaybackErrorContext
import com.raza.melogist.shared.youtube.playback.PlaybackResource

internal object PlaybackErrorReporter {
    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource?,
    ) = Unit

    fun clearActivePlayback() = Unit

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) = Unit
}
