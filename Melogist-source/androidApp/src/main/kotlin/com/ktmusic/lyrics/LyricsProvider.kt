package com.ktmusic.lyrics

/** One lyrics source. To add a new one, implement this and add it to the list in [LyricsKit]. */
interface LyricsProvider {
    /** Stable key for your settings screen (order, on/off). */
    val id: String
    val name: String

    /** The best timing this source can give. The engine skips sources that can't improve on what it already has. */
    val bestSync: SyncType

    /**
     * Returns null when this source has nothing for the track.
     * Throws when it could not be asked (offline, 5xx, rate limited), so that miss isn't cached.
     */
    suspend fun fetch(query: TrackQuery): Lyrics?
}
