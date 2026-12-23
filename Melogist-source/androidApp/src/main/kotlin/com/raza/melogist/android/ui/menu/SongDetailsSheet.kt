/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.android.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.raza.melogist.android.playback.PlayerConnection
import com.raza.melogist.android.ui.component.AdaptiveModalBottomSheet
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.ui.menu.SongDetailsContent
import com.raza.melogist.shared.youtube.playback.PlaybackResource
import org.koin.compose.koinInject

@Composable
fun SongDetailsSheet(
    song: SongItem?,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    onDismiss: () -> Unit,
) {
    val database: MusicDatabase = koinInject()
    val playerConnection: PlayerConnection = koinInject()
    val currentResource by playerConnection.currentPlaybackResource.collectAsState()
    val currentVolume by playerConnection.volume.collectAsState()
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        SongDetailsContent(song, database, playbackResource ?: currentResource, volume ?: currentVolume)
    }
}
