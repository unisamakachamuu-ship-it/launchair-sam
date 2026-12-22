package app.lawnchair.dynamicisland

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import app.lawnchair.theme.color.tokens.ColorTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts vibrant/dominant colors from active media artwork via AndroidX Palette
 * and resolves Material 3 Expressive surface/accent/text tokens with guaranteed contrast.
 */
object DynamicColorEngine {

    private data class CachedArtColors(
        val vibrant: Int,
        val dominant: Int,
        val darkSurface: Int,
        val lightVibrant: Int,
    )

    private val paletteCache = LruCache<String, CachedArtColors>(16)

    suspend fun extractArtworkColors(
        cacheKey: String,
        artwork: Bitmap?,
    ): Pair<Int, Int>? {
        if (artwork == null || artwork.isRecycled) return null
        paletteCache.get(cacheKey)?.let { cached ->
            return cached.darkSurface to cached.vibrant
        }

        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val palette = Palette.from(artwork)
                    .maximumColorCount(16)
                    .resizeBitmapArea(96 * 96)
                    .generate()

                val vibrant = palette.vibrantSwatch?.rgb
                    ?: palette.lightVibrantSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: 0xFF7DD3FC.toInt()

                val dominant = palette.darkVibrantSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: 0xFF14161A.toInt()

                val darkSurface = darkenForIslandSurface(dominant)
                val lightVibrant = palette.lightVibrantSwatch?.rgb
                    ?: lightenIfTooDark(vibrant)

                CachedArtColors(
                    vibrant = vibrant,
                    dominant = dominant,
                    darkSurface = darkSurface,
                    lightVibrant = lightVibrant,
                )
            }.getOrNull()
        } ?: return null

        paletteCache.put(cacheKey, extracted)
        return extracted.darkSurface to extracted.lightVibrant
    }

    fun resolvePalette(
        context: Context,
        style: DynamicIslandStyle,
        colorMode: DynamicIslandColorMode,
        customAccentColor: Int,
        dynamicMediaEnabled: Boolean,
        mediaSurfaceTint: Int?,
        mediaVibrantAccent: Int?,
        opacity: Float,
    ): DynamicIslandPalette {
        val m3Surface = ColorTokens.ColorBackgroundFloating.resolveColor(context)
        val m3SurfaceContainer = ColorUtils.blendARGB(m3Surface, Color.BLACK, 0.25f)
        val m3Primary = ColorTokens.ColorAccent.resolveColor(context)

        val useMediaArt = dynamicMediaEnabled && mediaSurfaceTint != null && mediaVibrantAccent != null

        val baseContainer = when {
            style == DynamicIslandStyle.SOLID_AMOLED && !useMediaArt && colorMode == DynamicIslandColorMode.PITCH_BLACK ->
                Color.BLACK

            useMediaArt && colorMode == DynamicIslandColorMode.PITCH_BLACK ->
                ColorUtils.blendARGB(Color.BLACK, mediaSurfaceTint!!, 0.42f)

            useMediaArt ->
                ColorUtils.blendARGB(m3SurfaceContainer, mediaSurfaceTint!!, 0.65f)

            colorMode == DynamicIslandColorMode.PITCH_BLACK ->
                Color.BLACK

            colorMode == DynamicIslandColorMode.MATERIAL_YOU ->
                m3SurfaceContainer

            colorMode == DynamicIslandColorMode.FROSTED_GLASS ->
                ColorUtils.blendARGB(Color.rgb(22, 24, 29), m3Primary, 0.16f)

            colorMode == DynamicIslandColorMode.CUSTOM_ACCENT ->
                ColorUtils.blendARGB(Color.rgb(16, 17, 22), customAccentColor, 0.28f)

            else -> Color.BLACK
        }

        val effectiveAlpha = when {
            style == DynamicIslandStyle.FROSTED_GLASS || colorMode == DynamicIslandColorMode.FROSTED_GLASS ->
                (opacity.coerceIn(0.35f, 1f) * 0.82f)
            else -> opacity.coerceIn(0.45f, 1f)
        }

        val containerWithAlpha = ColorUtils.setAlphaComponent(
            baseContainer,
            (effectiveAlpha * 255f).toInt().coerceIn(80, 255),
        )

        val rawAccent = when {
            useMediaArt -> mediaVibrantAccent!!
            colorMode == DynamicIslandColorMode.CUSTOM_ACCENT -> customAccentColor
            else -> m3Primary
        }

        val accent = ensureVibrantReadability(rawAccent, baseContainer)
        val border = when (style) {
            DynamicIslandStyle.OUTLINE_GLOW -> ColorUtils.setAlphaComponent(accent, 0xCC)
            DynamicIslandStyle.FROSTED_GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 0x3D)
            DynamicIslandStyle.TONAL_M3 -> ColorUtils.setAlphaComponent(accent, 0x55)
            DynamicIslandStyle.SOLID_AMOLED ->
                if (useMediaArt) {
                    ColorUtils.setAlphaComponent(accent, 0x66)
                } else {
                    ColorUtils.setAlphaComponent(Color.WHITE, 0x22)
                }
        }

        val onContainer = chooseHighContrastOnColor(baseContainer)
        val onContainerMuted = ColorUtils.setAlphaComponent(onContainer, 0xB8)

        return DynamicIslandPalette(
            containerColor = containerWithAlpha,
            accentColor = accent,
            visualizerColor = accent,
            borderColor = border,
            onContainerColor = onContainer,
            onContainerMutedColor = onContainerMuted,
            isFromMediaArt = useMediaArt,
        )
    }

    @ColorInt
    private fun darkenForIslandSurface(@ColorInt color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = (hsl[1] * 0.85f).coerceIn(0.15f, 0.72f)
        hsl[2] = hsl[2].coerceIn(0.08f, 0.22f)
        return ColorUtils.HSLToColor(hsl)
    }

    @ColorInt
    private fun lightenIfTooDark(@ColorInt color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        if (hsl[2] < 0.56f) {
            hsl[2] = 0.66f
        }
        hsl[1] = hsl[1].coerceAtLeast(0.45f)
        return ColorUtils.HSLToColor(hsl)
    }

    @ColorInt
    private fun ensureVibrantReadability(@ColorInt accent: Int, @ColorInt surface: Int): Int {
        val opaqueSurface = ColorUtils.setAlphaComponent(surface, 255)
        if (ColorUtils.calculateContrast(accent, opaqueSurface) >= 3.2) {
            return accent
        }
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(accent, hsl)
        val surfaceLum = ColorUtils.calculateLuminance(opaqueSurface)
        while (ColorUtils.calculateContrast(ColorUtils.HSLToColor(hsl), opaqueSurface) < 3.6) {
            if (surfaceLum < 0.5) {
                if (hsl[2] >= 0.92f) break
                hsl[2] = (hsl[2] + 0.06f).coerceAtMost(0.95f)
            } else {
                if (hsl[2] <= 0.12f) break
                hsl[2] = (hsl[2] - 0.06f).coerceAtLeast(0.1f)
            }
        }
        return ColorUtils.HSLToColor(hsl)
    }

    @ColorInt
    private fun chooseHighContrastOnColor(@ColorInt background: Int): Int {
        val opaque = ColorUtils.setAlphaComponent(background, 255)
        val whiteContrast = ColorUtils.calculateContrast(Color.WHITE, opaque)
        val blackContrast = ColorUtils.calculateContrast(Color.BLACK, opaque)
        return if (whiteContrast >= blackContrast) Color.WHITE else Color.rgb(18, 19, 22)
    }
}
