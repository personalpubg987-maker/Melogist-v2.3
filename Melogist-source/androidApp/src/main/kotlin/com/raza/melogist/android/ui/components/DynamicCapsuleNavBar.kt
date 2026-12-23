package com.raza.melogist.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CapsuleHeight = 64.dp
private val CapsuleShape = RoundedCornerShape(50.dp)
private val CapsuleGlassBlack =
    Brush.verticalGradient(
        colors = listOf(
            Color(0xC6000000),
            Color(0xB3000000),
            Color(0xAD000000),
        ),
    )
private val CapsuleEdge = Color(0x30FFFFFF)

/**
 * Floating 88%-width capsule. Its occupied height is reported through the existing
 * floating-navigation slot so content and mini-player insets remain centralized.
 *
 * This navigation bar uses a subtle translucent smoked-glass finish: the dark
 * background remains visible through the capsule without becoming fully transparent.
 * White labels and icons stay fixed; song artwork never changes its colors.
 */
@Composable
fun DynamicCapsuleNavBar(
    selectedTab: DynamicNavTab?,
    onSelect: (DynamicNavTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<DynamicNavTab> = DynamicNavTab.entries,
    navigationVisible: Boolean = true,
) {
    AnimatedVisibility(
        visible = navigationVisible,
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(top = 8.dp, bottom = 8.dp),
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(0.88f)
                        .height(CapsuleHeight),
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(CapsuleShape)
                        .background(CapsuleGlassBlack, CapsuleShape)
                        .border(1.dp, CapsuleEdge, CapsuleShape),
                )
                Row(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        DynamicNavTabItem(
                            tab = tab,
                            selected = tab == selectedTab,
                            onClick = { onSelect(tab) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(52.dp),
                        )
                    }
                }
            }
        }
    }
}
