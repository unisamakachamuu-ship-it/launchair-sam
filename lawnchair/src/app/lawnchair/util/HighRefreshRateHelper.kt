package app.lawnchair.util

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.View
import android.view.Window
import android.view.WindowManager

/**
 * Optimizes launcher windows, views, and floating overlays for 120Hz+ LTPO/high-refresh displays
 * while letting the system scale down cleanly when idle.
 */
object HighRefreshRateHelper {
    private const val TAG = "HighRefreshRateHelper"

    @JvmStatic
    fun apply120HzWindow(window: Window?, context: Context) {
        if (window == null) return
        val params = window.attributes ?: return
        if (apply120HzLayoutParams(params, context)) {
            window.attributes = params
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                Window::class.java
                    .getMethod("setFrameRateBoostOnTouchEnabled", Boolean::class.javaPrimitiveType)
                    .invoke(window, true)
            }
        }
        apply120HzView(window.decorView)
    }

    @JvmStatic
    fun apply120HzLayoutParams(params: WindowManager.LayoutParams, context: Context): Boolean {
        val isPowerSave = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        if (isPowerSave) {
            var changed = false
            if (params.preferredDisplayModeId != 0) {
                params.preferredDisplayModeId = 0
                changed = true
            }
            if (params.preferredRefreshRate != 0f) {
                params.preferredRefreshRate = 0f
                changed = true
            }
            return changed
        }

        val display = resolveDisplay(context) ?: return false
        val currentMode = display.mode
        val supportedModes = display.supportedModes

        // Pick the highest refresh rate matching the current physical resolution so resolution
        // stays crisp (e.g. QHD+ or FHD+ on Galaxy S24 Ultra) while locking max 120Hz capability.
        val bestMode = supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: supportedModes.maxByOrNull { it.refreshRate }
            ?: currentMode

        val targetRate = if (bestMode.refreshRate >= 60f) bestMode.refreshRate else 120f

        var changed = false
        if (params.preferredDisplayModeId != bestMode.modeId) {
            params.preferredDisplayModeId = bestMode.modeId
            changed = true
        }
        if (params.preferredRefreshRate != targetRate) {
            params.preferredRefreshRate = targetRate
            changed = true
        }
        return changed
    }

    @JvmStatic
    fun apply120HzView(view: View?) {
        if (view == null) return
        val isPowerSave = view.context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching {
                val fieldName = if (isPowerSave) {
                    "REQUESTED_FRAME_RATE_CATEGORY_DEFAULT"
                } else {
                    "REQUESTED_FRAME_RATE_CATEGORY_HIGH"
                }
                val categoryValue = View::class.java
                    .getField(fieldName)
                    .getFloat(null)
                View::class.java
                    .getMethod("setRequestedFrameRate", Float::class.javaPrimitiveType)
                    .invoke(view, categoryValue)
            }.onFailure {
                Log.w(TAG, "Unable to set frame rate category on view", it)
            }
        }
    }

    private fun resolveDisplay(context: Context): Display? {
        val displayFromContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull()
        } else {
            null
        }
        if (displayFromContext != null) return displayFromContext
        return context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
    }
}
