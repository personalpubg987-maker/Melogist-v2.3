package com.raza.melogist.shared.ui.menu

import androidx.compose.runtime.Composable
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.add_to_playlist
import com.raza.melogist.shared.generated.resources.adjust_audio_equalizer
import com.raza.melogist.shared.generated.resources.allow_song_to_be_liked_again
import com.raza.melogist.shared.generated.resources.block_artist
import com.raza.melogist.shared.generated.resources.dislike_song
import com.raza.melogist.shared.generated.resources.dislike_this_song_on_youtube_music
import com.raza.melogist.shared.generated.resources.equalizer
import com.raza.melogist.shared.generated.resources.listen_together
import com.raza.melogist.shared.generated.resources.playback_speed
import com.raza.melogist.shared.generated.resources.remove_dislike
import com.raza.melogist.shared.generated.resources.share
import com.raza.melogist.shared.generated.resources.start_radio
import com.raza.melogist.shared.generated.resources.suggest_to_host
import com.raza.melogist.shared.generated.resources.tempo_and_pitch
import com.raza.melogist.shared.generated.resources.view_album
import com.raza.melogist.shared.generated.resources.view_podcast
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.ui.LocalIsTv
import com.raza.melogist.shared.ui.components.PlayerMenuAction
import com.raza.melogist.shared.ui.icons.MelogistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun songPrimaryActions(
    onDismiss: () -> Unit,
    isGuest: Boolean = false,
    onStartRadio: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onAltShare: (() -> Unit)? = null,
    playbackEnabled: Boolean = true,
): List<PlayerMenuAction> =
    listOfNotNull(
        onStartRadio?.takeUnless { isGuest }?.let {
            action(MelogistIcons.Outlined.Sensors, stringResource(Res.string.start_radio), onDismiss, it).copy(enabled = playbackEnabled)
        },
        onAddToPlaylist?.let {
            PlayerMenuAction(MelogistIcons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.add_to_playlist), onClick = it)
        },
        onShare?.takeUnless { LocalIsTv.current }?.let {
            action(MelogistIcons.Outlined.Share, stringResource(Res.string.share), onDismiss, it, onLongClick = onAltShare)
        },
    )

@Composable
fun dislikeMenuAction(
    isDisliked: Boolean,
    onDismiss: () -> Unit,
    onDislike: (() -> Unit)?,
    showDescription: Boolean = false,
): PlayerMenuAction? =
    onDislike?.let {
        action(
            if (isDisliked) MelogistIcons.Filled.ThumbDown else MelogistIcons.Outlined.ThumbDown,
            stringResource(if (isDisliked) Res.string.remove_dislike else Res.string.dislike_song),
            onDismiss,
            it,
            description =
                if (showDescription) {
                    stringResource(
                        if (isDisliked) Res.string.allow_song_to_be_liked_again else Res.string.dislike_this_song_on_youtube_music,
                    )
                } else {
                    null
                },
        )
    }

@Composable
fun blockArtistMenuAction(
    onDismiss: () -> Unit,
    onBlockArtist: (() -> Unit)?,
    description: String? = null,
): PlayerMenuAction? =
    onBlockArtist?.let {
        action(MelogistIcons.Outlined.Block, stringResource(Res.string.block_artist), onDismiss, it, description)
    }

@Composable
fun albumNavigationMenuAction(
    onDismiss: () -> Unit,
    onGoToAlbum: (() -> Unit)?,
    description: String? = null,
    isPodcast: Boolean = false,
): PlayerMenuAction? =
    onGoToAlbum?.let {
        action(
            MelogistIcons.Outlined.Album,
            stringResource(if (isPodcast) Res.string.view_podcast else Res.string.view_album),
            onDismiss,
            it,
            description,
        )
    }

@Composable
fun suggestToHostMenuAction(
    onDismiss: () -> Unit,
    onSuggest: () -> Unit,
): PlayerMenuAction =
    action(MelogistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(Res.string.suggest_to_host), onDismiss, onSuggest)

@Composable
fun listenTogetherMenuAction(
    onDismiss: () -> Unit,
    onNavigate: (() -> Unit)?,
): PlayerMenuAction? =
    onNavigate?.takeIf { Settings.shared.listenTogetherEnabled }?.let {
        action(MelogistIcons.Outlined.Group, stringResource(Res.string.listen_together), onDismiss, it)
    }

@Composable
fun equalizerMenuAction(
    onOpen: () -> Unit,
    showDescription: Boolean = true,
): PlayerMenuAction =
    PlayerMenuAction(
        MelogistIcons.Outlined.BarChart,
        stringResource(Res.string.equalizer),
        if (showDescription) stringResource(Res.string.adjust_audio_equalizer) else null,
        onClick = onOpen,
    )

@Composable
fun tempoPitchMenuAction(
    varispeed: Boolean,
    onOpen: () -> Unit,
): PlayerMenuAction =
    PlayerMenuAction(
        MelogistIcons.Outlined.Tune,
        stringResource(if (varispeed) Res.string.playback_speed else Res.string.tempo_and_pitch),
        onClick = onOpen,
    )
