package com.raza.melogist.shared.playback

import com.raza.melogist.shared.model.SongItem

const val QUEUE_SOURCE_ADDED_MANUALLY = "metrolist:queue-source:added-manually"
const val QUEUE_SOURCE_AUTO_MIX = "metrolist:queue-source:auto-mix"
const val QUEUE_SOURCE_RECOMMENDED = "metrolist:queue-source:recommended"

fun String?.isRecommendedQueueSource(): Boolean = this == QUEUE_SOURCE_RECOMMENDED || this == "Recommended"

fun String?.isAutoMixQueueSource(): Boolean = this == QUEUE_SOURCE_AUTO_MIX

fun String?.isRecommendationGeneratedQueueSource(): Boolean = isRecommendedQueueSource() || isAutoMixQueueSource()

fun SongItem.asManuallyAddedQueueItem(): SongItem =
    copy(
        queueSourceTitle =
            queueSourceTitle
                ?.takeUnless(String::isRecommendationGeneratedQueueSource)
                ?: QUEUE_SOURCE_ADDED_MANUALLY,
    )

/** The suggested song at [index] as the listener's own pick, or null when it is not a suggestion waiting its turn. */
fun MusicQueueState.promotedSuggestion(index: Int): SongItem? =
    entries
        .getOrNull(index)
        ?.song
        ?.takeIf { index > currentIndex && it.queueSourceTitle.isRecommendedQueueSource() }
        ?.asManuallyAddedQueueItem()

private fun String?.queuePlaylistId(): String? = this?.removePrefix("VL")?.takeIf(String::isNotBlank)

fun SongItem.fromPlaylist(playlistId: String?): SongItem = playlistId.queuePlaylistId()?.let { copy(queuePlaylistId = it) } ?: this

fun List<SongItem>.fromPlaylist(playlistId: String?): List<SongItem> {
    val id = playlistId.queuePlaylistId() ?: return this
    return map { it.copy(queuePlaylistId = id) }
}
