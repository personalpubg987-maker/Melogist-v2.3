@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.raza.melogist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.active
import com.raza.melogist.shared.generated.resources.cast
import com.raza.melogist.shared.generated.resources.device_connect_title
import com.raza.melogist.shared.generated.resources.fullscreen
import com.raza.melogist.shared.generated.resources.lyrics
import com.raza.melogist.shared.generated.resources.queue
import com.raza.melogist.shared.generated.resources.shuffle
import com.raza.melogist.shared.generated.resources.sleep_timer
import com.raza.melogist.shared.generated.resources.subtitles
import com.raza.melogist.shared.generated.resources.video_viewer
import com.raza.melogist.shared.model.RepeatMode
import com.raza.melogist.shared.settings.PlayerBottomButton
import com.raza.melogist.shared.settings.Settings
import com.raza.melogist.shared.ui.LocalIsTv
import com.raza.melogist.shared.ui.icons.MelogistIcons
import com.raza.melogist.shared.ui.navigation.navigationPopupSource
import com.raza.melogist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlayerConnectedButtonGroup(
    onQueueClick: () -> Unit,
    onLyricsClick: (() -> Unit)?,
    isLyricsActive: Boolean = false,
    isQueueActive: Boolean = false,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    volume: Float = 1f,
    onVolumeChange: (Float) -> Unit = {},
    onMiniplayerClick: (() -> Unit)? = null,
    showMiniplayer: Boolean = false,
    onFullscreenClick: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    onShuffleClick: (() -> Unit)? = null,
    isShuffled: Boolean = false,
    onRepeatClick: (() -> Unit)? = null,
    repeatMode: RepeatMode = RepeatMode.OFF,
    onSleepTimerClick: (() -> Unit)? = null,
    isSleepTimerActive: Boolean = false,
    sleepTimerDisplay: String? = null,
    sleepTimerContentDescription: String? = null,
    onVideoClick: (() -> Unit)? = null,
    isVideoActive: Boolean = false,
    isVideoEnabled: Boolean = true,
    onSubtitleClick: (() -> Unit)? = null,
    isSubtitleActive: Boolean = false,
    onCastClick: (() -> Unit)? = null,
    isCasting: Boolean = false,
    onDeviceConnectClick: (() -> Unit)? = null,
    isDeviceConnectActive: Boolean = false,
    touchTarget: Dp = 40.dp,
    sectioned: Boolean = false,
    buttonOrder: List<PlayerBottomButton>? = null,
) {
    val iconSize = if (compact) 20.dp else 24.dp
    val buttonWidth = playerGroupButtonWidth(touchTarget)

    val actions =
        orderedPlayerControlActions(
            buttonOrder,
            PlayerBottomButton.QUEUE to
                PlayerControlAction(
                    icon = MelogistIcons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = stringResource(Res.string.queue),
                    onClick = onQueueClick,
                    checked = isQueueActive,
                ),
            PlayerBottomButton.SLEEP_TIMER to
                onSleepTimerClick?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Default.Bedtime,
                        contentDescription = sleepTimerContentDescription ?: stringResource(Res.string.sleep_timer),
                        onClick = it,
                        checked = isSleepTimerActive,
                        text = sleepTimerDisplay,
                    )
                },
            PlayerBottomButton.SHUFFLE to
                onShuffleClick?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Rounded.Shuffle,
                        contentDescription = stringResource(Res.string.shuffle),
                        onClick = it,
                        checked = isShuffled,
                    )
                },
            PlayerBottomButton.LYRICS to
                onLyricsClick?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Default.Lyrics,
                        contentDescription = stringResource(Res.string.lyrics),
                        onClick = it,
                        checked = isLyricsActive,
                    )
                },
            PlayerBottomButton.REPEAT to
                onRepeatClick?.let {
                    PlayerControlAction(
                        icon = if (repeatMode == RepeatMode.ONE) MelogistIcons.Rounded.RepeatOne else MelogistIcons.Rounded.Repeat,
                        contentDescription = repeatContentDescription(repeatMode),
                        onClick = it,
                        checked = repeatMode != RepeatMode.OFF,
                    )
                },
            PlayerBottomButton.CAST to
                onCastClick?.takeIf { !LocalIsTv.current && Settings.shared.isPlayerCastButtonVisible }?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Outlined.Cast,
                        contentDescription = stringResource(Res.string.cast),
                        onClick = it,
                        checked = isCasting,
                    )
                },
            null to
                onDeviceConnectClick?.let {
                    PlayerControlAction(
                        icon =
                            if (isDeviceConnectActive) {
                                MelogistIcons.Filled.Devices
                            } else {
                                MelogistIcons.Outlined.Devices
                            },
                        contentDescription = stringResource(Res.string.device_connect_title),
                        onClick = it,
                        checked = isDeviceConnectActive,
                    )
                },
            PlayerBottomButton.VIDEO to
                onVideoClick?.takeIf { Settings.shared.showPlayerVideoButton }?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Filled.Movie,
                        contentDescription = stringResource(Res.string.video_viewer),
                        onClick = it,
                        checked = isVideoActive,
                        enabled = isVideoEnabled,
                    )
                },
            null to
                onSubtitleClick?.let {
                    PlayerControlAction(
                        icon = MelogistIcons.Default.ClosedCaption,
                        contentDescription = stringResource(Res.string.subtitles),
                        onClick = it,
                        checked = isSubtitleActive,
                    )
                },
            null to
                onFullscreenClick?.let {
                    PlayerControlAction(
                        icon = if (isFullscreen) MelogistIcons.Default.FullscreenExit else MelogistIcons.Default.Fullscreen,
                        contentDescription = stringResource(Res.string.fullscreen),
                        onClick = it,
                        checked = isFullscreen,
                    )
                },
        )

    if (actions.isEmpty()) return

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(touchTarget).playerControlBlend(),
    ) {
        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val leading = index == 0
                    val trailing = index == actions.lastIndex
                    PlayerGroupToggleButton(
                        checked = action.checked == true,
                        onCheckedChange = { action.onClick() },
                        leading = leading,
                        trailing = trailing,
                        height = touchTarget,
                        enabled = action.enabled,
                        contentPadding =
                            if (action.text != null) {
                                PaddingValues(horizontal = 8.dp)
                            } else {
                                PaddingValues(0.dp)
                            },
                        modifier =
                            Modifier
                                .navigationPopupSource()
                                .then(if (action.text != null) Modifier.widthIn(min = buttonWidth) else Modifier.width(buttonWidth))
                                .tvFocusHighlight(playerGroupButtonShapes(leading, trailing).shape, bringIntoView = false),
                    ) {
                        if (action.text != null) {
                            Text(
                                text = action.text,
                                modifier = Modifier.semantics { contentDescription = action.contentDescription },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.contentDescription,
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                },
                menuContent = {
                    // The menu draws an app surface, so take the accent from the app theme.
                    PlayerControlColors {
                        val isChecked = action.checked == true
                        val activeColor = MaterialTheme.colorScheme.primary
                        val defaultColor = MaterialTheme.colorScheme.onSurface
                        DropdownMenuItem(
                            modifier =
                                Modifier
                                    .widthIn(min = 180.dp)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            leadingIcon = {
                                Icon(
                                    action.icon,
                                    contentDescription = null,
                                    tint =
                                        if (isChecked) {
                                            activeColor
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                            },
                            text = {
                                Text(
                                    action.contentDescription,
                                    color = if (isChecked) activeColor else defaultColor,
                                    fontWeight =
                                        if (isChecked) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                )
                            },
                            trailingIcon =
                                if (isChecked || action.trailingText != null) {
                                    @Composable {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (action.trailingText != null) {
                                                Text(
                                                    action.trailingText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = activeColor,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            if (isChecked) {
                                                Icon(
                                                    MelogistIcons.Default.Check,
                                                    contentDescription = stringResource(Res.string.active),
                                                    tint = activeColor,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                            onClick = { action.onClick() },
                            enabled = action.enabled,
                        )
                    }
                },
            )
        }
    }
}
