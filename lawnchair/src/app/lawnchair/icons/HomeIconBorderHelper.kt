package app.lawnchair.icons

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.ColorUtils
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.theme.UiColorMode
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.theme.color.MonetColorSchemeCompat
import app.lawnchair.theme.color.tokens.ColorTokens
import app.lawnchair.theme.toAndroidColor
import app.lawnchair.ui.theme.getSystemAccent
import app.lawnchair.wallpaper.WallpaperManagerCompat
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.Themes
import com.android.systemui.monet.Style
import kotlin.math.roundToInt

/**
 * Pixel 11-style round border renderer and wallpaper-tone color resolver for home screen icons.
 */
object HomeIconBorderHelper {

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val outerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val innerHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    @Volatile
    private var cachedWallpaperToneKey: Triple<Int, Style, Boolean>? = null

    @Volatile
    private var cachedWallpaperToneColor: Int = 0

    @JvmStatic
    fun isEnabled(context: Context): Boolean {
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.homeIconBorderEnabled.firstCached()
    }

    @JvmStatic
    fun getBorderWidthPx(context: Context): Float {
        val prefs2 = PreferenceManager2.getInstance(context)
        val widthDp = prefs2.homeIconBorderWidth.firstCached().coerceIn(1f, 4f)
        return Utilities.dpToPx(widthDp, context).toFloat().coerceAtLeast(1f)
    }

    @JvmStatic
    fun resolveBorderColor(context: Context): Int {
        val prefs2 = PreferenceManager2.getInstance(context)
        val colorOption: ColorOption = prefs2.homeIconBorderColor.firstCached()
        val isDark = UiColorMode(Themes.getAttrInteger(context, R.attr.uiColorMode)).isDarkTheme

        return when (colorOption) {
            is ColorOption.Default -> {
                ColorTokens.HomeIconBorderColor.resolveColor(context)
            }

            is ColorOption.WallpaperPrimary -> {
                val wallpaperPrimary = WallpaperManagerCompat.INSTANCE.get(context)
                    .wallpaperColors?.primaryColor
                if (wallpaperPrimary != null) {
                    resolveWallpaperTonalColor(
                        seedColor = wallpaperPrimary,
                        style = prefs2.colorStyle.firstCached().style,
                        isDark = isDark,
                    )
                } else {
                    ColorTokens.HomeIconBorderColor.resolveColor(context)
                }
            }

            is ColorOption.SystemAccent -> {
                context.getSystemAccent(isDark)
            }

            is ColorOption.CustomColor -> {
                colorOption.color
            }
        }
    }

    @JvmStatic
    fun drawRoundBorder(
        canvas: Canvas,
        iconBounds: Rect,
        borderColor: Int,
        strokeWidthPx: Float,
        iconAlpha: Int,
    ) {
        if (iconBounds.width() <= 0 || iconBounds.height() <= 0 || strokeWidthPx <= 0f || iconAlpha <= 0) {
            return
        }

        val cx = iconBounds.exactCenterX()
        val cy = iconBounds.exactCenterY()
        val iconRadius = minOf(iconBounds.width(), iconBounds.height()) / 2f
        val ringRadius = (iconRadius - strokeWidthPx * 0.35f).coerceAtLeast(1f)
        val alphaFactor = (iconAlpha / 255f).coerceIn(0f, 1f)

        // Subtle outer halo for crisp legibility over bright or busy wallpapers
        val shadowAlpha = (0x2E * alphaFactor).roundToInt().coerceIn(0, 255)
        outerShadowPaint.strokeWidth = strokeWidthPx + 1.5f
        outerShadowPaint.color = ColorUtils.setAlphaComponent(Color.BLACK, shadowAlpha)
        canvas.drawCircle(cx, cy, ringRadius, outerShadowPaint)

        // Main Pixel-style round border tinted with wallpaper tone or custom color
        val baseColorAlpha = Color.alpha(borderColor)
        val finalAlpha = (baseColorAlpha * alphaFactor).roundToInt().coerceIn(0, 255)
        borderPaint.strokeWidth = strokeWidthPx
        borderPaint.color = ColorUtils.setAlphaComponent(borderColor, finalAlpha)
        canvas.drawCircle(cx, cy, ringRadius, borderPaint)

        // Delicate inner specular highlight ring for a native glass-ring finish
        val highlightWidth = (strokeWidthPx * 0.28f).coerceIn(0.75f, 1.5f)
        val highlightAlpha = (0x45 * alphaFactor).roundToInt().coerceIn(0, 255)
        val innerRadius = (ringRadius - strokeWidthPx * 0.35f).coerceAtLeast(1f)
        innerHighlightPaint.strokeWidth = highlightWidth
        innerHighlightPaint.color = ColorUtils.setAlphaComponent(Color.WHITE, highlightAlpha)
        canvas.drawCircle(cx, cy, innerRadius, innerHighlightPaint)
    }

    private fun resolveWallpaperTonalColor(
        seedColor: Int,
        style: Style,
        isDark: Boolean,
    ): Int {
        val key = Triple(seedColor, style, isDark)
        if (cachedWallpaperToneKey == key && cachedWallpaperToneColor != 0) {
            return cachedWallpaperToneColor
        }
        val shade = if (isDark) 200 else 500
        val resolved = runCatching {
            MonetColorSchemeCompat(seedColor, style).accent1[shade]?.toAndroidColor()
        }.getOrNull() ?: seedColor
        cachedWallpaperToneColor = resolved
        cachedWallpaperToneKey = key
        return resolved
    }
}
