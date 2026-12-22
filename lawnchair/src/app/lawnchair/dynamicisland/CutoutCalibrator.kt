package app.lawnchair.dynamicisland

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.abs

/**
 * Detects physical camera cutouts via DisplayCutout / WindowInsets and applies
 * Samsung Galaxy S24 Ultra calibrated defaults and user fine-tuning.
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(WindowManager::class.java)
            val metrics = wm?.currentWindowMetrics
            if (metrics != null) {
                screenWidthPx = metrics.bounds.width().coerceAtLeast(1)
                val insets = metrics.windowInsets
                cutout = insets.displayCutout
                isFullscreen = !insets.isVisible(WindowInsets.Type.statusBars())
            }
        }

        if (cutout == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && anchorView != null) {
            val rootInsets = anchorView.rootWindowInsets
            cutout = rootInsets?.displayCutout
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && rootInsets != null) {
                isFullscreen = !rootInsets.isVisible(WindowInsets.Type.statusBars())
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

        // Fallback calibrated metrics for Galaxy S24 Ultra when queried from a non-window context
        return if (isGalaxyS24Ultra() && !isLandscape) {
            CutoutMetricsDp(
                hasTopCenterCutout = true,
                cutoutCenterXOffsetDp = 0f,
                cutoutTopDp = 12f,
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
        val rects = cutout.boundingRects
        return rects
            .filter { rect ->
                rect.width() > 0 &&
                    rect.height() > 0 &&
                    rect.top <= 160 &&
                    abs((rect.left + rect.right) / 2f - screenCenter) < screenWidthPx * 0.16f
            }
            .minByOrNull { abs((it.left + it.right) / 2f - screenCenter) }
    }

    /**
     * Resolves effective dimensions for the current preset and detected cutout so the
     * compact pill wraps cleanly around the S24 Ultra punch-hole camera lens.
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

        if (!autoDetectCutout || cutoutMetrics == null || !cutoutMetrics.hasTopCenterCutout || cutoutMetrics.isLandscape) {
            return presetDims
        }

        if (preset == DynamicIslandPositionPreset.BELOW_CUTOUT) {
            val safeBelowY = maxOf(
                presetDims.offsetY,
                cutoutMetrics.cutoutTopDp + cutoutMetrics.cutoutHeightDp + 6f,
            )
            return presetDims.copy(offsetY = safeBelowY)
        }

        if (preset == DynamicIslandPositionPreset.CUSTOM) {
            return presetDims
        }

        // Wrap pill around the detected top-center punch hole
        val targetCompactHeight = maxOf(presetDims.compactHeight, cutoutMetrics.cutoutHeightDp + 10f)
        val cutoutCenterY = cutoutMetrics.cutoutTopDp + cutoutMetrics.cutoutHeightDp / 2f
        val alignedOffsetY = (cutoutCenterY - targetCompactHeight / 2f).coerceAtLeast(2f)
        val alignedCompactWidth = maxOf(presetDims.compactWidth, cutoutMetrics.cutoutWidthDp + 96f)

        return presetDims.copy(
            offsetX = presetDims.offsetX + cutoutMetrics.cutoutCenterXOffsetDp,
            offsetY = alignedOffsetY,
            compactWidth = alignedCompactWidth,
            compactHeight = targetCompactHeight,
        )
    }
}
