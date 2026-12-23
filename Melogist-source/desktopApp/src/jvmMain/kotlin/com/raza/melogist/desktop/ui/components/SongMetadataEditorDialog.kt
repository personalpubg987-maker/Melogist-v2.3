package com.raza.melogist.desktop.ui.components

import androidx.compose.runtime.Composable
import com.raza.melogist.desktop.state.app.AppState
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.editSongMetadata
import com.raza.melogist.shared.model.resetSongMetadata
import com.raza.melogist.shared.state.SongMetadataState
import com.raza.melogist.shared.ui.menu.EditSongDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.koin.core.context.GlobalContext

@Composable
internal fun SongMetadataEditorDialog(
    song: SongItem,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val effectiveSong = SongMetadataState.displayed(song)
    EditSongDialog(
        title = effectiveSong.title,
        artist =
            effectiveSong.artists
                .firstOrNull()
                ?.name
                .orEmpty(),
        onSave = { title, artist ->
            AppState.scope
                .async(Dispatchers.IO) {
                    editSongMetadata(GlobalContext.get().get<MusicDatabase>(), song, title, artist)
                }.await()
        },
        onSaved = onSaved,
        onDismiss = onDismiss,
        onReset = {
            AppState.scope
                .async(Dispatchers.IO) {
                    resetSongMetadata(GlobalContext.get().get<MusicDatabase>(), song.id)
                }.await()
        },
    )
}
