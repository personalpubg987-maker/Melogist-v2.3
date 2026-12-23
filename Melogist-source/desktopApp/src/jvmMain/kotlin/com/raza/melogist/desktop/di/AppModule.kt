/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.desktop.di

import com.raza.melogist.desktop.state.playback.PlayerState
import com.raza.melogist.desktop.storage.DownloadManager
import com.raza.melogist.desktop.storage.SongCacheManager
import com.raza.melogist.desktop.storage.desktopSongOfflineAvailability
import com.raza.melogist.desktop.utils.ComposeTrayManager
import com.raza.melogist.desktop.youtube.DesktopPageBoundTokenRuntime
import com.metrolist.innertubex.extraction.TokenProvider
import com.raza.melogist.shared.db.MusicDatabase
import com.raza.melogist.shared.db.OfflineSongAvailability
import com.raza.melogist.shared.db.daos.DatabaseDao
import com.raza.melogist.shared.db.getDatabaseBuilder
import com.raza.melogist.shared.utils.OsUtil
import com.raza.melogist.shared.youtube.playback.DesktopTokenProvider
import com.raza.melogist.shared.youtube.playback.LocalAudioSource
import org.koin.dsl.module

val composeStateModule =
    module {
        single<MusicDatabase> { getDatabaseBuilder().build() }
        single<LocalAudioSource> {
            LocalAudioSource { id, song ->
                DownloadManager.getLocalPlaybackResource(id, song) ?: SongCacheManager.getCachedPlaybackResource(id, song)
            }
        }
        single<DatabaseDao> { get<MusicDatabase>().dao() }
        single<OfflineSongAvailability> { desktopSongOfflineAvailability(get()) }
        single {
            // Outside Windows the token WebView lives in the main window, which composes nothing while a --minimized
            // launch keeps it hidden, so token requests use the sidecar until the window is first shown.
            DesktopPageBoundTokenRuntime(isHostAvailable = { OsUtil.isWindows || !ComposeTrayManager.isHiddenAtStart })
        }
        single<TokenProvider> {
            DesktopTokenProvider(get<DesktopPageBoundTokenRuntime>()) {
                val queue = PlayerState.queue.snapshots.value
                queue.displayedItems
                    .asSequence()
                    .drop(queue.currentIndex + 1)
                    .take(2)
                    .map { it.id }
                    .toList()
            }
        }
    }
