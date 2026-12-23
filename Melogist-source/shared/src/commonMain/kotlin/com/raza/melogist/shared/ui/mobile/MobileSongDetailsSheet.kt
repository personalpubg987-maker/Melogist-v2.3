package com.raza.melogist.shared.ui.mobile

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.ui.components.ModalBottomSheet
import com.raza.melogist.shared.ui.menu.SongDetailsContent
import com.raza.melogist.shared.ui.playback.PlaybackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileSongDetailsSheet(
    state: PlaybackUiState,
    database: MusicDatabase,
    onDismiss: () -> Unit,
    song: SongItem? = state.currentSong,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SongDetailsContent(
            song = song,
            database = database,
            playbackResource = state.currentPlaybackResource,
            durationMs = state.durationMs.takeIf { it > 0 && state.currentSong?.id == song?.id },
        )
    }
}
