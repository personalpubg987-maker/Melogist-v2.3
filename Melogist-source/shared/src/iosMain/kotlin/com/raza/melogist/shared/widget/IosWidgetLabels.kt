package com.raza.melogist.shared.widget

import androidx.compose.runtime.snapshotFlow
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.action_like
import com.raza.melogist.shared.generated.resources.choose_something_below
import com.raza.melogist.shared.generated.resources.listening
import com.raza.melogist.shared.generated.resources.next
import com.raza.melogist.shared.generated.resources.not_playing
import com.raza.melogist.shared.generated.resources.now_playing
import com.raza.melogist.shared.generated.resources.pause
import com.raza.melogist.shared.generated.resources.play
import com.raza.melogist.shared.generated.resources.play_pause
import com.raza.melogist.shared.generated.resources.playlists
import com.raza.melogist.shared.generated.resources.previous
import com.raza.melogist.shared.generated.resources.recognition_failed
import com.raza.melogist.shared.generated.resources.tap_to_play
import com.raza.melogist.shared.generated.resources.turntable_widget_description
import com.raza.melogist.shared.generated.resources.unlike
import com.raza.melogist.shared.generated.resources.widget_description
import com.raza.melogist.shared.generated.resources.widget_expressive_description
import com.raza.melogist.shared.generated.resources.widget_expressive_player
import com.raza.melogist.shared.generated.resources.widget_music_player
import com.raza.melogist.shared.generated.resources.widget_playlists_description
import com.raza.melogist.shared.generated.resources.widget_recognizer_description
import com.raza.melogist.shared.generated.resources.widget_recognizer_mic_desc
import com.raza.melogist.shared.generated.resources.widget_recognizer_name
import com.raza.melogist.shared.generated.resources.widget_recognizer_no_match
import com.raza.melogist.shared.generated.resources.widget_recognizer_open_result
import com.raza.melogist.shared.generated.resources.widget_recognizer_processing
import com.raza.melogist.shared.generated.resources.widget_recognizer_tap_to_search
import com.raza.melogist.shared.generated.resources.widget_turntable
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.ui.settings.iosAppResourceEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

private const val LABELS_KEY = "MetrolistWidgetLabels"

// Decoded by WidgetLabels in iosApp/MetrolistWidget/WidgetSupport.swift; the widget has no string catalog.
@Serializable
private data class WidgetLabels(
    val musicPlayer: String,
    val musicPlayerDescription: String,
    val expressivePlayer: String,
    val expressivePlayerDescription: String,
    val turntable: String,
    val turntableDescription: String,
    val playlists: String,
    val playlistsDescription: String,
    val recognizer: String,
    val recognizerDescription: String,
    val nowPlaying: String,
    val notPlaying: String,
    val tapToOpen: String,
    val chooseSomethingBelow: String,
    val play: String,
    val pause: String,
    val playPause: String,
    val next: String,
    val previous: String,
    val like: String,
    val unlike: String,
    val tapToIdentify: String,
    val listening: String,
    val identifying: String,
    val noMatch: String,
    val identifySong: String,
    val openResult: String,
    val recognitionFailed: String,
)

internal object IosWidgetLabels {
    internal fun launch(scope: CoroutineScope): Job =
        scope.launch {
            snapshotFlow { Settings.shared.appLanguage }.distinctUntilChanged().collect {
                IosWidgets.write(LABELS_KEY, Json.encodeToString(labels(iosAppResourceEnvironment())))
            }
        }

    private suspend fun labels(environment: ResourceEnvironment): WidgetLabels {
        suspend fun text(resource: StringResource) = getString(environment, resource)
        return WidgetLabels(
            musicPlayer = text(Res.string.widget_music_player),
            musicPlayerDescription = text(Res.string.widget_description),
            expressivePlayer = text(Res.string.widget_expressive_player),
            expressivePlayerDescription = text(Res.string.widget_expressive_description),
            turntable = text(Res.string.widget_turntable),
            turntableDescription = text(Res.string.turntable_widget_description),
            playlists = text(Res.string.playlists),
            playlistsDescription = text(Res.string.widget_playlists_description),
            recognizer = text(Res.string.widget_recognizer_name),
            recognizerDescription = text(Res.string.widget_recognizer_description),
            nowPlaying = text(Res.string.now_playing),
            notPlaying = text(Res.string.not_playing),
            tapToOpen = text(Res.string.tap_to_play),
            chooseSomethingBelow = text(Res.string.choose_something_below),
            play = text(Res.string.play),
            pause = text(Res.string.pause),
            playPause = text(Res.string.play_pause),
            next = text(Res.string.next),
            previous = text(Res.string.previous),
            like = text(Res.string.action_like),
            unlike = text(Res.string.unlike),
            tapToIdentify = text(Res.string.widget_recognizer_tap_to_search),
            listening = text(Res.string.listening),
            identifying = text(Res.string.widget_recognizer_processing),
            noMatch = text(Res.string.widget_recognizer_no_match),
            identifySong = text(Res.string.widget_recognizer_mic_desc),
            openResult = text(Res.string.widget_recognizer_open_result),
            recognitionFailed = text(Res.string.recognition_failed),
        )
    }
}
