package app.lawnchair.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager as AndroidNotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.DynamicIsland
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.util.HighRefreshRateHelper
import com.android.launcher3.R
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DynamicIslandService :
    Service(),
    LifecycleOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var controller: DynamicIslandController

    private var rootContainer: FrameLayout? = null
    private var wmParams: WindowManager.LayoutParams? = null
    private var lastAppliedLayoutKey: String? = null
    private var wasExpanded: Boolean = false
    private var collapseResizeJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        windowManager = getSystemService(WindowManager::class.java)
        controller = DynamicIslandController.getInstance(this)

        startForegroundCompact()

        if (Settings.canDrawOverlays(this)) {
            attachOverlay()
            observeStateForWindowBounds()
        } else {
            Log.w(TAG, "Overlay permission missing; waiting before attaching Dynamic Island")
            stopSelf()
            return
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rootContainer == null) {
            attachOverlay()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        controller.updateCutoutMetrics(CutoutCalibrator.inspectCutout(this, rootContainer))
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        detachOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompact() {
        val nm = getSystemService(AndroidNotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.dynamic_island_label),
            AndroidNotificationManager.IMPORTANCE_MIN,
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)

        val settingsPendingIntent = PendingIntent.getActivity(
            this,
            0,
            PreferenceActivity.createIntent(this, DynamicIsland),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dynamic_island)
            .setContentTitle(getString(R.string.dynamic_island_label))
            .setContentText(getString(R.string.dynamic_island_service_running))
            .setOngoing(true)
            .setContentIntent(settingsPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlay() {
        if (rootContainer != null) return

        val container = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.action == MotionEvent.ACTION_OUTSIDE && controller.uiState.value.isExpanded) {
                    controller.setExpanded(false, this)
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@DynamicIslandService)
            setViewTreeSavedStateRegistryOwner(this@DynamicIslandService)
            setOnApplyWindowInsetsListener { v, insets ->
                controller.updateCutoutMetrics(CutoutCalibrator.inspectCutout(this@DynamicIslandService, v))
                insets
            }
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            HighRefreshRateHelper.apply120HzView(this)
            setContent {
                LawnchairTheme {
                    val uiState by controller.uiState.collectAsStateWithLifecycle()
                    val palette by controller.resolvedPalette.collectAsStateWithLifecycle()
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        DynamicIslandOverlayRoot(
                            uiState = uiState,
                            palette = palette,
                            onSingleTap = { item -> controller.handleSingleTap(item, this@apply) },
                            onLongPress = { item -> controller.handleLongPress(item, this@apply) },
                            onExpand = { controller.setExpanded(true, this@apply) },
                            onCollapse = { controller.setExpanded(false, this@apply) },
                            onHorizontalSwipe = { dir -> controller.handleHorizontalSwipe(dir, this@apply) },
                            onPlayPause = { controller.mediaCollector.togglePlayPause(it) },
                            onNext = { controller.mediaCollector.skipNext(it) },
                            onPrevious = { controller.mediaCollector.skipPrevious(it) },
                            onSeek = { media, pos -> controller.mediaCollector.seekTo(media, pos) },
                            onOpenApp = { controller.openItemApp(it) },
                            onDismiss = { controller.dismissItem(it) },
                            onRefreshWeather = { controller.weatherCollector.refreshWeather(force = true) },
                            onSecondaryTap = { controller.handleHorizontalSwipe(1, this@apply) },
                            onUserInteraction = { controller.resetAutoCollapseTimer() },
                        )
                    }
                }
            }
        }
        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val initialState = controller.uiState.value
        val params = createLayoutParams(initialState)

        runCatching {
            windowManager.addView(container, params)
            rootContainer = container
            wmParams = params
            controller.updateCutoutMetrics(CutoutCalibrator.inspectCutout(this, container))
        }.onFailure {
            Log.e(TAG, "Failed to attach Dynamic Island overlay", it)
            stopSelf()
        }
    }

    private fun detachOverlay() {
        val view = rootContainer ?: return
        rootContainer = null
        wmParams = null
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun observeStateForWindowBounds() {
        serviceScope.launch {
            controller.uiState.collect { state ->
                updateOverlayLayoutIfNeeded(state)
            }
        }
    }

    private fun createLayoutParams(state: DynamicIslandUiState): WindowManager.LayoutParams {
        val dims = state.dimensions
        val density = resources.displayMetrics.density
        val bounds = computeWindowBoundsPx(state, density)

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        return WindowManager.LayoutParams(
            bounds.width,
            bounds.height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = (dims.offsetX * density).roundToInt()
            y = (dims.offsetY * density).roundToInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            HighRefreshRateHelper.apply120HzLayoutParams(this, this@DynamicIslandService)
        }
    }

    private fun updateOverlayLayoutIfNeeded(state: DynamicIslandUiState) {
        val container = rootContainer ?: return
        val params = wmParams ?: return
        val density = resources.displayMetrics.density
        val bounds = computeWindowBoundsPx(state, density)
        val targetX = (state.dimensions.offsetX * density).roundToInt()
        val targetY = (state.dimensions.offsetY * density).roundToInt()
        val shouldShow = state.isEnabled && !state.isHiddenByFullscreenOrLandscape && state.primaryItem != null

        val key = "$shouldShow:${bounds.width}x${bounds.height}:$targetX:$targetY"
        if (key == lastAppliedLayoutKey) return

        val isCollapsing = wasExpanded && !state.isExpanded && shouldShow
        wasExpanded = state.isExpanded

        if (isCollapsing) {
            collapseResizeJob?.cancel()
            collapseResizeJob = serviceScope.launch {
                // Keep window bounds expanded until the 120Hz spring collapse animation settles
                delay(340L)
                applyWindowLayout(container, params, shouldShow, bounds, targetX, targetY, key)
            }
        } else {
            collapseResizeJob?.cancel()
            applyWindowLayout(container, params, shouldShow, bounds, targetX, targetY, key)
        }
    }

    private fun applyWindowLayout(
        container: FrameLayout,
        params: WindowManager.LayoutParams,
        shouldShow: Boolean,
        bounds: WindowSizePx,
        targetX: Int,
        targetY: Int,
        key: String,
    ) {
        lastAppliedLayoutKey = key
        container.visibility = if (shouldShow) View.VISIBLE else View.GONE
        params.width = bounds.width
        params.height = bounds.height
        params.x = targetX
        params.y = targetY
        HighRefreshRateHelper.apply120HzLayoutParams(params, this)
        runCatching { windowManager.updateViewLayout(container, params) }
    }

    private fun computeWindowBoundsPx(state: DynamicIslandUiState, density: Float): WindowSizePx {
        val dims = state.dimensions
        val hasSplit = !state.isExpanded && state.secondaryItem != null
        val contentWidthDp = when {
            state.isExpanded -> dims.expandedWidth + 24f
            hasSplit -> dims.compactWidth + 84f
            else -> dims.compactWidth + 24f
        }
        val contentHeightDp = when {
            state.isExpanded -> dims.expandedHeight + 36f
            else -> dims.compactHeight + 24f
        }
        return WindowSizePx(
            width = (contentWidthDp * density).roundToInt().coerceAtLeast(1),
            height = (contentHeightDp * density).roundToInt().coerceAtLeast(1),
        )
    }

    private data class WindowSizePx(val width: Int, val height: Int)

    companion object {
        private const val TAG = "DynamicIslandService"
        private const val CHANNEL_ID = "dynamic_island_overlay"
        private const val NOTIFICATION_ID = 49201

        fun syncServiceState(context: Context, shouldRun: Boolean) {
            val intent = Intent(context, DynamicIslandService::class.java)
            if (shouldRun && Settings.canDrawOverlays(context)) {
                runCatching {
                    context.startForegroundService(intent)
                }.onFailure {
                    Log.w(TAG, "Unable to start DynamicIslandService", it)
                }
            } else {
                runCatching { context.stopService(intent) }
            }
        }
    }
}
