package com.raza.melogist.desktop.storage

import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.db.entities.toSongItem
import com.raza.melogist.shared.model.SongItem
import com.raza.melogist.shared.model.isPodcast
import com.raza.melogist.shared.utils.Logger
import kotlinx.coroutines.CancellationException

internal suspend fun storedAudioReportingSong(
    song: SongItem?,
    database: MusicDatabase?,
): SongItem? {
    if (song == null || song.isLocal || song.isUploaded || song.isPodcast || song.id.startsWith("local_")) return song
    return try {
        database?.dao()?.getSongById(song.id)?.toSongItem() ?: song
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Logger.w("StoredAudioHistory", "Could not read playback reporting metadata", error)
        null
    }
}
