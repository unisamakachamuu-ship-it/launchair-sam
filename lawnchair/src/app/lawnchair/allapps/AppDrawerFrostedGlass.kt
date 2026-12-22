package app.lawnchair.allapps

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.theme.UiColorMode
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.Themes
import kotlin.math.roundToInt

/**
 * Pixel 11-inspired frosted glass styling and blur helpers for the App Drawer.
 */
object AppDrawerFrostedGlass {

    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    @JvmStatic
    fun isFrostedGlassEnabled(context: Context): Boolean {
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.appDrawerFrostedGlass.firstCached()
    }

    @JvmStatic
    fun getBlurRadiusMultiplier(context: Context): Float {
        val prefs2 = PreferenceManager2.getInstance(context)
        val intensity = prefs2.appDrawerFrostedBlurIntensity.firstCached().coerceIn(0.2f, 1.0f)
        // Maps 20%..100% intensity to 0.8x..2.2x of enhanced blur radius (24dp..66dp)
        return 0.45f + intensity * 1.75f
    }

    @JvmStatic
    fun resolveFrostedBackgroundColor(context: Context, defaultColor: Int): Int {
        val prefs = PreferenceManager.getInstance(context)
        val prefs2 = PreferenceManager2.getInstance(context)
        val colorOption: ColorOption = prefs2.appDrawerBackgroundColor.firstCached()
        val isDark = isDarkTheme(context)

        val baseColor = when (colorOption) {
            is ColorOption.Default -> ColorTokens.FrostedAllAppsPanelColor.resolveColor(context)
            else -> {
                val selected = if (isDark) {
                    colorOption.colorPreferenceEntry.darkColor.invoke(context)
                } else {
                    colorOption.colorPreferenceEntry.lightColor.invoke(context)
                }
                if (selected != 0) selected else defaultColor
            }
        }

        // Keep glass translucent so hardware wallpaper + workspace blur shines through
        val userOpacity = prefs.drawerOpacity.get().coerceIn(0f, 1f)
        val frostedAlpha = (0.16f + userOpacity * 0.62f).coerceIn(0.16f, 0.78f)
        return ColorUtils.setAlphaComponent(baseColor, (frostedAlpha * 255f).roundToInt())
    }

    @JvmStatic
    fun getFrostedScrimColor(context: Context): Int {
        val isDark = isDarkTheme(context)
        val scrimTint = if (isDark) Color.BLACK else Color.WHITE
        // Always semi-transparent so ScrimView.isFullyOpaque() stays false and blur stays active
        val alpha = if (isDark) 0x3D else 0x24
        return ColorUtils.setAlphaComponent(scrimTint, alpha)
    }

    @JvmStatic
    fun drawFrostedGlassOverlay(
        context: Context,
        canvas: Canvas,
        sheetPath: Path,
        sheetBounds: RectF,
        sheetAlpha: Float,
    ) {
        if (sheetBounds.width() <= 0f || sheetBounds.height() <= 0f || sheetAlpha <= 0.01f) {
            return
        }

        val isDark = isDarkTheme(context)
        val accentTone = ColorTokens.ColorAccent.resolveColor(context)
        val highlightTint = ColorUtils.blendARGB(Color.WHITE, accentTone, if (isDark) 0.25f else 0.12f)

        // 1. Subtle vertical glass frost sheen inside the rounded sheet
        val topSheenAlpha = ((if (isDark) 0.11f else 0.24f) * sheetAlpha * 255f).roundToInt().coerceIn(0, 255)
        val bottomSheenAlpha = ((if (isDark) 0.02f else 0.05f) * sheetAlpha * 255f).roundToInt().coerceIn(0, 255)
        sheenPaint.shader = LinearGradient(
            0f,
            sheetBounds.top,
            0f,
            sheetBounds.bottom,
            ColorUtils.setAlphaComponent(highlightTint, topSheenAlpha),
            ColorUtils.setAlphaComponent(highlightTint, bottomSheenAlpha),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(sheetPath, sheenPaint)

        // 2. Crisp 1dp specular glass rim along the rounded top edge & fading down the sides
        val strokeWidth = Utilities.dpToPx(1.1f, context).toFloat().coerceAtLeast(1f)
        val rimTopAlpha = ((if (isDark) 0.30f else 0.58f) * sheetAlpha * 255f).roundToInt().coerceIn(0, 255)
        val rimMidAlpha = ((if (isDark) 0.09f else 0.18f) * sheetAlpha * 255f).roundToInt().coerceIn(0, 255)
        val rimFadeHeight = (sheetBounds.top + sheetBounds.height() * 0.35f).coerceAtLeast(sheetBounds.top + 1f)

        rimPaint.strokeWidth = strokeWidth
        rimPaint.shader = LinearGradient(
            0f,
            sheetBounds.top,
            0f,
            rimFadeHeight,
            intArrayOf(
                ColorUtils.setAlphaComponent(highlightTint, rimTopAlpha),
                ColorUtils.setAlphaComponent(highlightTint, rimMidAlpha),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP,
        )

        val saveCount = canvas.save()
        canvas.clipPath(sheetPath)
        canvas.drawPath(sheetPath, rimPaint)
        canvas.restoreToCount(saveCount)
    }

    private fun isDarkTheme(context: Context): Boolean {
        return UiColorMode(Themes.getAttrInteger(context, R.attr.uiColorMode)).isDarkTheme
    }
}
