package com.raza.melogist.android.listentogether

import com.raza.melogist.shared.listentogether.ListenTogetherTrackResolver
import com.raza.melogist.shared.listentogether.toSongItem
import com.raza.melogist.shared.model.SongItem

internal fun androidListenTogetherTrackResolver(
    metadata: suspend (String) -> SongItem?,
    fallbackArtist: suspend () -> String,
): ListenTogetherTrackResolver =
    ListenTogetherTrackResolver { track ->
        metadata(track.id) ?: track.toSongItem(
            fallbackArtist = fallbackArtist(),
            omitNonPositiveDuration = true,
        )
    }
