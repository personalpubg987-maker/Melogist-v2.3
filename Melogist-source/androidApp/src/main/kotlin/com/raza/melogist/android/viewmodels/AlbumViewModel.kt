package com.raza.melogist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.raza.melogist.android.playback.SongDownloadManager
import com.raza.melogist.shared.api.YouTubeRepository
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.model.AlbumItem
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.settings.BlockedContent
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.state.AlbumLikeState
import com.raza.melogist.shared.state.AlbumLikeToggleAlreadyInProgressException
import com.raza.melogist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import com.raza.melogist.shared.viewmodels.AlbumViewModel as SharedAlbumViewModel

class AlbumViewModel(
    val albumId: String? = null,
    private val database: MusicDatabase,
    private val downloadManager: SongDownloadManager,
    private val applicationScope: CoroutineScope,
    repository: YouTubeRepository = GlobalYouTubeRepository.instance,
) : ViewModel() {
    val shared = SharedAlbumViewModel(albumId, viewModelScope, repository)
    private val _isFavorite = MutableStateFlow(false)
    val isFavorite = _isFavorite.asStateFlow()
    private var favoriteJob: Job? = null

    init {
        albumId?.let(::refreshFavorite)
    }

    fun loadAlbum(albumId: String) {
        shared.loadAlbum(albumId)
        refreshFavorite(albumId)
    }

    fun toggleFavorite(
        album: AlbumItem,
        songs: List<SongItem>,
    ) {
        if (savingFavorite) return
        savingFavorite = true
        val cursor =
            shared.albumPage.value
                ?.takeIf { it.album.id == album.id }
                ?.playlistPage
                ?.takeIf { it.hasMore }
        AlbumLikeState.toggleAlbumLike(album, songs) { result ->
            savingFavorite = false
            result
                .onSuccess { liked ->
                    if (shared.selectedAlbumId.value == album.id) _isFavorite.value = liked
                    if (shouldAutoDownloadLikedAlbum(liked, Settings.shared.autoDownloadSavedCollections, songs.size, cursor != null)) {
                        applicationScope.launch(Dispatchers.IO) {
                            try {
                                val allSongs =
                                    songsForLikedAlbumDownload(songs, cursor != null) {
                                        GlobalYouTubeRepository.instance
                                            .completePlaylistPage(
                                                checkNotNull(cursor),
                                                applyContentFilters = false,
                                            ).songs
                                    }
                                if (allSongs.isNotEmpty()) downloadManager.downloadAll(allSongs)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.w("Unable to load album for automatic download type=%s", e::class.simpleName)
                            }
                        }
                    }
                }.onFailure {
                    if (it !is AlbumLikeToggleAlreadyInProgressException) _favoriteFailed.value = true
                }
        }
    }

    private var savingFavorite = false
    private val _favoriteFailed = MutableStateFlow(false)
    val favoriteFailed = _favoriteFailed.asStateFlow()

    fun consumeFavoriteFailure() {
        _favoriteFailed.value = false
    }

    private fun refreshFavorite(albumId: String) {
        favoriteJob?.cancel()
        favoriteJob =
            viewModelScope.launch(Dispatchers.IO) {
                database.dao().album(albumId).collect { album ->
                    _isFavorite.value = album?.album?.bookmarkedAt != null
                }
            }
    }
}

internal fun shouldAutoDownloadLikedAlbum(
    isLiked: Boolean,
    autoDownloadOnLike: Boolean,
    songCount: Int,
    hasMoreSongs: Boolean,
): Boolean = isLiked && autoDownloadOnLike && (songCount > 0 || hasMoreSongs)

internal suspend fun songsForLikedAlbumDownload(
    visibleSongs: List<SongItem>,
    hasMoreSongs: Boolean,
    loadComplete: suspend () -> List<SongItem>,
): List<SongItem> = BlockedContent.filterPlayableSongs(if (hasMoreSongs) loadComplete() else visibleSongs)
