package app.lawnchair.dynamicisland

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.PowerManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.content.ContextCompat
import app.lawnchair.LawnchairAccessibilityService
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.firstCached
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.util.DaggerSingletonObject
import com.android.launcher3.util.MSDLPlayerWrapper
import com.android.launcher3.util.SafeCloseable
import com.google.android.msdl.data.model.MSDLToken
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@LauncherAppSingleton
class DynamicIslandController @Inject constructor(
    @ApplicationContext private val context: Context,
) : SafeCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs2 = PreferenceManager2.getInstance(context)

    val mediaCollector = MediaIslandCollector(context, scope)
    val notificationCollector = NotificationIslandCollector(context, scope)
    val navigationCollector = NavigationIslandCollector(context, scope)
    val downloadCollector = DownloadIslandCollector(context, scope)
    val weatherCollector = WeatherIslandCollector(context, scope, prefs2)
    val systemEventsCollector = SystemEventsIslandCollector(context, scope)

    private val _uiState = MutableStateFlow(DynamicIslandUiState())
    val uiState: StateFlow<DynamicIslandUiState> = _uiState.asStateFlow()

    private val _smartspaceState = MutableStateFlow(SmartspaceInteractiveState())
    val smartspaceState: StateFlow<SmartspaceInteractiveState> = _smartspaceState.asStateFlow()

    private val _resolvedPalette = MutableStateFlow(
        DynamicIslandPalette(
            containerColor = Color.BLACK,
            accentColor = 0xFF7DD3FC.toInt(),
            visualizerColor = 0xFF7DD3FC.toInt(),
            borderColor = 0x33FFFFFF,
            onContainerColor = Color.WHITE,
            onContainerMutedColor = 0xB8FFFFFF.toInt(),
        ),
    )
    val resolvedPalette: StateFlow<DynamicIslandPalette> = _resolvedPalette.asStateFlow()

    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val _isScreenInteractive = MutableStateFlow(powerManager?.isInteractive != false)
    val isScreenInteractive: StateFlow<Boolean> = _isScreenInteractive.asStateFlow()

    private val isExpanded = MutableStateFlow(false)
    private val selectedIndex = MutableStateFlow(0)
    private val smartspaceSelectedSlide = MutableStateFlow(0)
    private val cutoutMetrics = MutableStateFlow<CutoutMetricsDp?>(null)
    private val mediaArtColors = MutableStateFlow<Pair<Int, Int>?>(null)
    private val demoItem = MutableStateFlow<DynamicIslandItem?>(null)

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> updateScreenInteractive(false)
                Intent.ACTION_SCREEN_ON -> updateScreenInteractive(true)
            }
        }
    }
    private var screenReceiverRegistered = false

    private var lastArtKey: String? = null
    private var autoCollapseJob: Job? = null
    private var demoExpireJob: Job? = null
    private var collectorsStarted = false

    private val appearanceConfigFlow = combine(
        prefs2.dynamicIslandStyle.get(),
        prefs2.dynamicIslandColorMode.get(),
        prefs2.dynamicIslandDynamicMediaColor.get(),
        prefs2.dynamicIslandAccentColor.get(),
        prefs2.dynamicIslandOpacity.get(),
    ) { style, colorMode, dynamicMedia, accentOption, opacity ->
        AppearanceConfig(
            style = style,
            colorMode = colorMode,
            dynamicMediaColor = dynamicMedia,
            customAccentInt = resolveAccentColorInt(accentOption.colorPreferenceEntry.darkColor(context)),
            opacity = opacity,
        )
    }

    private val motionAndBehaviorFlow = combine<Any?, MotionBehaviorConfig>(
        prefs2.dynamicIslandMotionPreset.get(),
        prefs2.dynamicIslandSpringBounciness.get(),
        prefs2.dynamicIslandSpringSpeed.get(),
        prefs2.dynamicIslandAutoHideFullscreen.get(),
        prefs2.dynamicIslandAutoHideLandscape.get(),
        prefs2.dynamicIslandHaptics.get(),
    ) { args ->
        MotionBehaviorConfig(
            motionPreset = args[0] as DynamicIslandMotionPreset,
            bounciness = args[1] as Float,
            speed = args[2] as Float,
            autoHideFullscreen = args[3] as Boolean,
            autoHideLandscape = args[4] as Boolean,
            hapticsEnabled = args[5] as Boolean,
        )
    }

    private val dimensionsConfigFlow = combine<Any?, DimensionsConfig>(
        prefs2.dynamicIslandPositionPreset.get(),
        prefs2.dynamicIslandAutoDetectCutout.get(),
        prefs2.dynamicIslandOffsetX.get(),
        prefs2.dynamicIslandOffsetY.get(),
        prefs2.dynamicIslandCompactWidth.get(),
        prefs2.dynamicIslandCompactHeight.get(),
        prefs2.dynamicIslandExpandedWidth.get(),
        prefs2.dynamicIslandExpandedHeight.get(),
        prefs2.dynamicIslandHorizontalPadding.get(),
        prefs2.dynamicIslandCornerRadius.get(),
    ) { args ->
        DimensionsConfig(
            preset = args[0] as DynamicIslandPositionPreset,
            autoDetectCutout = args[1] as Boolean,
            raw = DynamicIslandDimensions(
                offsetX = args[2] as Float,
                offsetY = args[3] as Float,
                compactWidth = args[4] as Float,
                compactHeight = args[5] as Float,
                expandedWidth = args[6] as Float,
                expandedHeight = args[7] as Float,
                horizontalPadding = args[8] as Float,
                cornerRadius = args[9] as Float,
            ),
        )
    }

    private val moduleTogglesFlow = combine<Any?, ModuleFilterConfig>(
        prefs2.dynamicIslandModuleMedia.get(),
        prefs2.dynamicIslandModuleNotifications.get(),
        prefs2.dynamicIslandModuleNavigation.get(),
        prefs2.dynamicIslandModuleDownloads.get(),
        prefs2.dynamicIslandModuleWeather.get(),
        prefs2.dynamicIslandModuleCalls.get(),
        prefs2.dynamicIslandModuleTimers.get(),
        prefs2.dynamicIslandModuleSystem.get(),
        prefs2.dynamicIslandModuleOrder.get(),
        prefs2.dynamicIslandAppFilterMode.get(),
        prefs2.dynamicIslandFilteredApps.get(),
    ) { args ->
        ModuleFilterConfig(
            media = args[0] as Boolean,
            notifications = args[1] as Boolean,
            navigation = args[2] as Boolean,
            downloads = args[3] as Boolean,
            weather = args[4] as Boolean,
            calls = args[5] as Boolean,
            timers = args[6] as Boolean,
            system = args[7] as Boolean,
            order = @Suppress("UNCHECKED_CAST") (args[8] as List<DynamicIslandModuleType>),
            filterMode = args[9] as DynamicIslandAppFilterMode,
            filteredApps = @Suppress("UNCHECKED_CAST") (args[10] as Set<String>),
        )
    }

    private val smartspaceModuleConfigFlow = combine<Any?, SmartspaceModuleConfig>(
        prefs2.smartspaceInteractiveMedia.get(),
        prefs2.smartspaceInteractiveNotifications.get(),
        prefs2.smartspaceInteractiveNavigation.get(),
        prefs2.smartspaceInteractiveDownloads.get(),
        prefs2.smartspaceInteractiveWeather.get(),
        prefs2.smartspaceInteractiveCallsAndTimers.get(),
        prefs2.smartspaceInteractiveSystem.get(),
        prefs2.smartspaceInteractiveInlineReply.get(),
        prefs2.dynamicIslandModuleOrder.get(),
        prefs2.dynamicIslandAppFilterMode.get(),
        prefs2.dynamicIslandFilteredApps.get(),
    ) { args ->
        val callsAndTimers = args[5] as Boolean
        SmartspaceModuleConfig(
            moduleFilter = ModuleFilterConfig(
                media = args[0] as Boolean,
                notifications = args[1] as Boolean,
                navigation = args[2] as Boolean,
                downloads = args[3] as Boolean,
                weather = args[4] as Boolean,
                calls = callsAndTimers,
                timers = callsAndTimers,
                system = args[6] as Boolean,
                order = @Suppress("UNCHECKED_CAST") (args[8] as List<DynamicIslandModuleType>),
                filterMode = args[9] as DynamicIslandAppFilterMode,
                filteredApps = @Suppress("UNCHECKED_CAST") (args[10] as Set<String>),
            ),
            inlineReplyEnabled = args[7] as Boolean,
        )
    }

    private val liveItemsFlow = combine<Any?, LiveItemsSnapshot>(
        mediaCollector.mediaItem,
        notificationCollector.notifications,
        navigationCollector.navigationItem,
        downloadCollector.downloads,
        weatherCollector.weatherItem,
        systemEventsCollector.callItem,
        systemEventsCollector.timerItem,
        systemEventsCollector.systemEvent,
        demoItem,
    ) { args ->
        LiveItemsSnapshot(
            media = args[0] as DynamicIslandItem.MediaItem?,
            notifications = @Suppress("UNCHECKED_CAST") (args[1] as List<DynamicIslandItem.NotificationItem>),
            navigation = args[2] as DynamicIslandItem.NavigationItem?,
            downloads = @Suppress("UNCHECKED_CAST") (args[3] as List<DynamicIslandItem.DownloadItem>),
            weather = args[4] as DynamicIslandItem.WeatherItem?,
            call = args[5] as DynamicIslandItem.CallItem?,
            timer = args[6] as DynamicIslandItem.TimerItem?,
            system = (args[7] as DynamicIslandItem.SystemEventItem?) ?: (args[8] as? DynamicIslandItem.SystemEventItem),
        )
    }

    init {
        runCatching {
            val screenFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(
                context,
                screenReceiver,
                screenFilter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            screenReceiverRegistered = true
        }

        scope.launch {
            combine(
                prefs2.dynamicIslandEnabled.get(),
                prefs2.enableSmartspace.get(),
                prefs2.smartspaceInteractiveBeta.get(),
            ) { islandEnabled, smartspaceEnabled, interactiveBeta ->
                islandEnabled to (smartspaceEnabled && interactiveBeta)
            }.collect { (islandEnabled, smartspaceInteractiveEnabled) ->
                if (islandEnabled || smartspaceInteractiveEnabled) {
                    startCollectors()
                } else {
                    stopCollectors()
                }
                if (islandEnabled) {
                    DynamicIslandService.syncServiceState(context, shouldRun = true)
                } else {
                    isExpanded.value = false
                    DynamicIslandService.syncServiceState(context, shouldRun = false)
                }
            }
        }

        scope.launch {
            combine<Any?, SmartspaceInteractiveState>(
                prefs2.smartspaceInteractiveBeta.get(),
                prefs2.enableSmartspace.get(),
                prefs2.smartspaceInteractiveTheme.get(),
                prefs2.smartspaceInteractiveExpandGesture.get(),
                _isScreenInteractive,
                smartspaceSelectedSlide,
                smartspaceModuleConfigFlow,
                liveItemsFlow,
                systemEventsCollector.deviceStatus,
                mediaArtColors,
            ) { args ->
                val interactiveBeta = args[0] as Boolean
                val smartspaceEnabled = args[1] as Boolean
                val themeStyle = args[2] as SmartspaceThemeStyle
                val expandGesture = args[3] as Boolean
                val interactive = args[4] as Boolean
                val selSlide = args[5] as Int
                val smCfg = args[6] as SmartspaceModuleConfig
                val snapshot = args[7] as LiveItemsSnapshot
                val deviceStatus = args[8] as DeviceStatusSnapshot
                @Suppress("UNCHECKED_CAST")
                val artPalette = args[9] as Pair<Int, Int>?

                val isEnabled = interactiveBeta && smartspaceEnabled
                if (!isEnabled) {
                    SmartspaceInteractiveState(isEnabled = false)
                } else {
                    val queue = buildPriorityQueue(snapshot, smCfg.moduleFilter)
                    val totalSlides = 1 + queue.size
                    val clampedSlide = selSlide.coerceIn(0, totalSlides - 1)
                    val currentItem = if (clampedSlide == 0) null else queue.getOrNull(clampedSlide - 1)
                    val mediaActive = currentItem is DynamicIslandItem.MediaItem ||
                        (clampedSlide == 0 && queue.any { it is DynamicIslandItem.MediaItem && it.isPlaying })
                    SmartspaceInteractiveState(
                        isEnabled = true,
                        themeStyle = themeStyle,
                        expandGestureEnabled = expandGesture,
                        isScreenInteractive = interactive,
                        activeQueue = queue,
                        selectedSlideIndex = clampedSlide,
                        weatherItem = if (smCfg.moduleFilter.weather) snapshot.weather else null,
                        deviceStatus = deviceStatus,
                        mediaSurfaceTint = if (mediaActive) artPalette?.first else null,
                        mediaVibrantAccent = if (mediaActive) artPalette?.second else null,
                        inlineReplyEnabled = smCfg.inlineReplyEnabled,
                    )
                }
            }.collect { state ->
                _smartspaceState.value = state
            }
        }

        // Extract Palette colors whenever active media artwork changes
        scope.launch {
            mediaCollector.mediaItem.collect { media ->
                val art = media?.artwork
                if (media == null || art == null || art.isRecycled) {
                    lastArtKey = null
                    mediaArtColors.value = null
                } else {
                    val key = "${media.packageName}:${media.title}:${art.width}x${art.height}:${art.generationId}"
                    if (key != lastArtKey) {
                        lastArtKey = key
                        mediaArtColors.value = DynamicColorEngine.extractArtworkColors(key, art)
                    }
                }
            }
        }

        // Compose final UI state + palette
        scope.launch {
            combine<Any?, DynamicIslandUiState>(
                prefs2.dynamicIslandEnabled.get(),
                isExpanded,
                selectedIndex,
                cutoutMetrics,
                dimensionsConfigFlow,
                appearanceConfigFlow,
                motionAndBehaviorFlow,
                moduleTogglesFlow,
                liveItemsFlow,
                mediaArtColors,
            ) { args ->
                val enabled = args[0] as Boolean
                val expanded = args[1] as Boolean
                val selIdx = args[2] as Int
                val cutout = args[3] as CutoutMetricsDp?
                val dimsCfg = args[4] as DimensionsConfig
                val appearCfg = args[5] as AppearanceConfig
                val motionCfg = args[6] as MotionBehaviorConfig
                val moduleCfg = args[7] as ModuleFilterConfig
                val snapshot = args[8] as LiveItemsSnapshot
                @Suppress("UNCHECKED_CAST")
                val artPalette = args[9] as Pair<Int, Int>?

                val queue = buildPriorityQueue(snapshot, moduleCfg)
                val clampedIndex = if (queue.isEmpty()) 0 else selIdx.coerceIn(0, queue.lastIndex)
                val primary = queue.getOrNull(clampedIndex)
                val secondary = if (queue.size > 1) {
                    queue.firstOrNull { it.id != primary?.id }
                } else {
                    null
                }

                val hiddenByOrientationOrFullscreen = cutout != null && (
                    (motionCfg.autoHideLandscape && cutout.isLandscape) ||
                        (motionCfg.autoHideFullscreen && cutout.isFullscreenImmersive)
                    )

                val effectiveDims = CutoutCalibrator.resolveEffectiveDimensions(
                    base = dimsCfg.raw,
                    preset = dimsCfg.preset,
                    autoDetectCutout = dimsCfg.autoDetectCutout,
                    cutoutMetrics = cutout,
                )

                val useArtForCurrent = appearCfg.dynamicMediaColor &&
                    (primary is DynamicIslandItem.MediaItem || queue.any { it is DynamicIslandItem.MediaItem && it.isPlaying })

                val palette = DynamicColorEngine.resolvePalette(
                    context = context,
                    style = appearCfg.style,
                    colorMode = appearCfg.colorMode,
                    customAccentColor = appearCfg.customAccentInt,
                    dynamicMediaEnabled = useArtForCurrent,
                    mediaSurfaceTint = artPalette?.first,
                    mediaVibrantAccent = artPalette?.second,
                    opacity = appearCfg.opacity,
                )
                _resolvedPalette.value = palette

                DynamicIslandUiState(
                    isEnabled = enabled,
                    isExpanded = expanded && primary != null,
                    isHiddenByFullscreenOrLandscape = hiddenByOrientationOrFullscreen,
                    primaryItem = primary,
                    secondaryItem = secondary,
                    activeQueue = queue,
                    selectedIndex = clampedIndex,
                    dimensions = effectiveDims,
                    cutoutMetrics = cutout,
                    style = appearCfg.style,
                    colorMode = appearCfg.colorMode,
                    dynamicMediaColor = appearCfg.dynamicMediaColor,
                    customAccentColorInt = appearCfg.customAccentInt,
                    opacity = appearCfg.opacity,
                    motionPreset = motionCfg.motionPreset,
                    bounciness = motionCfg.bounciness,
                    animationSpeed = motionCfg.speed,
                    hapticsEnabled = motionCfg.hapticsEnabled,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun startCollectors() {
        if (collectorsStarted) return
        collectorsStarted = true
        mediaCollector.start()
        notificationCollector.start()
        navigationCollector.start()
        downloadCollector.start()
        weatherCollector.start()
        systemEventsCollector.start()
    }

    private fun stopCollectors() {
        if (!collectorsStarted) return
        collectorsStarted = false
        mediaCollector.stop()
        weatherCollector.stop()
        systemEventsCollector.stop()
    }

    fun updateCutoutMetrics(metrics: CutoutMetricsDp) {
        cutoutMetrics.value = metrics
    }

    fun onAccessibilityServiceChanged(@Suppress("UNUSED_PARAMETER") service: LawnchairAccessibilityService?) {
        val enabled = prefs2.dynamicIslandEnabled.getBlockingOrDefault(false)
        if (enabled) {
            DynamicIslandService.syncServiceState(context, shouldRun = true, reattach = true)
        }
    }

    fun triggerDemoPill() {
        demoExpireJob?.cancel()
        val now = System.currentTimeMillis()
        demoItem.value = DynamicIslandItem.SystemEventItem(
            id = "demo:s24ultra",
            timestampMs = now,
            kind = SystemEventKind.CHARGING,
            title = "Dynamic Island Ready",
            subtitle = "Tap to expand • Swipe to switch or collapse",
            badgeText = "120Hz",
            levelPercent = 100,
            isTransientBoost = true,
        )
        demoExpireJob = scope.launch {
            delay(15_000L)
            if (!isExpanded.value) {
                demoItem.value = null
            }
        }
    }

    fun setExpanded(expanded: Boolean, anchorView: View? = null) {
        if (expanded == isExpanded.value) return
        if (expanded && _uiState.value.primaryItem == null) return
        triggerHaptic(anchorView, isExpand = expanded)
        isExpanded.value = expanded
        if (expanded) {
            scheduleAutoCollapse()
        } else {
            autoCollapseJob?.cancel()
        }
    }

    fun toggleExpanded(anchorView: View? = null) {
        setExpanded(!isExpanded.value, anchorView)
    }

    fun resetAutoCollapseTimer() {
        if (isExpanded.value) {
            scheduleAutoCollapse()
        }
    }

    private fun scheduleAutoCollapse() {
        autoCollapseJob?.cancel()
        val timeoutSec = prefs2.dynamicIslandExpandTimeoutSec.getBlockingOrDefault(8)
        if (timeoutSec <= 0) return
        autoCollapseJob = scope.launch {
            delay(timeoutSec * 1_000L)
            isExpanded.value = false
        }
    }

    fun handleSingleTap(item: DynamicIslandItem, anchorView: View? = null) {
        scope.launch {
            val action = prefs2.dynamicIslandSingleTapAction.getBlockingOrDefault(DynamicIslandGestureAction.TOGGLE_EXPAND)
            executeGestureAction(action, item, anchorView)
        }
    }

    fun handleLongPress(item: DynamicIslandItem, anchorView: View? = null) {
        scope.launch {
            val action = prefs2.dynamicIslandLongPressAction.getBlockingOrDefault(DynamicIslandGestureAction.TOGGLE_EXPAND)
            executeGestureAction(action, item, anchorView)
        }
    }

    fun handleHorizontalSwipe(direction: Int, anchorView: View? = null) {
        val state = _uiState.value
        val queue = state.activeQueue
        if (queue.isEmpty()) return

        triggerHaptic(anchorView, isExpand = false)
        val swipePref = prefs2.dynamicIslandSwipeAction.getBlockingOrDefault(DynamicIslandSwipeAction.SWITCH_OR_DISMISS)
        val currentItem = state.primaryItem

        when (swipePref) {
            DynamicIslandSwipeAction.DISMISS_ONLY -> {
                if (currentItem != null) dismissItem(currentItem)
            }
            DynamicIslandSwipeAction.SWITCH_ONLY -> {
                if (queue.size > 1) {
                    val nextIdx = (state.selectedIndex + if (direction > 0) 1 else -1).mod(queue.size)
                    selectedIndex.value = nextIdx
                }
            }
            DynamicIslandSwipeAction.SWITCH_OR_DISMISS -> {
                if (queue.size > 1) {
                    val nextIdx = (state.selectedIndex + if (direction > 0) 1 else -1).mod(queue.size)
                    selectedIndex.value = nextIdx
                } else if (currentItem is DynamicIslandItem.NotificationItem) {
                    dismissItem(currentItem)
                }
            }
        }
    }

    private fun executeGestureAction(
        action: DynamicIslandGestureAction,
        item: DynamicIslandItem,
        anchorView: View?,
    ) {
        when (action) {
            DynamicIslandGestureAction.OPEN_APP -> {
                triggerHaptic(anchorView, isExpand = false)
                openItemApp(item)
                isExpanded.value = false
            }
            DynamicIslandGestureAction.TOGGLE_EXPAND -> toggleExpanded(anchorView)
            DynamicIslandGestureAction.PLAY_PAUSE_OR_PRIMARY -> {
                triggerHaptic(anchorView, isExpand = false)
                when (item) {
                    is DynamicIslandItem.MediaItem -> mediaCollector.togglePlayPause(item)
                    is DynamicIslandItem.WeatherItem -> weatherCollector.refreshWeather(force = true)
                    else -> openItemApp(item)
                }
            }
            DynamicIslandGestureAction.DISMISS -> {
                triggerHaptic(anchorView, isExpand = false)
                dismissItem(item)
            }
            DynamicIslandGestureAction.NONE -> Unit
        }
    }

    fun openItemApp(item: DynamicIslandItem) {
        if (item is DynamicIslandItem.MediaItem) {
            mediaCollector.openSourceApp(item)
            return
        }
        val sent = item.contentIntent?.let { pi -> runCatching { pi.send() }.isSuccess } == true
        if (!sent && !item.packageName.isNullOrBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(item.packageName!!)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launchIntent) }
            }
        }
    }

    fun dismissItem(item: DynamicIslandItem) {
        when (item) {
            is DynamicIslandItem.NotificationItem -> {
                notificationCollector.dismissNotification(item)
                if (_uiState.value.activeQueue.size <= 1) {
                    isExpanded.value = false
                }
            }
            else -> {
                val queue = _uiState.value.activeQueue
                if (queue.size > 1) {
                    selectedIndex.value = (_uiState.value.selectedIndex + 1).mod(queue.size)
                } else {
                    isExpanded.value = false
                }
            }
        }
    }

    fun clearAllNotifications() {
        notificationCollector.dismissAllNotifications()
        if (_uiState.value.activeQueue.none { it !is DynamicIslandItem.NotificationItem }) {
            isExpanded.value = false
        }
    }

    fun cycleModule(direction: Int, anchorView: View? = null) {
        val state = _uiState.value
        val queue = state.activeQueue
        if (queue.size <= 1) return
        triggerHaptic(anchorView, isExpand = false)
        selectedIndex.value = (state.selectedIndex + if (direction >= 0) 1 else -1).mod(queue.size)
        resetAutoCollapseTimer()
    }

    fun cycleSmartspaceItem(direction: Int, anchorView: View? = null) {
        val state = _smartspaceState.value
        val total = state.totalSlides
        if (total <= 1) return
        triggerHaptic(anchorView, isExpand = false)
        smartspaceSelectedSlide.value = (state.clampedSlideIndex + if (direction >= 0) 1 else -1).mod(total)
    }

    fun selectSmartspaceSlide(index: Int, anchorView: View? = null) {
        val total = _smartspaceState.value.totalSlides
        if (total <= 0) return
        val clamped = index.coerceIn(0, total - 1)
        if (smartspaceSelectedSlide.value != clamped) {
            triggerHaptic(anchorView, isExpand = false)
            smartspaceSelectedSlide.value = clamped
        }
    }

    private fun updateScreenInteractive(interactive: Boolean) {
        if (_isScreenInteractive.value == interactive) return
        _isScreenInteractive.value = interactive
        mediaCollector.setScreenInteractive(interactive)
        systemEventsCollector.setScreenInteractive(interactive)
        if (interactive) {
            weatherCollector.onScreenTurnedOn()
        } else {
            isExpanded.value = false
        }
    }

    fun sendNotificationReply(
        item: DynamicIslandItem.NotificationItem,
        replyText: String,
    ): Boolean {
        val sent = notificationCollector.sendInlineReply(item, replyText)
        if (sent) {
            triggerHaptic(null, isExpand = false)
        }
        return sent
    }

    fun dismissSmartspaceNotification(item: DynamicIslandItem.NotificationItem) {
        notificationCollector.dismissNotification(item)
    }

    private fun triggerHaptic(view: View?, isExpand: Boolean) {
        if (!_uiState.value.hapticsEnabled) return
        val msdl = MSDLPlayerWrapper.INSTANCE.get(context)
        msdl.playToken(if (isExpand) MSDLToken.LONG_PRESS else MSDLToken.TAP_MEDIUM_EMPHASIS)
        view?.performHapticFeedback(
            if (isExpand) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP,
        )
    }

    private fun buildPriorityQueue(
        snapshot: LiveItemsSnapshot,
        cfg: ModuleFilterConfig,
    ): List<DynamicIslandItem> {
        val candidates = mutableListOf<DynamicIslandItem>()

        if (cfg.calls && snapshot.call != null) candidates += snapshot.call
        if (cfg.navigation && snapshot.navigation != null) candidates += snapshot.navigation
        if (cfg.timers && snapshot.timer != null) candidates += snapshot.timer
        if (cfg.media && snapshot.media != null && isAppAllowed(snapshot.media.packageName, cfg)) {
            candidates += snapshot.media
        }
        if (cfg.downloads) {
            candidates += snapshot.downloads
        }
        if (cfg.notifications) {
            candidates += snapshot.notifications.filter { isAppAllowed(it.packageName, cfg) }
        }
        if (cfg.system && snapshot.system != null) {
            candidates += snapshot.system
        }
        if (cfg.weather && snapshot.weather != null) {
            candidates += snapshot.weather
        }

        val orderMap = cfg.order.withIndex().associate { it.value to it.index }
        return candidates.sortedWith(
            compareByDescending<DynamicIslandItem> { it.isTransientBoost }
                .thenBy { orderMap[it.moduleType] ?: it.moduleType.defaultPriority }
                .thenByDescending { it.timestampMs },
        )
    }

    private fun isAppAllowed(pkg: String?, cfg: ModuleFilterConfig): Boolean {
        if (pkg.isNullOrBlank()) return true
        val inList = pkg in cfg.filteredApps
        return when (cfg.filterMode) {
            DynamicIslandAppFilterMode.BLOCKLIST -> !inList
            DynamicIslandAppFilterMode.ALLOWLIST -> inList
        }
    }

    private fun resolveAccentColorInt(raw: Int): Int = if (raw == 0) 0xFF007FFF.toInt() else raw

    private fun <C, S> com.patrykmichalik.opto.core.PreferenceImpl<C, S>.getBlockingOrDefault(fallback: C): C =
        runCatching { firstCached(prefs2) }.getOrDefault(fallback)

    override fun close() {
        if (screenReceiverRegistered) {
            runCatching { context.unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        stopCollectors()
        scope.cancel()
    }

    private data class AppearanceConfig(
        val style: DynamicIslandStyle,
        val colorMode: DynamicIslandColorMode,
        val dynamicMediaColor: Boolean,
        val customAccentInt: Int,
        val opacity: Float,
    )

    private data class MotionBehaviorConfig(
        val motionPreset: DynamicIslandMotionPreset,
        val bounciness: Float,
        val speed: Float,
        val autoHideFullscreen: Boolean,
        val autoHideLandscape: Boolean,
        val hapticsEnabled: Boolean,
    )

    private data class DimensionsConfig(
        val preset: DynamicIslandPositionPreset,
        val autoDetectCutout: Boolean,
        val raw: DynamicIslandDimensions,
    )

    private data class ModuleFilterConfig(
        val media: Boolean,
        val notifications: Boolean,
        val navigation: Boolean,
        val downloads: Boolean,
        val weather: Boolean,
        val calls: Boolean,
        val timers: Boolean,
        val system: Boolean,
        val order: List<DynamicIslandModuleType>,
        val filterMode: DynamicIslandAppFilterMode,
        val filteredApps: Set<String>,
    )

    private data class LiveItemsSnapshot(
        val media: DynamicIslandItem.MediaItem?,
        val notifications: List<DynamicIslandItem.NotificationItem>,
        val navigation: DynamicIslandItem.NavigationItem?,
        val downloads: List<DynamicIslandItem.DownloadItem>,
        val weather: DynamicIslandItem.WeatherItem?,
        val call: DynamicIslandItem.CallItem?,
        val timer: DynamicIslandItem.TimerItem?,
        val system: DynamicIslandItem.SystemEventItem?,
    )

    private data class SmartspaceModuleConfig(
        val moduleFilter: ModuleFilterConfig,
        val inlineReplyEnabled: Boolean,
    )

    companion object {
        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getDynamicIslandController)

        @JvmStatic
        fun getInstance(context: Context): DynamicIslandController = INSTANCE.get(context)!!
    }
}
