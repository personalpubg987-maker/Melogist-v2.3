package com.raza.melogist.shared.ui.utils

import android.os.Build
import com.raza.melogist.shared.settings.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val MAX_ARTWORK_BLUR_RADIUS_DP = 16f

actual fun Modifier.artworkBlur(
    radius: Dp,
    backgroundColor: Color,
): Modifier =
    // Smoothness guard: below API 31 Compose blur is a silent no-op that still allocates a
    // graphics layer, and very large radii burn GPU time on mid-range devices while scrolling.
    when {
        Settings.shared.performanceMode -> this
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> this
        radius.value > MAX_ARTWORK_BLUR_RADIUS_DP -> blur(MAX_ARTWORK_BLUR_RADIUS_DP.dp)
        else -> blur(radius)
    }
