package com.raza.melogist.desktop.state.content

import com.raza.melogist.shared.db.entities.PlaylistEntity
import com.raza.melogist.shared.db.hasCompleteStoredSongs
import com.raza.melogist.shared.model.SongItem
import kotlinx.coroutines.Job

internal fun hasCompleteStoredPlaylist(
    playlist: PlaylistEntity,
    songs: List<SongItem>,
): Boolean = playlist.hasCompleteStoredSongs(songs)

internal suspend fun awaitCompletePlaylist(
    loadJob: Job?,
    hasMore: () -> Boolean,
): Boolean {
    if (hasMore()) loadJob?.join()
    return !hasMore()
}
