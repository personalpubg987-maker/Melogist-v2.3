package com.raza.melogist.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Content host for the application navigation scaffold.
 *
 * Navigation colors are deliberately independent of the playing song. The capsule
 * uses its own fixed pitch-black/white theme, so no artwork palette is provided here.
 */
@Composable
fun MetrolistScaffold(content: @Composable () -> Unit) {
    content()
}

/**
 * Content scaffold used by the capsule integration.
 *
 * When floating navigation is enabled, callers pass system navigation-bar insets (bottom
 * only) as contentWindowInsets. The bottom inset is applied once to the content viewport;
 * the existing mini-player inset is compensated by the same amount in MetrolistApp so a
 * playlist's final track is not hidden behind the capsule or gesture bar.
 */
@Composable
fun MetrolistContentScaffold(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    contentWindowInsets: WindowInsets = WindowInsets.navigationBars,
    topBar: @Composable (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        contentWindowInsets = contentWindowInsets,
        topBar = topBar ?: {},
    ) { scaffoldPadding ->
        val bottomInset = scaffoldPadding.calculateBottomPadding()
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (bottomInset > 0.dp) Modifier.padding(bottom = bottomInset) else Modifier),
        ) {
            content(scaffoldPadding)
        }
    }
}
