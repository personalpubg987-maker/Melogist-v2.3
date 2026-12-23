package com.raza.melogist.android.ui.theme

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The three artwork colors used by the dynamic capsule theme. */
data class SongPalette(
    val dominantColor: Color,
    val vibrantColor: Color,
    val ambientColor: Color,
)

/**
 * Palette-backed artwork extraction with bounded sampling and a small LRU cache.
 *
 * Coil requests explicitly disable hardware bitmaps: Palette needs readable pixels and
 * copying a hardware bitmap can fail on some Android versions. The original bitmap is
 * never recycled; only the temporary downsampled bitmap is released.
 */
object SongPaletteExtractor {
    private const val MAX_CACHE_ENTRIES = 32
    private const val MAX_SAMPLE_DIMENSION = 128
    private val fallbackColor = Color(0xFF6750A4)
    private val cacheMutex = Mutex()
    private val cache = linkedMapOf<String, SongPalette>()

    suspend fun extractFromBitmap(
        bitmap: Bitmap,
        cacheKey: String? = null,
    ): SongPalette {
        if (cacheKey != null) {
            val cached = cacheMutex.withLock { cache[cacheKey] }
            if (cached != null) return cached
        }

        val palette =
            withContext(Dispatchers.Default) {
                val sample = downsample(bitmap)
                try {
                    extractPalette(sample)
                } finally {
                    if (sample !== bitmap) sample.recycle()
                }
            }

        if (cacheKey != null) {
            cacheMutex.withLock {
                cache[cacheKey] = palette
                while (cache.size > MAX_CACHE_ENTRIES) {
                    cache.remove(cache.keys.first())
                }
            }
        }
        return palette
    }

    /** Extract colors from a successful Coil request without tying the caller to a Composable. */
    suspend fun extractFromCoil(
        context: Context,
        imageLoader: ImageLoader,
        model: Any?,
        cacheKey: String? = model as? String,
    ): SongPalette? {
        val request =
            ImageRequest
                .Builder(context)
                .data(model)
                .allowHardware(false)
                .build()
        val result = imageLoader.execute(request) as? SuccessResult ?: return null
        return extractFromBitmap(result.image.toBitmap(), cacheKey)
    }

    /** Extract colors from the latest successful state of a Coil AsyncImagePainter. */
    suspend fun extractFromPainter(
        painter: AsyncImagePainter,
        cacheKey: String? = null,
    ): SongPalette? {
        val success = painter.state.value as? AsyncImagePainter.State.Success ?: return null
        return extractFromBitmap(success.result.image.toBitmap(), cacheKey)
    }

    private fun extractPalette(bitmap: Bitmap): SongPalette {
        val palette = Palette.from(bitmap).maximumColorCount(32).generate()
        val fallback = fallbackColor.toArgb()
        val dominant = palette.getDominantColor(fallback)
        val vibrant = palette.getVibrantColor(dominant)
        val ambient = palette.getLightMutedColor(palette.getMutedColor(dominant))
        return SongPalette(
            dominantColor = Color(dominant),
            vibrantColor = Color(vibrant),
            ambientColor = Color(ambient),
        )
    }

    private fun downsample(bitmap: Bitmap): Bitmap {
        val largestSide = max(bitmap.width, bitmap.height)
        if (largestSide <= MAX_SAMPLE_DIMENSION) return bitmap
        val scale = min(1f, MAX_SAMPLE_DIMENSION.toFloat() / largestSide.toFloat())
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}
