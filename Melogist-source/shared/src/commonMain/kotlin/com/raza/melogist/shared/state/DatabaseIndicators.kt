package com.raza.melogist.shared.state

import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.db.entities.KIND_DOWNLOAD
import com.raza.melogist.shared.db.isDatabaseReadFailure
import com.raza.melogist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

fun MusicDatabase.observeDownloadedSongIds(): Flow<List<String>> = dao().cachedAudioIdsByKind(KIND_DOWNLOAD).keepLastOnDatabaseFailure()

internal fun <T> Flow<T>.keepLastOnDatabaseFailure(): Flow<T> =
    catch { error ->
        if (!error.isDatabaseReadFailure()) throw error
        // An empty result would mark every download or listened episode as missing.
        YtLogger.e("DatabaseIndicators", "Could not refresh library indicators", error)
    }
