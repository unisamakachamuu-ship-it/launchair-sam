package app.lawnchair.allapps

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.theme.UiColorMode
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import kotlin.math.roundToInt

/**
 * Pixel 11 / Android 17-inspired blurry matte background and blur helpers for the App Drawer.
 */
object AppDrawerFrostedGlass {

    private val matteTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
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
            is ColorOption.Default -> {
                val matteNeutral = ColorTokens.FrostedAllAppsPanelColor.resolveColor(context)
                val tonalAccent = ColorTokens.ColorAccent.resolveColor(context)
                // Soft, low-chroma matte wallpaper tone (no glossy brightness)
                ColorUtils.blendARGB(matteNeutral, tonalAccent, if (isDark) 0.08f else 0.06f)
            }

            else -> {
                val selected = if (isDark) {
                    colorOption.colorPreferenceEntry.darkColor.invoke(context)
                } else {
                    colorOption.colorPreferenceEntry.lightColor.invoke(context)
                }
                if (selected != 0) selected else defaultColor
            }
        }

        // Rich velvety matte translucency so deep blurred wallpaper shows smoothly underneath
        val userOpacity = prefs.drawerOpacity.get().coerceIn(0f, 1f)
        val matteAlpha = (0.38f + userOpacity * 0.46f).coerceIn(0.38f, 0.84f)
        return ColorUtils.setAlphaComponent(baseColor, (matteAlpha * 255f).roundToInt())
    }

    @JvmStatic
    fun getFrostedScrimColor(context: Context): Int {
        val isDark = isDarkTheme(context)
        val matteScrim = ColorTokens.FrostedAllAppsPanelColor.resolveColor(context)
        // Always semi-transparent so ScrimView.isFullyOpaque() stays false and blur stays active
        val alpha = if (isDark) 0x4D else 0x33
        return ColorUtils.setAlphaComponent(matteScrim, alpha)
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

        // Uniform matte diffusion wash (no glossy gradient sheen or specular glass rim)
        val isDark = isDarkTheme(context)
        val neutralMatte = if (isDark) Color.rgb(18, 18, 20) else Color.rgb(242, 243, 245)
        val diffusionAlpha = ((if (isDark) 0.14f else 0.12f) * sheetAlpha * 255f)
            .roundToInt()
            .coerceIn(0, 255)
        matteTintPaint.color = ColorUtils.setAlphaComponent(neutralMatte, diffusionAlpha)
        canvas.drawPath(sheetPath, matteTintPaint)
    }

    private fun isDarkTheme(context: Context): Boolean {
        return UiColorMode(Themes.getAttrInteger(context, R.attr.uiColorMode)).isDarkTheme
    }
}
