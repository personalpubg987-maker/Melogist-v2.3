package com.raza.melogist.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.appearance_title
import com.raza.melogist.shared.generated.resources.filter_library
import com.raza.melogist.shared.generated.resources.home
import com.raza.melogist.shared.generated.resources.profile
import com.raza.melogist.shared.generated.resources.search
import com.raza.melogist.shared.ui.icons.MelogistIcons
import org.jetbrains.compose.resources.stringResource

enum class DynamicNavTab {
    Home,
    Search,
    Library,
    Appearance,
    Profile,
}

@Composable
fun DynamicNavTab.label(): String =
    stringResource(
        when (this) {
            DynamicNavTab.Home -> Res.string.home
            DynamicNavTab.Search -> Res.string.search
            DynamicNavTab.Library -> Res.string.filter_library
            DynamicNavTab.Appearance -> Res.string.appearance_title
            DynamicNavTab.Profile -> Res.string.profile
        },
    )

@Composable
fun DynamicNavTab.icon(selected: Boolean): ImageVector =
    when (this) {
        DynamicNavTab.Home ->
            if (selected) MelogistIcons.Filled.Home else MelogistIcons.Outlined.Home
        DynamicNavTab.Search ->
            if (selected) MelogistIcons.Filled.Search else MelogistIcons.Outlined.Search
        DynamicNavTab.Library ->
            if (selected) MelogistIcons.Filled.LibraryMusic else MelogistIcons.Outlined.LibraryMusic
        DynamicNavTab.Appearance -> MelogistIcons.Outlined.Palette
        DynamicNavTab.Profile ->
            if (selected) MelogistIcons.Filled.AccountCircle else MelogistIcons.Outlined.AccountCircle
    }

/** A compact tab with the requested press/release spring and TextHandleMove haptic. */
@Composable
fun DynamicNavTabItem(
    tab: DynamicNavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = tab.label()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    var hasPressed by remember { mutableStateOf(false) }
    // Fixed white foreground for every tab; selection uses motion, not a new color.
    val iconColor = Color.White

    LaunchedEffect(pressed) {
        if (pressed) {
            hasPressed = true
            scale.animateTo(
                0.8f,
                spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
            )
        } else if (hasPressed) {
            scale.animateTo(
                1.15f,
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
            scale.animateTo(
                1f,
                spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
            )
        }
    }

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(50.dp))
                .selectable(
                    selected = selected,
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                    role = Role.Tab,
                    interactionSource = interactionSource,
                    indication = ripple(color = Color.White),
                ).scale(scale.value)
                .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon(selected),
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(22.dp),
        )
        Box(
            Modifier
                .size(4.dp)
                .background(if (selected) iconColor else Color.Transparent, CircleShape),
        )
        Text(
            text = label,
            color = iconColor,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
