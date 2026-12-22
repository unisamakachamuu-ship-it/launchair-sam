package app.lawnchair.dynamicisland

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import app.lawnchair.LawnchairApp
import kotlin.math.abs

/**
 * Detects physical camera cutouts via DisplayCutout / WindowInsets and applies
 * Samsung Galaxy S24 Ultra calibrated defaults as well as universal Android phone alignment.
 */
object CutoutCalibrator {

    fun isGalaxyS24Ultra(): Boolean {
        val model = Build.MODEL.orEmpty().uppercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        return (brand == "samsung" && model.startsWith("SM-S928")) || device == "e3q"
    }

    fun inspectCutout(context: Context, anchorView: View? = null): CutoutMetricsDp {
        val dm = context.resources.displayMetrics
        val density = dm.density.coerceAtLeast(1f)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var cutout: DisplayCutout? = null
        var screenWidthPx = dm.widthPixels
        var isFullscreen = false

        // Prefer attached overlay view's rootWindowInsets for accurate live cutout & fullscreen state
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && anchorView != null) {
            val rootInsets = anchorView.rootWindowInsets
            if (rootInsets != null) {
                cutout = rootInsets.displayCutout
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Only treat status bar invisibility as fullscreen when another app (not our launcher) is foregrounded,
                    // because the launcher itself hides the status bar when Dynamic Island is active.
                    val isLauncherVisible = LawnchairApp.launcher?.hasWindowFocus() == true
                    isFullscreen = !isLauncherVisible && !rootInsets.isVisible(WindowInsets.Type.statusBars())
                }
            }
        }

        if (cutout == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(WindowManager::class.java)
            val metrics = wm?.currentWindowMetrics
            if (metrics != null) {
                screenWidthPx = metrics.bounds.width().coerceAtLeast(1)
                cutout = metrics.windowInsets.displayCutout
            }
        }

        val topCenterRect = findTopCenterPunchHole(cutout, screenWidthPx)
        if (topCenterRect != null) {
            val screenCenterX = screenWidthPx / 2f
            val holeCenterX = (topCenterRect.left + topCenterRect.right) / 2f
            return CutoutMetricsDp(
                hasTopCenterCutout = true,
                cutoutCenterXOffsetDp = (holeCenterX - screenCenterX) / density,
                cutoutTopDp = topCenterRect.top / density,
                cutoutWidthDp = topCenterRect.width() / density,
                cutoutHeightDp = topCenterRect.height() / density,
                isLandscape = isLandscape,
                isFullscreenImmersive = isFullscreen,
            )
        }

        // Check if device has an off-center punch hole (e.g. top-left/top-right) so we still align cleanly
        val anyTopCutout = findAnyTopCutout(cutout)
        if (anyTopCutout != null && !isLandscape) {
            return CutoutMetricsDp(
                hasTopCenterCutout = false,
                cutoutCenterXOffsetDp = 0f,
                cutoutTopDp = anyTopCutout.top / density,
                cutoutWidthDp = 0f,
                cutoutHeightDp = anyTopCutout.height() / density,
                isLandscape = false,
                isFullscreenImmersive = isFullscreen,
            )
        }

        // Fallback calibrated metrics for Galaxy S24 Ultra when queried from a non-window context
        return if (isGalaxyS24Ultra() && !isLandscape) {
            CutoutMetricsDp(
                hasTopCenterCutout = true,
                cutoutCenterXOffsetDp = 0f,
                cutoutTopDp = 11f,
                cutoutWidthDp = 24f,
                cutoutHeightDp = 24f,
                isLandscape = false,
                isFullscreenImmersive = isFullscreen,
            )
        } else {
            CutoutMetricsDp(
                hasTopCenterCutout = false,
                cutoutCenterXOffsetDp = 0f,
                cutoutTopDp = 10f,
                cutoutWidthDp = 0f,
                cutoutHeightDp = 0f,
                isLandscape = isLandscape,
                isFullscreenImmersive = isFullscreen,
            )
        }
    }

    private fun findTopCenterPunchHole(cutout: DisplayCutout?, screenWidthPx: Int): Rect? {
        if (cutout == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val screenCenter = screenWidthPx / 2f
        return cutout.boundingRects
            .filter { rect ->
                rect.width() > 0 &&
                    rect.height() > 0 &&
                    rect.top <= 180 &&
                    abs((rect.left + rect.right) / 2f - screenCenter) < screenWidthPx * 0.16f
            }
            .minByOrNull { abs((it.left + it.right) / 2f - screenCenter) }
    }

    private fun findAnyTopCutout(cutout: DisplayCutout?): Rect? {
        if (cutout == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return cutout.boundingRects.firstOrNull { rect ->
            rect.width() > 0 && rect.height() > 0 && rect.top <= 180
        }
    }

    /**
     * Resolves effective dimensions for the current preset and detected cutout so the
     * compact pill wraps cleanly around the S24 Ultra punch-hole camera lens or centers
     * cleanly on any Android phone.
     */
    fun resolveEffectiveDimensions(
        base: DynamicIslandDimensions,
        preset: DynamicIslandPositionPreset,
        autoDetectCutout: Boolean,
        cutoutMetrics: CutoutMetricsDp?,
    ): DynamicIslandDimensions {
        val presetDims = when (preset) {
            DynamicIslandPositionPreset.S24_ULTRA_DEFAULT -> DynamicIslandDimensions.S24_ULTRA_DEFAULT
            DynamicIslandPositionPreset.CENTERED_PILL -> DynamicIslandDimensions.CENTERED_PILL
            DynamicIslandPositionPreset.BELOW_CUTOUT -> DynamicIslandDimensions.BELOW_CUTOUT
            DynamicIslandPositionPreset.CUSTOM -> base
        }

        if (!autoDetectCutout || cutoutMetrics == null || cutoutMetrics.isLandscape) {
            return presetDims
        }

        if (preset == DynamicIslandPositionPreset.CUSTOM) {
            return presetDims
        }

        if (preset == DynamicIslandPositionPreset.BELOW_CUTOUT) {
            val cutoutBottom = if (cutoutMetrics.cutoutHeightDp > 0f) {
                cutoutMetrics.cutoutTopDp + cutoutMetrics.cutoutHeightDp + 6f
            } else {
                presetDims.offsetY
            }
            return presetDims.copy(offsetY = maxOf(presetDims.offsetY, cutoutBottom))
        }

        if (!cutoutMetrics.hasTopCenterCutout) {
            // Phone without a top-center cutout (e.g. corner hole or bezel): align neatly to top status area
            val targetH = presetDims.compactHeight
            val centerY = if (cutoutMetrics.cutoutHeightDp > 0f) {
                cutoutMetrics.cutoutTopDp + cutoutMetrics.cutoutHeightDp / 2f
            } else {
                presetDims.offsetY + targetH / 2f
            }
            return presetDims.copy(offsetY = (centerY - targetH / 2f).coerceAtLeast(6f))
        }

        // Wrap pill around the detected top-center punch hole (Galaxy S24 Ultra & similar devices)
        val targetCompactHeight = maxOf(presetDims.compactHeight, cutoutMetrics.cutoutHeightDp + 10f)
        val cutoutCenterY = cutoutMetrics.cutoutTopDp + cutoutMetrics.cutoutHeightDp / 2f
        val alignedOffsetY = (cutoutCenterY - targetCompactHeight / 2f).coerceAtLeast(2f)
        val alignedCompactWidth = maxOf(presetDims.compactWidth, cutoutMetrics.cutoutWidthDp + 98f)

        return presetDims.copy(
            offsetX = presetDims.offsetX + cutoutMetrics.cutoutCenterXOffsetDp,
            offsetY = alignedOffsetY,
            compactWidth = alignedCompactWidth,
            compactHeight = targetCompactHeight,
        )
    }
}
