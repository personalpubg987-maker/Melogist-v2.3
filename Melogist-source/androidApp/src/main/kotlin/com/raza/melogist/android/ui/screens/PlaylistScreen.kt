@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.raza.melogist.android.ui.screens

import com.raza.melogist.shared.settings.Extra
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.raza.melogist.android.LocalMiniPlayerBottomInset
import com.raza.melogist.android.LocalPlaylistAdder
import com.raza.melogist.android.playback.LocalPlayerConnection
import com.raza.melogist.android.playback.SongDownloadManager
import com.raza.melogist.android.ui.component.AdaptiveModalBottomSheet
import com.raza.melogist.android.ui.component.SwipeGestureHandler
import com.raza.melogist.android.ui.download.rememberDownloadPermissionGate
import com.raza.melogist.android.ui.menu.CollectionExportDialog
import com.raza.melogist.android.ui.menu.PlaylistMenu
import com.raza.melogist.android.ui.menu.SongMenu
import com.raza.melogist.android.utils.launchSafely
import com.raza.melogist.android.utils.readPlaylistCover
import com.raza.melogist.android.viewmodels.PlaylistViewModel
import com.raza.melogist.shared.api.PlaylistRemovalFailedException
import com.raza.melogist.shared.api.YouTubeRepository
import com.raza.melogist.shared.api.playlistRecommendationBatch
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.db.isHistoryPlaylistId
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.action_cannot_be_undone
import com.raza.melogist.shared.generated.resources.back
import com.raza.melogist.shared.generated.resources.cancel
import com.raza.melogist.shared.generated.resources.choose_from_library
import com.raza.melogist.shared.generated.resources.delete
import com.raza.melogist.shared.generated.resources.delete_failed
import com.raza.melogist.shared.generated.resources.delete_playlist_question
import com.raza.melogist.shared.generated.resources.description
import com.raza.melogist.shared.generated.resources.done
import com.raza.melogist.shared.generated.resources.edit_playlist
import com.raza.melogist.shared.generated.resources.edit_playlist_cover
import com.raza.melogist.shared.generated.resources.error_occurred
import com.raza.melogist.shared.generated.resources.error_unknown
import com.raza.melogist.shared.generated.resources.logo
import com.raza.melogist.shared.generated.resources.more
import com.raza.melogist.shared.generated.resources.no_new_playlist_suggestions
import com.raza.melogist.shared.generated.resources.playlist_cover_update_failed
import com.raza.melogist.shared.generated.resources.playlist_cover_updated
import com.raza.melogist.shared.generated.resources.playlist_name
import com.raza.melogist.shared.generated.resources.playlist_update_failed
import com.raza.melogist.shared.generated.resources.playlist_update_partially_failed
import com.raza.melogist.shared.generated.resources.queued_songs
import com.raza.melogist.shared.generated.resources.refresh
import com.raza.melogist.shared.generated.resources.remove_custom_image
import com.raza.melogist.shared.generated.resources.remove_from_library
import com.raza.melogist.shared.generated.resources.remove_from_playlist
import com.raza.melogist.shared.generated.resources.retry
import com.raza.melogist.shared.generated.resources.save
import com.raza.melogist.shared.generated.resources.share_playlist
import com.raza.melogist.shared.generated.resources.suggestions
import com.raza.melogist.shared.model.PlaylistPresentationOptions
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.canEdit
import com.raza.melogist.shared.model.filterForPlaylistSearch
import com.raza.melogist.shared.model.indexOfPlaylistOccurrence
import com.raza.melogist.shared.model.isReordering
import com.raza.melogist.shared.model.playlistOccurrenceIdentity
import com.raza.melogist.shared.model.playlistOccurrenceKey
import com.raza.melogist.shared.model.preparePlaylistPresentation
import com.raza.melogist.shared.model.previewThumbnailUrl
import com.raza.melogist.shared.model.sortedForPlaylist
import com.raza.melogist.shared.playback.fromPlaylist
import com.raza.melogist.shared.playlist.PlaylistPartiallyUpdatedException
import com.raza.melogist.shared.settings.HiddenLibraryItems
import com.raza.melogist.shared.settings.SavedPlaylistSongSorting
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.settings.PerformancePolicy as Perf
import com.raza.melogist.shared.state.GlobalYouTubeRepository
import com.raza.melogist.shared.state.SongLikeState
import com.raza.melogist.shared.state.SongMetadataState
import com.raza.melogist.shared.ui.components.AddSongSheetContent
import com.raza.melogist.shared.ui.components.AlertDialog
import com.raza.melogist.shared.ui.components.CollectionLoadingPlaceholder
import com.raza.melogist.shared.ui.components.CollectionPreviews
import com.raza.melogist.shared.ui.components.CollectionSongsLoadingPlaceholder
import com.raza.melogist.shared.ui.components.ContainedLoadingIndicator
import com.raza.melogist.shared.ui.components.PlayerMenuAction
import com.raza.melogist.shared.ui.components.PlaylistCoverImage
import com.raza.melogist.shared.ui.components.PlaylistCoverMethodDialog
import com.raza.melogist.shared.ui.components.PlaylistOrderControls
import com.raza.melogist.shared.ui.components.PopupContent
import com.raza.melogist.shared.ui.components.PopupVisibility
import com.raza.melogist.shared.ui.components.SongSelectionControls
import com.raza.melogist.shared.ui.components.isLikedAsState
import com.raza.melogist.shared.ui.components.withoutAiLabeled
import com.raza.melogist.shared.ui.icons.MelogistIcons
import com.raza.melogist.shared.ui.navigation.navigationPopupSource
import com.raza.melogist.shared.ui.screens.PlaylistContent
import com.raza.melogist.shared.ui.screens.playlistContentText
import com.raza.melogist.shared.ui.screens.playlistOrderControlsText
import com.raza.melogist.shared.ui.selection.rememberSelectionState
import com.raza.melogist.shared.ui.tv.tvFocusHighlight
import com.raza.melogist.shared.utils.ArtworkPrefetchWindow
import com.raza.melogist.shared.utils.ShareUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun PlaylistScreen(
    playlistId: String,
    thumbnailHint: String? = null,
    viewModel: PlaylistViewModel =
        koinViewModel(
            key = playlistId,
            parameters = { parametersOf(playlistId, thumbnailHint ?: CollectionPreviews.playlist(playlistId)?.thumbnail) },
        ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
) {
    val sharePlaylistText = stringResource(Res.string.share_playlist)

    val playlistInfo by viewModel.playlistInfo
    val preview = remember(playlistId) { CollectionPreviews.playlist(playlistId) }
    val songs by viewModel.songs
    val durationSongs by viewModel.durationSongs
    val hasCompleteStoredSnapshot by viewModel.hasCompleteStoredSnapshot
    val playlistTrackCount by viewModel.playlistTrackCount
    val suggestions by viewModel.suggestions
    val downloadedSongIds by viewModel.downloadedSongIds
    val isFavorite by viewModel.isFavorite
    val isLoading by viewModel.isLoading
    val page by viewModel.page
    val isLoadingMore by viewModel.isLoadingMore
    val errorMessage by viewModel.errorMessage
    val operationState by viewModel.operationState
    val playerConnection = LocalPlayerConnection.current
    val coverUpdateFailedText = stringResource(Res.string.playlist_cover_update_failed)
    val coverUpdatedText = stringResource(Res.string.playlist_cover_updated)
    val partialUpdateText = stringResource(Res.string.playlist_update_partially_failed)
    val updateFailedText = stringResource(Res.string.playlist_update_failed)
    val deleteFailedText = stringResource(Res.string.delete_failed)
    val errorOccurredText = stringResource(Res.string.error_occurred)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val downloadManager: SongDownloadManager = koinInject()
    val imageLoader: ImageLoader = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    var showMenu by remember { mutableStateOf(false) }
    val addToPlaylist = LocalPlaylistAdder.current
    var exportSongs by remember { mutableStateOf<List<SongItem>?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Pair<SongItem, String?>?>(null) }
    var showAddSongSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val draftName = remember(playlistId) { TextFieldState() }
    val draftDescription = remember(playlistId) { TextFieldState() }
    var defaultName by remember(playlistId) { mutableStateOf("") }
    var defaultDescription by remember(playlistId) { mutableStateOf("") }
    var nameEdited by remember(playlistId) { mutableStateOf(false) }
    var descriptionEdited by remember(playlistId) { mutableStateOf(false) }
    LaunchedEffect(playlistId, showRenameDialog) {
        if (!showRenameDialog) return@LaunchedEffect
        // Follow playlist updates until the user edits each field.
        snapshotFlow { Triple(playlistInfo, draftName.text.toString(), draftDescription.text.toString()) }
            .collect { (info, name, description) ->
                nameEdited = nameEdited || name != defaultName
                descriptionEdited = descriptionEdited || description != defaultDescription
                val nextName = info?.title.orEmpty()
                val nextDescription = info?.description.orEmpty()
                if (!nameEdited && name != nextName) draftName.setTextAndPlaceCursorAtEnd(nextName)
                if (!descriptionEdited && description != nextDescription) draftDescription.setTextAndPlaceCursorAtEnd(nextDescription)
                defaultName = nextName
                defaultDescription = nextDescription
            }
    }
    var searchQuery by remember(playlistInfo?.id) { mutableStateOf("") }
    val sorting =
        Settings.shared.playlistSongSorting(
            "playlist:$playlistId",
            Settings.shared.playlistSongSort,
            Settings.shared.playlistSongSortDirection,
        )
    val sortType = sorting.sort
    val sortDirection = sorting.direction
    val listState = rememberLazyListState()
    val selection = rememberSelectionState(playlistInfo?.id)
    val isEditablePlaylist =
        playlistInfo?.canEdit == true &&
            playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
    val hideRecommendations = Settings.shared.hidePlaylistRecommendations
    val showRecommendations =
        !hideRecommendations && isEditablePlaylist && !isLoading && page?.hasMore != true && page?.isOffline != true
    var remoteSuggestions by remember(playlistId) { mutableStateOf<YouTubeRepository.PlaylistSuggestions?>(null) }
    var refreshedSuggestions by remember(playlistId) { mutableStateOf<List<SongItem>?>(null) }
    var shownSuggestionIds by remember(playlistId) { mutableStateOf(emptySet<String>()) }
    var refreshingSuggestions by remember(playlistId) { mutableStateOf(false) }
    var suggestionsLoadFailed by remember(playlistId) { mutableStateOf(false) }
    var suggestionsRetry by remember(playlistId) { mutableIntStateOf(0) }
    val noNewSuggestions = stringResource(Res.string.no_new_playlist_suggestions)
    val suggestionCandidates = (remoteSuggestions?.songs.orEmpty() + suggestions).withoutAiLabeled()
    val displayedSuggestions =
        when {
            hideRecommendations -> emptyList()
            showRecommendations -> playlistRecommendationBatch(refreshedSuggestions ?: suggestionCandidates, durationSongs)
            !isEditablePlaylist -> suggestions
            else -> emptyList()
        }.withoutAiLabeled()
    val currentDisplayedSuggestions by rememberUpdatedState(displayedSuggestions)
    LaunchedEffect(playlistId, showRecommendations, suggestionsRetry) {
        if (showRecommendations && remoteSuggestions == null) {
            suggestionsLoadFailed = false
            try {
                val result = viewModel.getPlaylistSuggestions()
                shownSuggestionIds = shownSuggestionIds + currentDisplayedSuggestions.map { it.id }
                remoteSuggestions = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                suggestionsLoadFailed = true
            } finally {
                refreshingSuggestions = false
            }
        }
    }
    val seenSuggestionIds = shownSuggestionIds + displayedSuggestions.map { it.id }
    val nextSuggestions = playlistRecommendationBatch(suggestionCandidates, durationSongs, seenSuggestionIds)
    val reorderMode = sortType.isReordering(Settings.shared.playlistEditLock, isEditablePlaylist, page?.hasMore == true)
    LaunchedEffect(playlistId, isEditablePlaylist, Settings.shared.playlistEditLock, sortType, page?.hasMore) {
        if (sortType.isReordering(Settings.shared.playlistEditLock, isEditablePlaylist) && page?.hasMore == true) {
            viewModel.withAllSongs { }
        }
    }
    val isLocalPlaylist = playlistInfo?.isLocal == true || playlistId.startsWith("LP")
    val canRemoveFromLibrary = !isLocalPlaylist && (isFavorite || isEditablePlaylist)
    val canEditSingle = playlistInfo?.canEdit == true && (isLocalPlaylist || GlobalYouTubeRepository.instance.canManagePlaylists())
    var showCoverMethodDialog by remember { mutableStateOf(false) }
    var isCoverUploading by remember { mutableStateOf(false) }

    fun coverFiles(id: String): List<File> {
        val dir = File(context.filesDir, "playlist_covers")
        return dir
            .listFiles { _, name ->
                name == "$id.jpg" || (name.startsWith("${id}_") && name.endsWith(".jpg"))
            }?.toList()
            .orEmpty()
    }

    fun persistLocalCoverBytes(
        bytes: ByteArray,
        id: String,
    ): String? =
        runCatching {
            val coversDir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
            val dest = File(coversDir, "${id}_${System.currentTimeMillis()}.jpg")
            dest.outputStream().use { output -> output.write(bytes) }
            dest.absolutePath
        }.getOrNull()

    var stagedCoverUri by remember { mutableStateOf<Uri?>(null) }
    var stagedCoverBytes by remember { mutableStateOf<ByteArray?>(null) }
    var stagedCoverRemove by remember { mutableStateOf(false) }
    var coverReadJob by remember { mutableStateOf<Job?>(null) }

    fun handleRemoveCover(uploadToYouTube: Boolean) {
        val info = playlistInfo ?: return
        val previousCovers = coverFiles(info.id)
        viewModel.removePlaylistCover(uploadToYouTube) { result ->
            result.onSuccess {
                Toast.makeText(context, coverUpdatedText, Toast.LENGTH_SHORT).show()
                coroutineScope.launch(Dispatchers.IO) { previousCovers.forEach { val _ = runCatching { it.delete() } } }
            }
            result.onFailure {
                Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun clearStagedCover() {
        coverReadJob?.cancel()
        coverReadJob = null
        stagedCoverUri = null
        stagedCoverBytes = null
        stagedCoverRemove = false
    }

    fun stageCoverRemoval() {
        clearStagedCover()
        stagedCoverRemove = true
    }

    fun applyStagedCover(uploadToYouTube: Boolean) {
        val info = playlistInfo ?: return
        if (stagedCoverRemove) {
            handleRemoveCover(uploadToYouTube)
            return
        }
        val bytes = stagedCoverBytes ?: return
        if (isCoverUploading) return
        val previousCovers = coverFiles(info.id)
        isCoverUploading = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                if (!uploadToYouTube) {
                    val path = persistLocalCoverBytes(bytes, info.id)
                    if (path != null) {
                        withContext(Dispatchers.Main) {
                            viewModel.setPlaylistCover(path) { result ->
                                result.onSuccess {
                                    Toast.makeText(context, coverUpdatedText, Toast.LENGTH_SHORT).show()
                                    coroutineScope.launch(Dispatchers.IO) {
                                        previousCovers.forEach { it.delete() }
                                    }
                                }
                                result.onFailure {
                                    Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                                    coroutineScope.launch(Dispatchers.IO) { File(path).delete() }
                                }
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        viewModel.uploadPlaylistCover(bytes) { result ->
                            result.onSuccess {
                                Toast.makeText(context, coverUpdatedText, Toast.LENGTH_SHORT).show()
                                coroutineScope.launch(Dispatchers.IO) { previousCovers.forEach { val _ = runCatching { it.delete() } } }
                            }
                            result.onFailure {
                                Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } finally {
                isCoverUploading = false
            }
        }
    }

    fun handlePickedCover(uri: Uri) {
        if (isCoverUploading || coverReadJob != null || !showRenameDialog) return
        val job =
            coroutineScope.launch(start = CoroutineStart.LAZY) {
                try {
                    val bytes =
                        withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.openInputStream(uri)?.use(::readPlaylistCover) }.getOrNull()
                        }
                    if (coverReadJob !== coroutineContext[Job]) return@launch
                    if (bytes == null) {
                        Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                    } else {
                        stagedCoverUri = uri
                        stagedCoverBytes = bytes
                        stagedCoverRemove = false
                    }
                } finally {
                    if (coverReadJob === coroutineContext[Job]) coverReadJob = null
                }
            }
        coverReadJob = job
        job.start()
    }
    val coverPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) handlePickedCover(uri)
        }

    fun launchCoverPicker() {
        coverPicker.launchSafely(context, arrayOf("image/*"))
    }

    fun openFullEdit() {
        defaultName = playlistInfo?.title.orEmpty()
        defaultDescription = playlistInfo?.description.orEmpty()
        nameEdited = false
        descriptionEdited = false
        draftName.setTextAndPlaceCursorAtEnd(defaultName)
        draftDescription.setTextAndPlaceCursorAtEnd(defaultDescription)
        clearStagedCover()
        showRenameDialog = true
    }

    fun saveFullEdit(uploadToYouTube: Boolean? = null) {
        if (coverReadJob != null) return
        val info = playlistInfo ?: return
        if (uploadToYouTube == null && (stagedCoverBytes != null || stagedCoverRemove) &&
            !info.isLocal && info.canEdit && GlobalYouTubeRepository.instance.canManagePlaylists()
        ) {
            showCoverMethodDialog = true
            return
        }
        applyStagedCover(uploadToYouTube == true)
        val nameText = draftName.text.toString()
        val descriptionText = draftDescription.text.toString()
        nameEdited = nameEdited || nameText != defaultName
        descriptionEdited = descriptionEdited || descriptionText != defaultDescription
        val name = if (nameEdited) nameText else playlistInfo?.title.orEmpty()
        val description = if (descriptionEdited) descriptionText else playlistInfo?.description.orEmpty()
        if (canEditSingle && name.isNotBlank() && (name != info.title || description != info.description.orEmpty())) {
            viewModel.updatePlaylist(name, description) { result ->
                result.onFailure {
                    Toast
                        .makeText(
                            context,
                            when (it) {
                                is PlaylistPartiallyUpdatedException -> partialUpdateText
                                is PlaylistRemovalFailedException -> errorOccurredText
                                else -> updateFailedText
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        }
        clearStagedCover()
        showRenameDialog = false
    }

    fun cancelFullEdit() {
        showCoverMethodDialog = false
        clearStagedCover()
        showRenameDialog = false
    }
    // Observe options during composition so control changes also schedule this effect.
    val playbackValues = SongMetadataState.playbackValues(sortType.takeUnless { page?.hasMore == true })
    val presentationOptions = PlaylistPresentationOptions(sortType, sortDirection, reorderMode, searchQuery, playbackValues.orEmpty())
    SideEffect {
        viewModel.presentationOptions.value = presentationOptions
    }
    // Scaffold subcomposition must use songs and keys from the same presentation.
    val presentation = viewModel.presentation.value
    val displayedSongs = presentation.songs
    val displayedIndexByKey = presentation.indexByKey

    fun occurrenceKey(song: SongItem): String = song.playlistOccurrenceKey(viewModel.sourceIndices[song] ?: 0)

    fun playPlaylist(index: Int? = null) {
        val title = playlistInfo?.title
        if (playbackValues != null && viewModel.isPresentationReady(presentation, presentationOptions) &&
            (index == null || searchQuery.isBlank())
        ) {
            if (displayedSongs.isNotEmpty()) {
                playerConnection
                    ?.playQueue(
                        displayedSongs.fromPlaylist(playlistId),
                        index ?: 0,
                        title,
                        finite = true,
                        playlistPage = page.takeIf { searchQuery.isBlank() },
                    )
            }
            return
        }
        val generation = playerConnection?.reserveExplicitPlaybackGeneration() ?: return
        val song = index?.let { displayedSongs[it] }
        val options = if (song == null) presentationOptions else presentationOptions.copy(query = "")
        viewModel.withPlaybackSongs(options) { all, playbackPage ->
            val queue =
                withContext(Dispatchers.Default) {
                    preparePlaylistPresentation(
                        all,
                        options.copy(playbackValues = SongMetadataState.playbackValuesSnapshot(options.sort)),
                    ).songs
                }
            val startIndex = song?.let { queue.indexOfPlaylistOccurrence(it) } ?: 0
            if (startIndex in queue.indices && generation == playerConnection.explicitPlaybackGeneration) {
                playerConnection
                    .playQueue(
                        queue.fromPlaylist(playlistId),
                        startIndex,
                        title,
                        finite = true,
                        playlistPage = playbackPage.takeIf { options.query.isBlank() },
                    )
            }
        }
    }

    fun shuffleAll() {
        val generation = playerConnection?.reserveExplicitPlaybackGeneration() ?: return
        val options = presentationOptions
        val title = playlistInfo?.title
        viewModel.withAllSongs { all ->
            val queue =
                withContext(
                    Dispatchers.Default,
                ) {
                    preparePlaylistPresentation(
                        all,
                        options.copy(
                            playbackValues = SongMetadataState.playbackValuesSnapshot(options.sort),
                        ),
                    ).songs
                }
            if (queue.isNotEmpty() && generation == playerConnection.explicitPlaybackGeneration) {
                playerConnection.shuffleQueue(queue.fromPlaylist(playlistId), title, finite = true)
            }
        }
    }

    LaunchedEffect(playlistId, searchQuery) {
        viewModel.cancelSearchLoad()
        if (searchQuery.isNotBlank()) {
            try {
                viewModel.loadForSearch()
                awaitCancellation()
            } finally {
                viewModel.cancelSearchLoad()
            }
        }
    }
    LaunchedEffect(playlistId, searchQuery, page, isLoadingMore, errorMessage) {
        if (searchQuery.isNotBlank() && page?.hasMore == true && !isLoadingMore && errorMessage == null) {
            viewModel.loadForSearch()
        }
    }
    LaunchedEffect(page, displayedIndexByKey, isLoading, searchQuery) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val isPaginationVisible = visible.any { it.key == "pagination" }
            val lastVisibleSong = visible.mapNotNull { displayedIndexByKey[it.key] }.maxOrNull() ?: -1
            if (isPaginationVisible) Int.MAX_VALUE else lastVisibleSong
        }.distinctUntilChanged().collect { lastVisible ->
            if (errorMessage == null) viewModel.loadMore(lastVisible)
        }
    }
    val selectedSongs =
        remember(displayedSongs, selection.selectedIds) {
            if (selection.selectedIds.isEmpty()) emptyList() else displayedSongs.filter { selection.isSelected(occurrenceKey(it)) }
        }
    val suggestionsTitle = stringResource(Res.string.suggestions)

    LaunchedEffect(playlistId, songs) {
        downloadManager.downloadMissing(songs, playlistId)
    }

    val perfMask = Settings.shared.performanceFlagsV1 and (Perf.scroll or Perf.lists or Perf.battery or Perf.ram or Perf.preload or Perf.metered or Perf.thermal or Perf.screen or Perf.space)
    val flexibleDecode = Extra.on(Extra.decode)
    val prefetchOptions = Settings.shared.performanceProfile and (Perf.settle or Perf.hz or Perf.batteryLow or Perf.mem or Perf.disk)
    val playlistView = androidx.compose.ui.platform.LocalView.current
    val currentPresentation by rememberUpdatedState(presentation)
    LaunchedEffect(playlistId, imageLoader, context, perfMask, prefetchOptions, playlistView, flexibleDecode) {
        if (perfMask and Perf.preload == 0) return@LaunchedEffect
        val power = context.getSystemService(android.os.PowerManager::class.java)
        val network = context.getSystemService(android.net.ConnectivityManager::class.java)
        val low = context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
        val requests =
            ArtworkPrefetchWindow(
                enqueue = { url: String ->
                    imageLoader.enqueue(
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .size(128, 128)
                            .apply {
                                if (flexibleDecode) precision(coil3.size.Precision.INEXACT)
                                if (prefetchOptions and Perf.mem == 0L) memoryCachePolicy(coil3.request.CachePolicy.READ_ONLY)
                                if (prefetchOptions and Perf.disk == 0L) diskCachePolicy(coil3.request.CachePolicy.READ_ONLY)
                            }
                            .build(),
                    )
                },
                dispose = { it.dispose() },
            )
        try {
            snapshotFlow {
                val page = currentPresentation
                val last = listState.layoutInfo.visibleItemsInfo.maxOfOrNull { page.indexByKey[it.key] ?: -1 } ?: -1
                Triple(page, last, listState.isScrollInProgress)
            }.collectLatest { (page, last, moving) ->
                if (moving && prefetchOptions and Perf.settle != 0L) kotlinx.coroutines.delay(65L)
                val rate = playlistView.display?.refreshRate ?: 60f
                val count = withContext(Dispatchers.IO) {
                    if (perfMask and Perf.screen != 0 && power?.isInteractive == false) return@withContext 0
                    if (perfMask and Perf.space != 0 && context.cacheDir.usableSpace < 256L * 1024 * 1024) return@withContext 0
                    val restricted = if (perfMask and Perf.metered == 0) false else try {
                        network == null || network.isActiveNetworkMetered ||
                            network.restrictBackgroundStatus == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
                    } catch (_: SecurityException) {
                        true
                    }
                    val allowed = Perf.window(
                        perfMask, moving, low,
                        perfMask and Perf.battery != 0 && power?.isPowerSaveMode == true,
                        perfMask and Perf.thermal != 0 && android.os.Build.VERSION.SDK_INT >= 29 &&
                            (power?.currentThermalStatus ?: 0) >= android.os.PowerManager.THERMAL_STATUS_MODERATE,
                        restricted,
                    )
                    val battery = if (prefetchOptions and Perf.batteryLow != 0L) context.getSystemService(android.os.BatteryManager::class.java) else null
                    Perf.artworkCap(allowed, rate, prefetchOptions and Perf.hz != 0L, battery != null,
                        battery?.isCharging == true, battery?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1)
                }
                val songs = page.songs
                val start = (last + 1).coerceIn(0, songs.size)
                val urls = if (last < 0 || count == 0) emptyList() else {
                    val window = if (perfMask and Perf.lists != 0) {
                        songs.subList(start, minOf(start + count, songs.size)).asSequence()
                    } else songs.asSequence().drop(start).take(count)
                    window.mapNotNull { it.previewThumbnailUrl }.distinct().toList()
                }
                requests.update(urls)
            }
        } finally {
            requests.clear()
        }
    }

    LaunchedEffect(operationState.message) {
        val message = operationState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeOperationMessage()
    }

    fun downloadSongs(
        targetSongs: List<SongItem>,
        trackedPlaylistId: String? = null,
    ) {
        requireDownloadNotifications {
            coroutineScope.launch {
                val completed = downloadManager.downloadAll(targetSongs, trackedPlaylistId)
                val total = targetSongs.distinctBy { it.id }.size
                Toast
                    .makeText(
                        context,
                        getPluralString(Res.plurals.queued_songs, total, completed, total),
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isTopBarCollapsed by remember(scrollBehavior) { derivedStateOf { scrollBehavior.state.overlappedFraction > 0.5f } }
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    val selectionBar: @Composable () -> Unit = {
        val displayedKeys = displayedSongs.map(::occurrenceKey)
        SongSelectionControls(
            selectedCount = selectedSongs.size,
            selectedSongs = selectedSongs,
            onPlay = { playerConnection?.playQueue(selectedSongs.fromPlaylist(playlistId), 0, playlistInfo?.title, finite = true) },
            onShuffle = { playerConnection?.shuffleQueue(selectedSongs.fromPlaylist(playlistId), playlistInfo?.title, finite = true) },
            allSelected = selection.allSelected(displayedKeys),
            onDone = selection::exit,
            onSelectAll = { selection.toggleAll(displayedKeys) },
            onPlayNext = { playerConnection?.addToQueue(selectedSongs.fromPlaylist(playlistId), playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(selectedSongs.fromPlaylist(playlistId)) },
            onDownload = { downloadSongs(selectedSongs) },
            onAddToPlaylist = { addToPlaylist(selectedSongs) },
            onRemove =
                if (isEditablePlaylist) {
                    {
                        viewModel.removeSongs(selectedSongs)
                        selection.exit()
                    }
                } else {
                    null
                },
        )
    }

    Scaffold(
        modifier = Modifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = miniPlayerInset),
            )
        },
        topBar = {
            if (selection.active) {
                selectionBar()
            } else {
                TopAppBar(
                    title = {
                        if (isTopBarCollapsed) {
                            Text(
                                text = playlistInfo?.title ?: "",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.tvFocusHighlight(CircleShape),
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                MelogistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            modifier = Modifier.tvFocusHighlight(CircleShape).navigationPopupSource(),
                            onClick = { showMenu = true },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(MelogistIcons.Default.MoreVert, contentDescription = stringResource(Res.string.more))
                        }
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = if (isTopBarCollapsed) MaterialTheme.colorScheme.surface else Color.Transparent,
                            scrolledContainerColor = if (isTopBarCollapsed) MaterialTheme.colorScheme.surface else Color.Transparent,
                        ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = paddingValues.calculateBottomPadding())) {
            if (playlistInfo == null && preview == null && (isLoading || errorMessage == null)) {
                CollectionLoadingPlaceholder(Modifier.padding(top = paddingValues.calculateTopPadding()))
            } else if (playlistInfo == null && !isLoading && errorMessage != null) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(errorMessage ?: stringResource(Res.string.error_unknown))
                    TextButton(
                        onClick = { viewModel.loadPlaylist() },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.retry)) }
                }
            } else {
                PlaylistContent(
                    selectionActive = selection.active,
                    playlist = playlistInfo ?: preview,
                    loadingHeader =
                        if (playlistInfo == null && preview == null) {
                            { CollectionLoadingPlaceholder() }
                        } else {
                            null
                        },
                    emptyContent = if (playlistInfo == null) ({ CollectionSongsLoadingPlaceholder() }) else null,
                    artworkSongs = songs,
                    durationSongs =
                        durationSongs
                            .takeIf {
                                page?.let { !it.isOffline }
                                    ?: (hasCompleteStoredSnapshot || playlistInfo?.isLocal == true || playlistInfo?.id == "liked")
                            }.orEmpty(),
                    hasMoreSongs = page?.hasMore == true,
                    hiddenSongCount = (playlistTrackCount - songs.size).coerceAtLeast(0),
                    onEdit = null,
                    previewThumbnail = thumbnailHint ?: preview?.thumbnail,
                    paginationContent =
                        if (page?.hasMore == true || (page == null && errorMessage != null)) {
                            {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    if (isLoadingMore) {
                                        ContainedLoadingIndicator()
                                    } else if (errorMessage != null) {
                                        TextButton(
                                            onClick = {
                                                if (page == null) {
                                                    viewModel.loadPlaylist(forceRefresh = true)
                                                } else {
                                                    viewModel.loadMore(Int.MAX_VALUE, retry = true)
                                                }
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Text(stringResource(Res.string.retry))
                                        }
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    songs = displayedSongs,
                    preparedSongKeys = presentation.keys,
                    text = playlistContentText(),
                    onPlayAll = { playPlaylist() },
                    onShuffle = ::shuffleAll,
                    onTrackClick = { _, index ->
                        if (index >= displayedSongs.size) {
                            val suggestionIndex = index - displayedSongs.size
                            playerConnection?.playQueue(displayedSuggestions, suggestionIndex, suggestionsTitle)
                        } else if (selection.active) {
                            selection.toggle(occurrenceKey(displayedSongs[index]))
                        } else {
                            playPlaylist(index)
                        }
                    },
                    onTrackMenuClick = { song, index ->
                        selectedSongForMenu = song to playlistId.takeIf { index < displayedSongs.size }
                    },
                    onTrackLongClick = { song ->
                        if (!reorderMode) selection.selectRange(occurrenceKey(song), displayedSongs.map(::occurrenceKey))
                    },
                    listState = listState,
                    contentPadding =
                        PaddingValues(
                            top = paddingValues.calculateTopPadding(),
                            bottom =
                                paddingValues.calculateBottomPadding() +
                                    miniPlayerInset,
                        ),
                    currentSongId = currentSong?.id,
                    currentQueueItemId = currentSong?.originalQueueItemId,
                    currentSongOccurrenceKey = currentSong?.playlistOccurrenceIdentity(),
                    isPlaying = isPlaying,
                    suggestions = displayedSuggestions.takeIf { searchQuery.isBlank() }.orEmpty(),
                    onAddSuggestion = if (showRecommendations) ({ song -> viewModel.addSong(song) }) else null,
                    isAddingSuggestion = operationState.inProgressSongIds.isNotEmpty(),
                    suggestionFooter =
                        if (showRecommendations &&
                            (nextSuggestions.isNotEmpty() || remoteSuggestions?.canReload == true || suggestionsLoadFailed)
                        ) {
                            {
                                TextButton(
                                    enabled = !refreshingSuggestions,
                                    onClick = {
                                        if (suggestionsLoadFailed && nextSuggestions.isEmpty()) {
                                            refreshingSuggestions = true
                                            suggestionsRetry++
                                        } else if (nextSuggestions.isNotEmpty()) {
                                            shownSuggestionIds = seenSuggestionIds
                                            refreshedSuggestions = nextSuggestions
                                        } else {
                                            val previous = remoteSuggestions
                                            refreshedSuggestions = displayedSuggestions
                                            refreshingSuggestions = true
                                            coroutineScope.launch {
                                                try {
                                                    val next = viewModel.getPlaylistSuggestions(previous)
                                                    remoteSuggestions = next
                                                    val batch =
                                                        playlistRecommendationBatch(
                                                            next?.songs.orEmpty(),
                                                            durationSongs,
                                                            seenSuggestionIds,
                                                        )
                                                    if (batch.isEmpty()) {
                                                        snackbarHostState.showSnackbar(noNewSuggestions)
                                                    } else {
                                                        shownSuggestionIds = seenSuggestionIds
                                                        refreshedSuggestions = batch
                                                    }
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (_: Exception) {
                                                    snackbarHostState.showSnackbar(errorOccurredText)
                                                } finally {
                                                    refreshingSuggestions = false
                                                }
                                            }
                                        }
                                    },
                                ) { Text(stringResource(Res.string.refresh)) }
                            }
                        } else {
                            null
                        },
                    downloadedSongIds = downloadedSongIds,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    reorderMode = reorderMode,
                    onArtistClick = onArtistClick,
                    onReorder = { from, to -> viewModel.moveDisplayedSong(from, to, selectedSongs) },
                    onReorderFinished = viewModel::commitPendingReorder,
                    isFavorite = isFavorite,
                    onFavorite =
                        if (!isLocalPlaylist && !isEditablePlaylist &&
                            playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED", "LM")
                        ) {
                            { viewModel.toggleFavorite { downloadManager.downloadAll(it) } }
                        } else {
                            null
                        },
                    onMoreOptions = { showMenu = true },
                    onAddSong = if (isEditablePlaylist) ({ showAddSongSheet = true }) else null,
                    orderControls = {
                        PlaylistOrderControls(
                            text = playlistOrderControlsText(),
                            sort = sortType,
                            sortDirection = sortDirection,
                            reorderMode = reorderMode,
                            canReorder = isEditablePlaylist,
                            onSortChange = {
                                Settings.shared.setPlaylistSongSorting(
                                    "playlist:$playlistId",
                                    SavedPlaylistSongSorting(it, it.directionOnSelection(sortDirection)),
                                )
                            },
                            onSortDirectionChange = {
                                Settings.shared.setPlaylistSongSorting(
                                    "playlist:$playlistId",
                                    SavedPlaylistSongSorting(sortType, it),
                                )
                            },
                            onReorderModeChange = {
                                searchQuery = ""
                                val enabled = it
                                if (enabled && page?.hasMore == true) {
                                    viewModel.withAllSongs { Settings.shared.playlistEditLock = false }
                                } else {
                                    Settings.shared.playlistEditLock = !enabled
                                }
                            },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    },
                    trackTrailingContent =
                        if (selection.active) {
                            { song, _ ->
                                val key = occurrenceKey(song)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = selection.isSelected(key),
                                        onCheckedChange = { selection.toggle(key) },
                                    )
                                }
                            }
                        } else {
                            { song, _ ->
                                IconButton(
                                    modifier = Modifier.navigationPopupSource(),
                                    onClick = { selectedSongForMenu = song to playlistId },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        MelogistIcons.Default.MoreVert,
                                        contentDescription = stringResource(Res.string.more),
                                    )
                                }
                            }
                        },
                    trackContainer = { song, isSuggestion, content ->
                        val queuePlaylistId = playlistId.takeUnless { isSuggestion }
                        val canRemove =
                            !isSuggestion && isEditablePlaylist && !reorderMode && Settings.shared.swipeToRemoveSong
                        SwipeGestureHandler(
                            onSwipeLeft = {
                                if (canRemove) {
                                    viewModel.removeSong(song)
                                } else {
                                    playerConnection?.addToQueue(song.fromPlaylist(queuePlaylistId))
                                }
                            },
                            onSwipeRight = { playerConnection?.addToQueue(song.fromPlaylist(queuePlaylistId), playNext = true) },
                            enabled =
                                playerConnection != null && !reorderMode && !selection.active && (canRemove || Settings.shared.swipeToSong),
                            removeOnSwipeLeft = canRemove,
                            enableSwipeRight = Settings.shared.swipeToSong,
                            content = content,
                        )
                    },
                )
            }

            if ((isLoading || (searchQuery.isNotBlank() && isLoadingMore)) && playlistInfo != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    ContainedLoadingIndicator()
                }
            }
            if (operationState.inProgressSongIds.isNotEmpty()) {
                LinearWavyProgressIndicator(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = paddingValues.calculateTopPadding()),
                )
            }
        }

        playlistInfo?.let { playlist ->
            PopupVisibility(visible = showMenu) {
                PlaylistMenu(
                    playlist = playlist,
                    isFavorite = isFavorite,
                    onFavorite =
                        if (!isLocalPlaylist && !isEditablePlaylist &&
                            playlist.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED", "LM")
                        ) {
                            { viewModel.toggleFavorite { downloadManager.downloadAll(it) } }
                        } else {
                            null
                        },
                    onDismiss = { showMenu = false },
                    onPlay = {
                        playPlaylist()
                        showMenu = false
                    },
                    onShuffle = {
                        shuffleAll()
                        showMenu = false
                    },
                    onDownload = {
                        viewModel.withAllSongs {
                            downloadSongs(
                                it
                                    .sortedForPlaylist(
                                        sortType,
                                        sortDirection,
                                        playbackValues = SongMetadataState.playbackValuesSnapshot(sortType),
                                    ).filterForPlaylistSearch(searchQuery),
                                trackedPlaylistId = playlist.id,
                            )
                        }
                    },
                    onShare = {
                        val intent =
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    ShareUrls.playlist(playlist.id),
                                )
                            }
                        context.startActivity(Intent.createChooser(intent, sharePlaylistText))
                    },
                    onPlayNext = {
                        viewModel.withAllSongs { all ->
                            all
                                .sortedForPlaylist(
                                    sortType,
                                    sortDirection,
                                    playbackValues = SongMetadataState.playbackValuesSnapshot(sortType),
                                ).filterForPlaylistSearch(searchQuery)
                                .let { playerConnection?.addToQueue(it.fromPlaylist(playlistId), playNext = true) }
                        }
                    },
                    onAddToQueue = {
                        viewModel.withAllSongs { all ->
                            all
                                .sortedForPlaylist(
                                    sortType,
                                    sortDirection,
                                    playbackValues = SongMetadataState.playbackValuesSnapshot(sortType),
                                ).filterForPlaylistSearch(searchQuery)
                                .let { playerConnection?.addToQueue(it.fromPlaylist(playlistId)) }
                        }
                    },
                    onRename =
                        if (canEditSingle) {
                            { openFullEdit() }
                        } else {
                            null
                        },
                    additionalActions =
                        if (!canEditSingle) {
                            listOf(
                                PlayerMenuAction(
                                    icon = MelogistIcons.Outlined.Edit,
                                    title = stringResource(Res.string.edit_playlist_cover),
                                    onClick = { openFullEdit() },
                                ),
                            )
                        } else {
                            emptyList()
                        },
                    onDelete =
                        if ((isEditablePlaylist && isLocalPlaylist) || canRemoveFromLibrary) {
                            { showDeleteDialog = true }
                        } else {
                            null
                        },
                    onHideFromLibrary = { HiddenLibraryItems.hide(playlist) }.takeUnless { isHistoryPlaylistId(playlist.id) },
                    onExport = { viewModel.withAllSongs { exportSongs = it } },
                    loadSongs = { songs },
                )
            }
        }

        PopupContent(exportSongs) { collection ->
            CollectionExportDialog(
                title = playlistInfo?.title.orEmpty(),
                onDismiss = { exportSongs = null },
                loadSongs = { collection },
            )
        }

        if (showRenameDialog) {
            val dialogPreview =
                when {
                    stagedCoverRemove -> null
                    stagedCoverUri != null -> stagedCoverUri.toString()
                    else -> playlistInfo?.customThumbnail ?: playlistInfo?.thumbnail
                }
            val hasStagedCustom = !playlistInfo?.customThumbnail.isNullOrBlank() && !stagedCoverRemove
            AlertDialog(
                onDismissRequest = { cancelFullEdit() },
                title = { Text(stringResource(if (canEditSingle) Res.string.edit_playlist else Res.string.edit_playlist_cover)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (dialogPreview != null) {
                                PlaylistCoverImage(
                                    url = dialogPreview,
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                Image(
                                    painterResource(Res.drawable.logo),
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { launchCoverPicker() },
                                    enabled = coverReadJob == null,
                                    modifier = Modifier.tvFocusHighlight(CircleShape),
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(stringResource(Res.string.choose_from_library))
                                }
                                if (stagedCoverUri != null || hasStagedCustom) {
                                    TextButton(
                                        onClick = { stageCoverRemoval() },
                                        modifier = Modifier.tvFocusHighlight(CircleShape),
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Text(stringResource(Res.string.remove_custom_image))
                                    }
                                }
                            }
                        }
                        if (canEditSingle) {
                            OutlinedTextField(
                                state = draftName,
                                label = { Text(stringResource(Res.string.playlist_name)) },
                                lineLimits = TextFieldLineLimits.SingleLine,
                            )
                            OutlinedTextField(
                                state = draftDescription,
                                label = { Text(stringResource(Res.string.description)) },
                                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                            )
                        }
                    }
                },
                confirmButton = {
                    if (canEditSingle) {
                        TextButton(
                            enabled = draftName.text.isNotBlank() && coverReadJob == null,
                            onClick = { saveFullEdit() },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.save)) }
                    } else {
                        TextButton(
                            enabled = coverReadJob == null,
                            onClick = { saveFullEdit() },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.done)) }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { cancelFullEdit() }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
                },
            )
        }

        PopupVisibility(visible = showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = {
                    Text(
                        stringResource(
                            if (isLocalPlaylist ||
                                isEditablePlaylist
                            ) {
                                Res.string.delete_playlist_question
                            } else {
                                Res.string.remove_from_library
                            },
                        ),
                    )
                },
                text =
                    if (isLocalPlaylist || isEditablePlaylist) {
                        { Text(stringResource(Res.string.action_cannot_be_undone)) }
                    } else {
                        null
                    },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deletePlaylist { result ->
                                result.onSuccess {
                                    showDeleteDialog = false
                                    onBackClick()
                                }
                                result.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            if (it is PlaylistRemovalFailedException) errorOccurredText else deleteFailedText,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(
                            stringResource(
                                if (isLocalPlaylist ||
                                    isEditablePlaylist
                                ) {
                                    Res.string.delete
                                } else {
                                    Res.string.remove_from_library
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteDialog = false },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.cancel)) }
                },
            )
        }

        PopupVisibility(visible = showCoverMethodDialog) {
            PlaylistCoverMethodDialog(
                onDismiss = { showCoverMethodDialog = false },
                onSelect = { uploadToYouTube ->
                    showCoverMethodDialog = false
                    saveFullEdit(uploadToYouTube)
                },
            )
        }

        PopupVisibility(visible = showAddSongSheet) {
            AddSongSheet(
                isLocalPlaylist = isLocalPlaylist,
                existingSongIds = songs.mapTo(mutableSetOf()) { it.id },
                onDismiss = { showAddSongSheet = false },
                onAddSong = { song, allowDuplicate ->
                    viewModel.addSong(song, allowDuplicate)
                },
            )
        }

        PopupContent(selectedSongForMenu) { (song, queuePlaylistId) ->
            SongMenu(
                song = song,
                isLiked = SongLikeState.isLikedAsState(song.id),
                onDismiss = { selectedSongForMenu = null },
                onStartRadio = { playerConnection?.startRadio(song) },
                onPlayNext = { playerConnection?.addToQueue(song.fromPlaylist(queuePlaylistId), playNext = true) },
                onAddToQueue = { playerConnection?.addToQueue(song.fromPlaylist(queuePlaylistId)) },
                onLike = { SongLikeState.toggleLike(song) },
                onDownload = { downloadSongs(listOf(song)) },
                onGoToAlbum = song.album?.id?.let { albumId -> { onAlbumClick(albumId) } },
                onGoToArtist = onArtistClick,
                onRemove = if (isEditablePlaylist) ({ viewModel.removeSong(song) }) else null,
                removeLabel = stringResource(Res.string.remove_from_playlist),
            )
        }
    }
}

@Composable
private fun AddSongSheet(
    isLocalPlaylist: Boolean,
    existingSongIds: Set<String>,
    onDismiss: () -> Unit,
    onAddSong: (SongItem, Boolean) -> Unit,
) {
    val database = koinInject<MusicDatabase>()
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        AddSongSheetContent(
            database = database,
            isLocalPlaylist = isLocalPlaylist,
            existingSongIds = existingSongIds,
            onDismiss = onDismiss,
            onAddSong = onAddSong,
        )
    }
}

private fun Set<String>.toggle(value: String): Set<String> = if (value in this) this - value else this + value


