package com.raza.melogist.android.ui.components

import com.raza.melogist.android.playback.PlayerConnection
import com.raza.melogist.android.ui.utils.playSong
import com.raza.melogist.shared.model.AlbumItem
import com.raza.melogist.shared.model.ArtistItem
import com.raza.melogist.shared.model.BrowseItem
import com.raza.melogist.shared.model.EpisodeItem
import com.raza.melogist.shared.model.PlaylistItem
import com.raza.melogist.shared.model.PodcastItem
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.YTItem
import com.raza.melogist.shared.model.toSongItem
import com.raza.melogist.shared.ui.components.CollectionPreviews
import kotlinx.coroutines.CoroutineScope

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String, String?) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    songs: List<SongItem> = emptyList(),
    startVideo: Boolean = false,
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope, songs, startVideo = startVideo)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            CollectionPreviews.record(item)
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id, item.thumbnail)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            playSong(item.toSongItem(), playerConnection, scope, songs)
        }

        is BrowseItem -> {
            onNavigateToBrowse(item.id, item.params, item.title)
        }
    }
}
