package com.raza.melogist.android.di

import android.app.Application
import com.raza.melogist.android.R
import com.raza.melogist.android.data.PlayHistoryRepository
import com.raza.melogist.android.playback.AndroidPlayerPlatformServices
import com.raza.melogist.android.playback.PlayerConnection
import com.raza.melogist.android.viewmodels.AboutArtistViewModel
import com.raza.melogist.android.viewmodels.AlbumViewModel
import com.raza.melogist.android.viewmodels.ArtistViewModel
import com.raza.melogist.android.viewmodels.BrowseViewModel
import com.raza.melogist.android.viewmodels.HistoryViewModel
import com.raza.melogist.android.viewmodels.HomeViewModel
import com.raza.melogist.android.viewmodels.LibraryViewModel
import com.raza.melogist.android.viewmodels.PlaybackViewModel
import com.raza.melogist.android.viewmodels.PlaylistViewModel
import com.raza.melogist.android.viewmodels.SearchViewModel
import com.raza.melogist.android.viewmodels.StatsViewModel
import com.raza.melogist.shared.api.artwork.AnimatedArtworkService
import com.raza.melogist.shared.api.artwork.DirectCanvasProvider
import com.raza.melogist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelsModule =
    module {
        singleOf(::PlayHistoryRepository)

        viewModel { StatsViewModel(get<PlayHistoryRepository>()) }

        viewModel { params ->
            AlbumViewModel(
                params.getOrNull(),
                get(),
                get(),
                get<CoroutineScope>(),
            )
        }

        singleOf(::AnimatedArtworkService)

        viewModel { params ->
            BrowseViewModel(params[0], params[1], params[2], params[3])
        }

        viewModel { params ->
            ArtistViewModel(params.getOrNull(), get(), get(), get<CoroutineScope>())
        }

        viewModel { (id: String, name: String) -> AboutArtistViewModel(id, name) }

        viewModel {
            PlaybackViewModel(
                androidContext().applicationContext as Application,
                get(),
                get(),
            )
        }

        viewModel { HistoryViewModel(get<PlayHistoryRepository>(), get<CoroutineScope>()) }
        viewModelOf(::LibraryViewModel)
        viewModel {
            HomeViewModel(
                database = get(),
                likedSongsName = androidContext().getString(R.string.liked_songs),
            )
        }
        viewModelOf(::SearchViewModel)
        single { DirectCanvasProvider(get()) }

        viewModel { params ->
            PlaylistViewModel(
                params.getOrNull(),
                get(),
                get<CoroutineScope>(),
                thumbnailHint = params[1],
            )
        }

        single {
            PlayerViewModel(
                playerConnection = get<PlayerConnection>(),
                imageLoader = get(),
                platformContext = androidContext().applicationContext,
                platform = AndroidPlayerPlatformServices(androidContext().applicationContext, get(), get()),
                lyricsRepository = get(),
                animatedArtworkService = get(),
                musicVideoResolver = get(),
                viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            )
        }
    }
