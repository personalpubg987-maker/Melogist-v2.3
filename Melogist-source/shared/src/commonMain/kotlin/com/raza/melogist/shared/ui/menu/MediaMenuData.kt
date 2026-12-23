package com.raza.melogist.shared.ui.menu

import com.raza.melogist.shared.api.playlistSongs
import com.raza.melogist.shared.model.AlbumItem
import com.raza.melogist.shared.model.ArtistItem
import com.raza.melogist.shared.model.EpisodeItem
import com.raza.melogist.shared.model.PlaylistItem
import com.raza.melogist.shared.model.PodcastItem
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.YTItem
import com.raza.melogist.shared.model.toSongItem
import com.raza.melogist.shared.state.GlobalYouTubeRepository

suspend fun loadMediaItemSongs(item: YTItem): List<SongItem> {
    val repository = GlobalYouTubeRepository.instance
    return when (item) {
        is SongItem -> {
            listOf(item)
        }

        is EpisodeItem -> {
            listOf(item.toSongItem())
        }

        is AlbumItem -> {
            repository.getAlbum(item.id)?.songs.orEmpty()
        }

        is ArtistItem -> {
            repository.getArtistSongs(item.id)
        }

        is PlaylistItem -> {
            repository.getPlaylist(item.id).playlistSongs()
        }

        is PodcastItem -> {
            // Every page, so playback covers the whole podcast and can start from its first episode.
            buildList {
                repository.getPodcastPages(item.id).collect { page -> page.episodes.mapTo(this) { it.toSongItem(page.podcast.title) } }
            }
        }

        else -> {
            emptyList()
        }
    }
}
