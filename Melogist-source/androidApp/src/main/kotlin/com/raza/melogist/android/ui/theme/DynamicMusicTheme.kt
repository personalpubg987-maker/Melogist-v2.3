package com.raza.melogist.android.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Target colors for the current song. */
data class SongThemeState(
    val dominantColor: Color,
    val accentColor: Color,
    val ambientGlowColor: Color,
) {
    companion object {
        val Default =
            SongThemeState(
                dominantColor = Color(0xFF6750A4),
                accentColor = Color(0xFF9A82DB),
                ambientGlowColor = Color(0xFF4F378B),
            )
    }
}

/** Animated colors are kept separate from the target so drawing can read State objects. */
data class AnimatedSongThemeState(
    val animatedDominantColor: Color,
    val animatedAccentColor: Color,
    val animatedAmbientGlowColor: Color,
)

val LocalSongThemeState = compositionLocalOf { SongThemeState.Default }

fun SongPalette.toSongThemeState(): SongThemeState =
    SongThemeState(
        dominantColor = dominantColor,
        accentColor = vibrantColor,
        ambientGlowColor = ambientColor,
    )

/** Reload colors whenever the track or its artwork changes; stale requests are cancelled. */
@Composable
fun rememberSongThemeState(
    trackId: String?,
    artworkUrl: String?,
    fallback: SongThemeState = SongThemeState.Default,
): SongThemeState {
    val context = LocalContext.current
    var target by remember(trackId, artworkUrl, fallback) { mutableStateOf(fallback) }
    LaunchedEffect(trackId, artworkUrl, fallback, context) {
        target = fallback
        val url = artworkUrl ?: return@LaunchedEffect
        val palette =
            withContext(Dispatchers.IO) {
                runCatching {
                    SongPaletteExtractor.extractFromCoil(
                        context = context,
                        imageLoader = SingletonImageLoader.get(context),
                        model = url,
                        cacheKey = trackId?.let { "${it}|$url" } ?: url,
                    )
                }.getOrNull()
            }
        if (palette != null) target = palette.toSongThemeState()
    }
    return target
}

@Composable
fun rememberAnimatedSongThemeState(target: SongThemeState): AnimatedSongThemeState {
    val animatedDominantColor by animateColorAsState(
        targetValue = target.dominantColor,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "songDominantColor",
    )
    val animatedAccentColor by animateColorAsState(
        targetValue = target.accentColor,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "songAccentColor",
    )
    val animatedAmbientGlowColor by animateColorAsState(
        targetValue = target.ambientGlowColor,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "songAmbientGlowColor",
    )
    return remember(animatedDominantColor, animatedAccentColor, animatedAmbientGlowColor) {
        AnimatedSongThemeState(
            animatedDominantColor = animatedDominantColor,
            animatedAccentColor = animatedAccentColor,
            animatedAmbientGlowColor = animatedAmbientGlowColor,
        )
    }
}

/**
 * Dynamic glass background. The path and paint are cached; animated colors are read from
 * State objects during drawing instead of rebuilding the modifier on every frame.
 */
@Composable
fun Modifier.dynamicGlass(
    shape: Shape,
    dominantColor: Color,
    accentColor: Color,
    cornerRadius: Dp = 50.dp,
    hardwareBlur: Boolean = true,
): Modifier {
    val dominantState = rememberUpdatedState(dominantColor)
    val accentState = rememberUpdatedState(accentColor)
    val blurEffect =
        remember(hardwareBlur) {
            if (hardwareBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    RenderEffect
                        .createBlurEffect(30f, 30f, Shader.TileMode.CLAMP)
                        .asComposeRenderEffect()
                }.getOrNull()
            } else {
                null
            }
        }

    return this
        .clip(shape)
        .graphicsLayer {
            renderEffect = blurEffect
            compositingStrategy =
                if (blurEffect == null) CompositingStrategy.Auto else CompositingStrategy.Offscreen
        }.drawWithCache {
            val radius = cornerRadius.toPx()
            val capsulePath =
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(radius),
                        ),
                    )
                }
            val edge = Stroke(width = 1.dp.toPx())
            onDrawBehind {
                val dominant = dominantState.value
                val accent = accentState.value
                if (blurEffect == null) {
                    // Legacy devices keep the requested opaque-ish dark slate fallback.
                    drawPath(capsulePath, Color(0xEE161618))
                } else {
                    drawPath(capsulePath, Color(0xCC121214))
                    drawPath(capsulePath, dominant.copy(alpha = 0.22f))
                }
                drawPath(
                    capsulePath,
                    Brush.linearGradient(
                        colors =
                            listOf(
                                accent.copy(alpha = 0.35f),
                                Color(0x20FFFFFF),
                                accent.copy(alpha = 0.35f),
                            ),
                    ),
                    style = edge,
                )
            }
        }
}

/** A cached, unclipped ambient halo drawn behind the capsule. */
@Composable
fun Modifier.dynamicAmbientGlow(
    ambientGlowColor: Color,
    pulse: Float,
    cornerRadius: Dp = 50.dp,
    spread: Dp = 8.dp,
): Modifier {
    val colorState = rememberUpdatedState(ambientGlowColor)
    val pulseState = rememberUpdatedState(pulse)
    return drawWithCache {
        val spreadPx = spread.toPx()
        val radius = cornerRadius.toPx() + spreadPx
        val glowPath =
            Path().apply {
                addRoundRect(
                    RoundRect(
                        left = -spreadPx,
                        top = -spreadPx,
                        right = size.width + spreadPx,
                        bottom = size.height + spreadPx,
                        cornerRadius = CornerRadius(radius),
                    ),
                )
            }
        onDrawBehind {
            val glow = colorState.value.copy(alpha = 0.4f)
            drawPath(
                glowPath,
                glow.copy(alpha = glow.alpha * pulseState.value.coerceIn(0f, 1f)),
            )
        }
    }
}
