package com.metrolist.music.ui.utils

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

@Immutable
data class CoverPalette(
    val primary: Color = Color(0xFF4A535C),
    val secondary: Color = Color(0xFF2E353E),
    val tertiary: Color = Color(0xFF6B5368),
    val deep: Color = Color(0xFF101218),
)

/**
 * CoverBlurHelper — Pre-computes and caches creamy full-bleed background artwork blur
 * and dynamic 4-color song palettes on a worker thread.
 *
 * Uses a 4-pass moving-average box blur on a 96px bitmap (radius 16) for an ultra-soft,
 * Apple Music / BitChord-like Gaussian glow stretched edge-to-edge with 0 GPU RenderEffect cost.
 */
object CoverBlurHelper {
    private val blurCache = LruCache<String, Bitmap>(12)
    private val paletteCache = LruCache<String, CoverPalette>(24)

    fun getCached(url: String): Bitmap? = blurCache.get(url)

    fun getCachedPalette(url: String): CoverPalette? = paletteCache.get(url)

    suspend fun getOrComputeBlur(
        context: Context,
        url: String,
        targetSize: Int = 96,
        radius: Int = 16,
        passes: Int = 4,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cached = blurCache.get(url)
        if (cached != null && paletteCache.get(url) != null) return@withContext cached

        try {
            val req = ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            val result = context.imageLoader.execute(req)
            val bitmap = result.image?.toBitmap() ?: return@withContext cached
            if (paletteCache.get(url) == null) {
                paletteCache.put(url, extractPalette(bitmap))
            }
            val blurred = cached ?: process(bitmap, targetSize, radius, passes).also {
                blurCache.put(url, it)
            }
            blurred
        } catch (_: Exception) {
            cached
        }
    }

    private fun extractPalette(bitmap: Bitmap): CoverPalette {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val dominant = palette.dominantSwatch?.rgb
        val vibrant = palette.vibrantSwatch?.rgb
        val lightVibrant = palette.lightVibrantSwatch?.rgb
        val darkVibrant = palette.darkVibrantSwatch?.rgb
        val muted = palette.mutedSwatch?.rgb
        val darkMuted = palette.darkMutedSwatch?.rgb
        val lightMuted = palette.lightMutedSwatch?.rgb

        val primaryRgb = vibrant ?: dominant ?: lightVibrant ?: muted ?: 0xFF4A535C.toInt()
        val secondaryRgb = listOfNotNull(darkVibrant, muted, lightVibrant, dominant)
            .firstOrNull { it != primaryRgb }
            ?: ColorUtils.blendARGB(primaryRgb, android.graphics.Color.BLACK, 0.30f)
        val tertiaryRgb = listOfNotNull(lightVibrant, lightMuted, muted, darkMuted)
            .firstOrNull { it != primaryRgb && it != secondaryRgb }
            ?: ColorUtils.blendARGB(primaryRgb, android.graphics.Color.WHITE, 0.16f)
        val deepBase = darkMuted ?: darkVibrant ?: dominant ?: primaryRgb
        val deepRgb = ColorUtils.blendARGB(deepBase, android.graphics.Color.BLACK, 0.62f)

        // Boost vibrancy gently while keeping luminance safe under white text
        fun tuneColor(rgb: Int, minSat: Float, maxLight: Float, minLight: Float): Color {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(rgb, hsl)
            if (hsl[1] > 0.06f) {
                hsl[1] = hsl[1].coerceAtLeast(minSat).coerceAtMost(0.88f)
            }
            hsl[2] = hsl[2].coerceIn(minLight, maxLight)
            return Color(ColorUtils.HSLToColor(hsl))
        }

        return CoverPalette(
            primary = tuneColor(primaryRgb, minSat = 0.38f, maxLight = 0.56f, minLight = 0.24f),
            secondary = tuneColor(secondaryRgb, minSat = 0.30f, maxLight = 0.48f, minLight = 0.18f),
            tertiary = tuneColor(tertiaryRgb, minSat = 0.34f, maxLight = 0.54f, minLight = 0.22f),
            deep = tuneColor(deepRgb, minSat = 0.22f, maxLight = 0.16f, minLight = 0.06f),
        )
    }

    fun process(src: Bitmap, targetSize: Int = 96, radius: Int = 16, passes: Int = 4): Bitmap {
        val w = if (src.width >= src.height) targetSize else (targetSize * src.width / max(1, src.height))
        val h = if (src.height >= src.width) targetSize else (targetSize * src.height / max(1, src.width))
        val scaled = Bitmap.createScaledBitmap(src, max(16, w), max(16, h), true)
        val sw = scaled.width
        val sh = scaled.height

        val pix = IntArray(sw * sh)
        scaled.getPixels(pix, 0, sw, 0, 0, sw, sh)

        val out = IntArray(sw * sh)
        var current = pix
        var buffer = out

        repeat(passes) {
            boxBlurH(current, buffer, sw, sh, radius)
            boxBlurV(buffer, current, sw, sh, radius)
        }

        val result = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        result.setPixels(current, 0, sw, 0, 0, sw, sh)
        return result
    }

    private fun boxBlurH(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -r..r) {
                val clampedX = i.coerceIn(0, w - 1)
                val c = src[rowOffset + clampedX]
                aSum += (c ushr 24) and 0xFF
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }

            for (x in 0 until w) {
                dst[rowOffset + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val xRemove = (x - r).coerceIn(0, w - 1)
                val xAdd = (x + r + 1).coerceIn(0, w - 1)
                val cRemove = src[rowOffset + xRemove]
                val cAdd = src[rowOffset + xAdd]

                aSum += ((cAdd ushr 24) and 0xFF) - ((cRemove ushr 24) and 0xFF)
                rSum += ((cAdd ushr 16) and 0xFF) - ((cRemove ushr 16) and 0xFF)
                gSum += ((cAdd ushr 8) and 0xFF) - ((cRemove ushr 8) and 0xFF)
                bSum += (cAdd and 0xFF) - (cRemove and 0xFF)
            }
        }
    }

    private fun boxBlurV(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (x in 0 until w) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -r..r) {
                val clampedY = i.coerceIn(0, h - 1)
                val c = src[clampedY * w + x]
                aSum += (c ushr 24) and 0xFF
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }

            for (y in 0 until h) {
                dst[y * w + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val yRemove = (y - r).coerceIn(0, h - 1)
                val yAdd = (y + r + 1).coerceIn(0, h - 1)
                val cRemove = src[yRemove * w + x]
                val cAdd = src[yAdd * w + x]

                aSum += ((cAdd ushr 24) and 0xFF) - ((cRemove ushr 24) and 0xFF)
                rSum += ((cAdd ushr 16) and 0xFF) - ((cRemove ushr 16) and 0xFF)
                gSum += ((cAdd ushr 8) and 0xFF) - ((cRemove ushr 8) and 0xFF)
                bSum += (cAdd and 0xFF) - (cRemove and 0xFF)
            }
        }
    }
}
