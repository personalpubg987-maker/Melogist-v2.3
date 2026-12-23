package com.raza.melogist.shared.settings

import com.raza.melogist.shared.model.CollectionSort
import com.raza.melogist.shared.model.PlaylistSongSort
import com.raza.melogist.shared.model.SortDirection
import kotlinx.serialization.Serializable

@Serializable
data class SavedPlaylistSongSorting(
    val sort: PlaylistSongSort,
    val direction: SortDirection,
)

@Serializable
data class SavedPlaylistCollectionSorting(
    val sort: CollectionSort,
    val direction: SortDirection,
)
