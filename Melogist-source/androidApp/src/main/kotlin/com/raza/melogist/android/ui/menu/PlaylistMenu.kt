package com.raza.melogist.android.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.raza.melogist.android.playback.SongDownloadManager
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.stop_downloading
import com.raza.melogist.shared.model.PlaylistItem
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.ui.components.PlayerMenuAction
import com.raza.melogist.shared.ui.components.localizedBuiltinPlaylist
import com.raza.melogist.shared.ui.icons.MelogistIcons
import com.raza.melogist.shared.ui.menu.MediaDownloadState
import com.raza.melogist.shared.ui.menu.MediaMenuSheetContent
import com.raza.melogist.shared.ui.menu.loadMediaItemSongs
import com.raza.melogist.shared.ui.menu.playlistMediaMenuModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun PlaylistMenu(
    playlist: PlaylistItem,
    onDismiss: () -> Unit,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
    onDelete: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    fallbackIcon: ImageVector? = null,
    loadSongs: suspend () -> List<SongItem> = { loadMediaItemSongs(playlist) },
    showSpeedDialAction: Boolean = true,
    hideFromLibraryLabel: String? = null,
) {
    val playlist = localizedBuiltinPlaylist(playlist)
    val download = rememberMediaDownloadAction(playlist, onDismiss, onDownload, loadSongs)
    val downloadManager: SongDownloadManager = koinInject()
    val stopDownload =
        if (!download.isDownloaded && downloadManager.isTrackingPlaylist(playlist.id)) {
            PlayerMenuAction(MelogistIcons.Default.Close, stringResource(Res.string.stop_downloading)) {
                downloadManager.stopTrackingPlaylist(playlist.id)
                onDismiss()
            }
        } else {
            null
        }
    val pin = rememberSpeedDialToggle(playlist)
    val model =
        playlistMediaMenuModel(
            playlist = playlist,
            isFavorite = isFavorite,
            onFavorite = onFavorite,
            onDismiss = { if (!download.isConfirming()) onDismiss() },
            fallbackIcon = fallbackIcon,
            isPinned = pin.isPinned,
            showPinAction = showSpeedDialAction,
            downloadState = if (download.isDownloaded) MediaDownloadState.DOWNLOADED else MediaDownloadState.NOT_DOWNLOADED,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onShare = onShare.takeUnless { playlist.isLocal || playlist.id.startsWith("auto:") },
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onTogglePin = pin.toggle,
            pinMoves = pin.moves,
            onDownload = download.invoke,
            onHideFromLibrary = onHideFromLibrary,
            hideFromLibraryLabel = hideFromLibraryLabel,
            onExport = onExport,
            onRename = onRename,
            additionalActions = listOfNotNull(stopDownload) + additionalActions,
            onDelete = onDelete,
        )
    MediaMenuBottomSheet(model = model, onDismissRequest = onDismiss, canDismiss = { !download.isConfirming() }) {
        MediaMenuSheetContent(model)
    }
    download.confirmationDialog(onDismiss)
}
