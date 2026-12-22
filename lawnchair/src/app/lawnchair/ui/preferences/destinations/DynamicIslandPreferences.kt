package app.lawnchair.ui.preferences.destinations

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.dynamicisland.CutoutCalibrator
import app.lawnchair.dynamicisland.CutoutMetricsDp
import app.lawnchair.dynamicisland.DynamicColorEngine
import app.lawnchair.dynamicisland.DynamicIslandAppFilterMode
import app.lawnchair.dynamicisland.DynamicIslandColorMode
import app.lawnchair.dynamicisland.DynamicIslandController
import app.lawnchair.dynamicisland.DynamicIslandDimensions
import app.lawnchair.dynamicisland.DynamicIslandGestureAction
import app.lawnchair.dynamicisland.DynamicIslandItem
import app.lawnchair.dynamicisland.DynamicIslandModuleType
import app.lawnchair.dynamicisland.DynamicIslandMotionPreset
import app.lawnchair.dynamicisland.DynamicIslandOverlayRoot
import app.lawnchair.dynamicisland.DynamicIslandPermissions
import app.lawnchair.dynamicisland.DynamicIslandPositionPreset
import app.lawnchair.dynamicisland.DynamicIslandService
import app.lawnchair.dynamicisland.DynamicIslandStyle
import app.lawnchair.dynamicisland.DynamicIslandSwipeAction
import app.lawnchair.dynamicisland.DynamicIslandUiState
import app.lawnchair.dynamicisland.NavigationDirectionKind
import app.lawnchair.dynamicisland.SystemEventKind
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.MainSwitchPreference
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.navigation.DynamicIslandAppFilter
import app.lawnchair.ui.theme.preferenceGroupColor
import app.lawnchair.util.appsState
import app.lawnchair.util.lifecycleState
import com.android.launcher3.R

private enum class IslandPreviewMode(val label: String) {
    LIVE("Live"),
    MEDIA("Media"),
    SPLIT("Split View"),
    MAPS("Maps"),
    DOWNLOAD("Download"),
    WEATHER("Weather"),
    NOTIFICATION("Alert"),
}

@Composable
fun DynamicIslandPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs2 = preferenceManager2()
    val controller = remember(context) { DynamicIslandController.getInstance(context) }
    val liveUiState by controller.uiState.collectAsStateWithLifecycle()
    val livePalette by controller.resolvedPalette.collectAsStateWithLifecycle()

    val enabledAdapter = prefs2.dynamicIslandEnabled.getAdapter()
    val presetAdapter = prefs2.dynamicIslandPositionPreset.getAdapter()
    val autoDetectCutoutAdapter = prefs2.dynamicIslandAutoDetectCutout.getAdapter()
    val offsetXAdapter = prefs2.dynamicIslandOffsetX.getAdapter()
    val offsetYAdapter = prefs2.dynamicIslandOffsetY.getAdapter()
    val compactWidthAdapter = prefs2.dynamicIslandCompactWidth.getAdapter()
    val compactHeightAdapter = prefs2.dynamicIslandCompactHeight.getAdapter()
    val expandedWidthAdapter = prefs2.dynamicIslandExpandedWidth.getAdapter()
    val expandedHeightAdapter = prefs2.dynamicIslandExpandedHeight.getAdapter()
    val hPaddingAdapter = prefs2.dynamicIslandHorizontalPadding.getAdapter()
    val cornerRadiusAdapter = prefs2.dynamicIslandCornerRadius.getAdapter()

    val styleAdapter = prefs2.dynamicIslandStyle.getAdapter()
    val colorModeAdapter = prefs2.dynamicIslandColorMode.getAdapter()
    val dynamicMediaColorAdapter = prefs2.dynamicIslandDynamicMediaColor.getAdapter()
    val opacityAdapter = prefs2.dynamicIslandOpacity.getAdapter()
    val motionPresetAdapter = prefs2.dynamicIslandMotionPreset.getAdapter()
    val bouncinessAdapter = prefs2.dynamicIslandSpringBounciness.getAdapter()
    val speedAdapter = prefs2.dynamicIslandSpringSpeed.getAdapter()

    val autoHideFullscreenAdapter = prefs2.dynamicIslandAutoHideFullscreen.getAdapter()
    val autoHideLandscapeAdapter = prefs2.dynamicIslandAutoHideLandscape.getAdapter()
    val hideStatusBarAdapter = prefs2.dynamicIslandHideStatusBar.getAdapter()
    val expandTimeoutAdapter = prefs2.dynamicIslandExpandTimeoutSec.getAdapter()
    val hapticsAdapter = prefs2.dynamicIslandHaptics.getAdapter()
    val singleTapAdapter = prefs2.dynamicIslandSingleTapAction.getAdapter()
    val longPressAdapter = prefs2.dynamicIslandLongPressAction.getAdapter()
    val swipeActionAdapter = prefs2.dynamicIslandSwipeAction.getAdapter()

    val moduleMediaAdapter = prefs2.dynamicIslandModuleMedia.getAdapter()
    val moduleNotificationsAdapter = prefs2.dynamicIslandModuleNotifications.getAdapter()
    val moduleNavigationAdapter = prefs2.dynamicIslandModuleNavigation.getAdapter()
    val moduleDownloadsAdapter = prefs2.dynamicIslandModuleDownloads.getAdapter()
    val moduleWeatherAdapter = prefs2.dynamicIslandModuleWeather.getAdapter()
    val moduleCallsAdapter = prefs2.dynamicIslandModuleCalls.getAdapter()
    val moduleTimersAdapter = prefs2.dynamicIslandModuleTimers.getAdapter()
    val moduleSystemAdapter = prefs2.dynamicIslandModuleSystem.getAdapter()
    val weatherFahrenheitAdapter = prefs2.dynamicIslandWeatherUseFahrenheit.getAdapter()
    val moduleOrderAdapter = prefs2.dynamicIslandModuleOrder.getAdapter()
    val appFilterModeAdapter = prefs2.dynamicIslandAppFilterMode.getAdapter()
    val filteredAppsAdapter = prefs2.dynamicIslandFilteredApps.getAdapter()

    var permissionStatus by remember { mutableStateOf(DynamicIslandPermissions.checkStatus(context)) }
    val resumed = lifecycleState().isAtLeast(Lifecycle.State.RESUMED)
    if (resumed) {
        DisposableEffect(enabledAdapter.state.value) {
            permissionStatus = DynamicIslandPermissions.checkStatus(context)
            if (enabledAdapter.state.value && permissionStatus.canShowOverlay) {
                DynamicIslandService.syncServiceState(context, shouldRun = true)
            }
            onDispose { }
        }
    }

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionStatus = DynamicIslandPermissions.checkStatus(context)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionStatus = DynamicIslandPermissions.checkStatus(context)
        if (granted) {
            controller.weatherCollector.refreshWeather(force = true)
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionStatus = DynamicIslandPermissions.checkStatus(context)
    }

    fun applyPresetDimensions(preset: DynamicIslandPositionPreset) {
        presetAdapter.onChange(preset)
        val dims = when (preset) {
            DynamicIslandPositionPreset.S24_ULTRA_DEFAULT -> DynamicIslandDimensions.S24_ULTRA_DEFAULT
            DynamicIslandPositionPreset.CENTERED_PILL -> DynamicIslandDimensions.CENTERED_PILL
            DynamicIslandPositionPreset.BELOW_CUTOUT -> DynamicIslandDimensions.BELOW_CUTOUT
            DynamicIslandPositionPreset.CUSTOM -> return
        }
        offsetXAdapter.onChange(dims.offsetX)
        offsetYAdapter.onChange(dims.offsetY)
        compactWidthAdapter.onChange(dims.compactWidth)
        compactHeightAdapter.onChange(dims.compactHeight)
        expandedWidthAdapter.onChange(dims.expandedWidth)
        expandedHeightAdapter.onChange(dims.expandedHeight)
        hPaddingAdapter.onChange(dims.horizontalPadding)
        cornerRadiusAdapter.onChange(dims.cornerRadius)
    }

    fun <T> customDimensionAdapter(backing: PreferenceAdapter<T>): PreferenceAdapter<T> {
        return object : PreferenceAdapter<T> {
            override val state = backing.state
            override fun onChange(newValue: T) {
                if (presetAdapter.state.value != DynamicIslandPositionPreset.CUSTOM) {
                    presetAdapter.onChange(DynamicIslandPositionPreset.CUSTOM)
                }
                backing.onChange(newValue)
            }
        }
    }

    PreferenceLayout(
        label = stringResource(id = R.string.dynamic_island_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        DynamicIslandLivePreviewCard(
            liveUiState = liveUiState,
            livePalette = livePalette,
            offsetX = offsetXAdapter.state.value,
            offsetY = offsetYAdapter.state.value,
            compactWidth = compactWidthAdapter.state.value,
            compactHeight = compactHeightAdapter.state.value,
            expandedWidth = expandedWidthAdapter.state.value,
            expandedHeight = expandedHeightAdapter.state.value,
            horizontalPadding = hPaddingAdapter.state.value,
            cornerRadius = cornerRadiusAdapter.state.value,
            preset = presetAdapter.state.value,
            autoDetectCutout = autoDetectCutoutAdapter.state.value,
            style = styleAdapter.state.value,
            colorMode = colorModeAdapter.state.value,
            dynamicMediaColor = dynamicMediaColorAdapter.state.value,
            customAccentColor = liveUiState.customAccentColorInt,
            opacity = opacityAdapter.state.value,
            motionPreset = motionPresetAdapter.state.value,
            bounciness = bouncinessAdapter.state.value,
            speed = speedAdapter.state.value,
        )

        MainSwitchPreference(
            adapter = enabledAdapter,
            label = stringResource(id = R.string.dynamic_island_enable_label),
            description = stringResource(id = R.string.dynamic_island_enable_description),
        ) {
            if (!permissionStatus.canShowOverlay) {
                WarningPreference(
                    text = "Enable Accessibility Service or \"Display over other apps\" below so Dynamic Island can float across apps and launchers.",
                )
            } else if (!permissionStatus.accessibilityGranted) {
                WarningPreference(
                    text = "Tip for Galaxy S24 Ultra & One UI: Enable Lawnchair Accessibility Service below so taps & swipes over the top status bar / camera cutout always register.",
                )
            }
            ClickablePreference(
                label = "Test Live Dynamic Island Pill",
                subtitle = "Pop a 15s interactive pill on your screen to test tap, expand & swipe",
                onClick = { controller.triggerDemoPill() },
            )
        }

        PreferenceGroup(heading = "Permissions & Setup") {
            PermissionRow(
                title = "Accessibility Service (Recommended for S24 Ultra)",
                subtitle = if (permissionStatus.accessibilityGranted) {
                    "Granted — sits above status bar for 100% reliable top touch"
                } else {
                    "Required on One UI / Android 14+ to tap & expand over the status bar"
                },
                granted = permissionStatus.accessibilityGranted,
                onClick = { DynamicIslandPermissions.openAccessibilitySettings(context) },
            )
            PermissionRow(
                title = "Display over other apps",
                subtitle = if (permissionStatus.overlayGranted) {
                    "Granted — fallback floating overlay active"
                } else {
                    "Required if Accessibility Service is off"
                },
                granted = permissionStatus.overlayGranted,
                onClick = { DynamicIslandPermissions.openOverlayPermissionSettings(context) },
            )
            PermissionRow(
                title = "Notification & Media access",
                subtitle = if (permissionStatus.notificationListenerGranted) {
                    "Granted — live media, alerts, maps & timers"
                } else {
                    "Required for MediaSessionManager & notifications"
                },
                granted = permissionStatus.notificationListenerGranted,
                onClick = { DynamicIslandPermissions.openNotificationListenerSettings(context) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionRow(
                    title = "Post notifications",
                    subtitle = if (permissionStatus.postNotificationsGranted) {
                        "Granted — persistent background overlay stability"
                    } else {
                        "Recommended on Android 13+"
                    },
                    granted = permissionStatus.postNotificationsGranted,
                    onClick = {
                        postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                )
            }
            PermissionRow(
                title = "Location for Weather",
                subtitle = if (permissionStatus.locationGranted) {
                    "Granted — live local forecast enabled"
                } else {
                    "Optional — tap to enable live weather pill"
                },
                granted = permissionStatus.locationGranted,
                onClick = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionRow(
                    title = "Bluetooth device names",
                    subtitle = if (permissionStatus.bluetoothConnectGranted) {
                        "Granted — shows connected headset/speaker name"
                    } else {
                        "Optional — tap to show Bluetooth device names"
                    },
                    granted = permissionStatus.bluetoothConnectGranted,
                    onClick = {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    },
                )
            }
        }

        PreferenceGroup(heading = "Position & Size (Galaxy S24 Ultra)") {
            ListPreference(
                value = presetAdapter.state.value,
                onValueChange = ::applyPresetDimensions,
                label = "Calibration Profile",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandPositionPreset.S24_ULTRA_DEFAULT) {
                        "S24 Ultra Default (Wrap Punch-Hole)"
                    },
                    ListPreferenceEntry(DynamicIslandPositionPreset.CENTERED_PILL) {
                        "Centered Pill"
                    },
                    ListPreferenceEntry(DynamicIslandPositionPreset.BELOW_CUTOUT) {
                        "Below Camera Cutout"
                    },
                    ListPreferenceEntry(DynamicIslandPositionPreset.CUSTOM) {
                        "Custom Fine-Tuned"
                    },
                ),
            )
            SwitchPreference(
                adapter = autoDetectCutoutAdapter,
                label = "Auto-detect DisplayCutout",
                description = if (CutoutCalibrator.isGalaxyS24Ultra()) {
                    "Galaxy S24 Ultra detected — aligns pill to physical top-center camera lens"
                } else {
                    "Reads DisplayCutout.getBoundingRects() dynamically"
                },
            )
            SliderPreference(
                label = "X Offset",
                adapter = customDimensionAdapter(offsetXAdapter),
                valueRange = -80f..80f,
                step = 1f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Y Offset",
                adapter = customDimensionAdapter(offsetYAdapter),
                valueRange = 0f..80f,
                step = 1f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Compact Width",
                adapter = customDimensionAdapter(compactWidthAdapter),
                valueRange = 96f..240f,
                step = 2f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Compact Height",
                adapter = customDimensionAdapter(compactHeightAdapter),
                valueRange = 26f..56f,
                step = 1f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Expanded Width",
                adapter = customDimensionAdapter(expandedWidthAdapter),
                valueRange = 260f..400f,
                step = 2f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Expanded Height",
                adapter = customDimensionAdapter(expandedHeightAdapter),
                valueRange = 130f..280f,
                step = 2f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Horizontal Padding",
                adapter = customDimensionAdapter(hPaddingAdapter),
                valueRange = 4f..28f,
                step = 1f,
                showUnit = "dp",
            )
            SliderPreference(
                label = "Expanded Corner Radius",
                adapter = customDimensionAdapter(cornerRadiusAdapter),
                valueRange = 12f..44f,
                step = 1f,
                showUnit = "dp",
            )
            ClickablePreference(
                label = "Reset to S24 Ultra Default",
                subtitle = "Restore top-center punch-hole calibration",
                onClick = { applyPresetDimensions(DynamicIslandPositionPreset.S24_ULTRA_DEFAULT) },
            )
        }

        PreferenceGroup(heading = "Appearance & Dynamic Color") {
            ListPreference(
                adapter = styleAdapter,
                label = "Island Style",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandStyle.SOLID_AMOLED) { "Solid AMOLED" },
                    ListPreferenceEntry(DynamicIslandStyle.TONAL_M3) { "Tonal Material 3 Surface" },
                    ListPreferenceEntry(DynamicIslandStyle.FROSTED_GLASS) { "Frosted / Tinted Glass" },
                    ListPreferenceEntry(DynamicIslandStyle.OUTLINE_GLOW) { "Outline Accent Glow" },
                ),
            )
            ListPreference(
                adapter = colorModeAdapter,
                label = "Fallback Color Mode",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandColorMode.PITCH_BLACK) { "Pitch Black (AMOLED Cutout Blend)" },
                    ListPreferenceEntry(DynamicIslandColorMode.MATERIAL_YOU) { "Material You System Dynamic" },
                    ListPreferenceEntry(DynamicIslandColorMode.FROSTED_GLASS) { "Frosted Tinted" },
                    ListPreferenceEntry(DynamicIslandColorMode.CUSTOM_ACCENT) { "Custom Accent Tint" },
                ),
            )
            SwitchPreference(
                adapter = dynamicMediaColorAdapter,
                label = "Dynamic Media Color Extraction",
                description = "Extracts vibrant & surface colors from playing album art via Palette",
            )
            ColorPreference(preference = prefs2.dynamicIslandAccentColor)
            SliderPreference(
                label = "Island Opacity",
                adapter = opacityAdapter,
                valueRange = 0.35f..1.0f,
                step = 0.05f,
                showAsPercentage = true,
            )
            ListPreference(
                adapter = motionPresetAdapter,
                label = "M3 Expressive Motion Curve",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandMotionPreset.EXPRESSIVE_BOUNCY) { "Expressive Bouncy (Recommended)" },
                    ListPreferenceEntry(DynamicIslandMotionPreset.SMOOTH_STANDARD) { "Smooth Standard" },
                    ListPreferenceEntry(DynamicIslandMotionPreset.SNAPPY_FAST) { "Snappy Fast" },
                ),
            )
            SliderPreference(
                label = "Spring Bounciness",
                adapter = bouncinessAdapter,
                valueRange = 0.0f..1.0f,
                step = 0.05f,
                showAsPercentage = true,
            )
            SliderPreference(
                label = "Animation Speed",
                adapter = speedAdapter,
                valueRange = 0.5f..2.0f,
                step = 0.1f,
                showAsPercentage = true,
            )
        }

        PreferenceGroup(heading = "Behavior & Gestures") {
            SwitchPreference(
                adapter = hideStatusBarAdapter,
                label = "Hide status bar when Dynamic Island is active",
                description = "Hides the launcher status bar while a Dynamic Island activity is visible",
            )
            SwitchPreference(
                adapter = autoHideFullscreenAdapter,
                label = "Auto-hide in fullscreen",
                description = "Hides island during fullscreen videos and games",
            )
            SwitchPreference(
                adapter = autoHideLandscapeAdapter,
                label = "Auto-hide in landscape",
                description = "Keeps status bar unobstructed in landscape orientation",
            )
            SliderPreference(
                label = "Expanded Auto-Collapse Timeout",
                adapter = expandTimeoutAdapter,
                valueRange = 0..20,
                step = 1,
                showUnit = "s",
            )
            SwitchPreference(
                adapter = hapticsAdapter,
                label = "Haptic Feedback",
                description = "Expressive MSDL tactile ticks on expand, tap, and swipe",
            )
            val gestureEntries = listOf(
                ListPreferenceEntry(DynamicIslandGestureAction.OPEN_APP) { "Open Active App" },
                ListPreferenceEntry(DynamicIslandGestureAction.TOGGLE_EXPAND) { "Expand / Collapse Card" },
                ListPreferenceEntry(DynamicIslandGestureAction.PLAY_PAUSE_OR_PRIMARY) { "Play/Pause or Primary Action" },
                ListPreferenceEntry(DynamicIslandGestureAction.DISMISS) { "Dismiss Current Item" },
                ListPreferenceEntry(DynamicIslandGestureAction.NONE) { "Do Nothing" },
            )
            ListPreference(
                adapter = singleTapAdapter,
                label = "Single Tap Action",
                entries = gestureEntries,
            )
            ListPreference(
                adapter = longPressAdapter,
                label = "Long Press Action",
                entries = gestureEntries,
            )
            ListPreference(
                adapter = swipeActionAdapter,
                label = "Swipe Left / Right Action",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandSwipeAction.SWITCH_OR_DISMISS) {
                        "Switch Active Modules (or Dismiss Alert)"
                    },
                    ListPreferenceEntry(DynamicIslandSwipeAction.SWITCH_ONLY) {
                        "Switch Active Modules Only"
                    },
                    ListPreferenceEntry(DynamicIslandSwipeAction.DISMISS_ONLY) {
                        "Dismiss Active Item"
                    },
                ),
            )
        }

        PreferenceGroup(heading = "Live Modules") {
            SwitchPreference(adapter = moduleMediaAdapter, label = "Universal Media Player")
            SwitchPreference(adapter = moduleNotificationsAdapter, label = "Notifications")
            SwitchPreference(adapter = moduleNavigationAdapter, label = "Maps & Turn-by-Turn Navigation")
            SwitchPreference(adapter = moduleDownloadsAdapter, label = "Downloads & Progress")
            SwitchPreference(adapter = moduleWeatherAdapter, label = "Weather Pill & Mini Forecast")
            ExpandAndShrink(visible = moduleWeatherAdapter.state.value) {
                SwitchPreference(
                    adapter = weatherFahrenheitAdapter,
                    label = "Use Fahrenheit (°F)",
                )
            }
            SwitchPreference(adapter = moduleCallsAdapter, label = "Incoming & Ongoing Calls")
            SwitchPreference(adapter = moduleTimersAdapter, label = "Timers & Stopwatch")
            SwitchPreference(adapter = moduleSystemAdapter, label = "System Events (Charging, Bluetooth, Ringer)")
        }

        PreferenceGroup(heading = "Module Priority Order") {
            val currentOrder = moduleOrderAdapter.state.value
            currentOrder.forEachIndexed { index, moduleType ->
                PreferenceTemplate(
                    title = { Text(text = "${index + 1}. ${moduleDisplayName(moduleType)}") },
                    endWidget = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = index > 0,
                                onClick = {
                                    if (index > 0) {
                                        val mutable = currentOrder.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index - 1, item)
                                        moduleOrderAdapter.onChange(mutable)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                            }
                            IconButton(
                                enabled = index < currentOrder.lastIndex,
                                onClick = {
                                    if (index < currentOrder.lastIndex) {
                                        val mutable = currentOrder.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index + 1, item)
                                        moduleOrderAdapter.onChange(mutable)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                            }
                        }
                    },
                )
            }
        }

        PreferenceGroup(heading = "App Filter (Notifications & Media)") {
            ListPreference(
                adapter = appFilterModeAdapter,
                label = "Filter Mode",
                entries = listOf(
                    ListPreferenceEntry(DynamicIslandAppFilterMode.BLOCKLIST) {
                        "Blocklist (Hide selected apps)"
                    },
                    ListPreferenceEntry(DynamicIslandAppFilterMode.ALLOWLIST) {
                        "Allowlist (Only show selected apps)"
                    },
                ),
            )
            val count = filteredAppsAdapter.state.value.size
            NavigationActionPreference(
                label = stringResource(id = R.string.dynamic_island_app_filter_label),
                subtitle = "$count apps selected",
                destination = DynamicIslandAppFilter,
            )
        }
    }
}

@Composable
private fun DynamicIslandLivePreviewCard(
    liveUiState: DynamicIslandUiState,
    livePalette: app.lawnchair.dynamicisland.DynamicIslandPalette,
    offsetX: Float,
    offsetY: Float,
    compactWidth: Float,
    compactHeight: Float,
    expandedWidth: Float,
    expandedHeight: Float,
    horizontalPadding: Float,
    cornerRadius: Float,
    preset: DynamicIslandPositionPreset,
    autoDetectCutout: Boolean,
    style: DynamicIslandStyle,
    colorMode: DynamicIslandColorMode,
    dynamicMediaColor: Boolean,
    customAccentColor: Int,
    opacity: Float,
    motionPreset: DynamicIslandMotionPreset,
    bounciness: Float,
    speed: Float,
) {
    val context = LocalContext.current
    var previewMode by remember { mutableStateOf(IslandPreviewMode.MEDIA) }
    var previewExpanded by remember { mutableStateOf(false) }
    var previewMediaPlaying by remember { mutableStateOf(true) }
    var previewIndex by remember { mutableIntStateOf(0) }

    val sampleArtwork = remember { createSampleAlbumArtBitmap() }
    var sampleMediaColors by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(sampleArtwork) {
        sampleMediaColors = DynamicColorEngine.extractArtworkColors("preview_sample_art", sampleArtwork)
    }

    val sampleMedia = remember(sampleArtwork, previewMediaPlaying) {
        DynamicIslandItem.MediaItem(
            id = "preview_media",
            packageName = "com.spotify.music",
            timestampMs = System.currentTimeMillis(),
            contentIntent = null,
            title = "Midnight Horizon (120Hz Mix)",
            artist = "Neon Waves",
            album = "Expressive Sessions",
            appName = "YouTube Music",
            isPlaying = previewMediaPlaying,
            durationMs = 214_000L,
            positionMs = 78_000L,
            artwork = sampleArtwork,
            appIcon = null,
        )
    }
    val sampleMaps = remember {
        DynamicIslandItem.NavigationItem(
            id = "preview_nav",
            sbnKey = "preview_nav",
            packageName = "com.google.android.apps.maps",
            timestampMs = System.currentTimeMillis(),
            contentIntent = null,
            distanceText = "240 m",
            instruction = "Turn right onto Market St",
            etaText = "11 min",
            directionKind = NavigationDirectionKind.RIGHT,
            maneuverIcon = null,
            appIcon = null,
        )
    }
    val sampleDownload = remember {
        DynamicIslandItem.DownloadItem(
            id = "preview_dl",
            sbnKey = "preview_dl",
            packageName = "com.android.vending",
            timestampMs = System.currentTimeMillis(),
            contentIntent = null,
            title = "launchair-sam-release.apk",
            statusText = "18.4 MB / s • 12s left",
            progress = 68,
            maxProgress = 100,
            isIndeterminate = false,
            appIcon = null,
        )
    }
    val sampleWeather = remember {
        DynamicIslandItem.WeatherItem(
            id = "preview_weather",
            timestampMs = System.currentTimeMillis(),
            temperatureText = "23°",
            conditionText = "Partly Cloudy",
            highLowText = "H:26°C L:17°C",
            humidityText = "52%",
            rainChanceText = "10%",
            locationLabel = "San Francisco",
            weatherCode = 2,
            isDay = true,
        )
    }
    val sampleAlert = remember {
        DynamicIslandItem.NotificationItem(
            id = "preview_notif",
            sbnKey = "preview_notif",
            packageName = "com.whatsapp",
            timestampMs = System.currentTimeMillis(),
            contentIntent = null,
            appName = "Messages",
            senderOrTitle = "Alex Chen",
            messagePreview = "Dynamic Island looks super smooth at 120Hz on S24 Ultra!",
            appIcon = null,
            largeIconBitmap = null,
            actions = emptyList(),
        )
    }

    val previewCutout = remember {
        CutoutMetricsDp(
            hasTopCenterCutout = true,
            cutoutCenterXOffsetDp = 0f,
            cutoutTopDp = 12f,
            cutoutWidthDp = 24f,
            cutoutHeightDp = 24f,
            isLandscape = false,
            isFullscreenImmersive = false,
        )
    }

    val baseDims = DynamicIslandDimensions(
        offsetX = offsetX,
        offsetY = offsetY,
        compactWidth = compactWidth,
        compactHeight = compactHeight,
        expandedWidth = expandedWidth.coerceAtMost(348f),
        expandedHeight = expandedHeight.coerceAtMost(200f),
        horizontalPadding = horizontalPadding,
        cornerRadius = cornerRadius,
    )
    val effectiveDims = CutoutCalibrator.resolveEffectiveDimensions(
        base = baseDims,
        preset = preset,
        autoDetectCutout = autoDetectCutout,
        cutoutMetrics = previewCutout,
    )

    val previewItems: List<DynamicIslandItem> = when (previewMode) {
        IslandPreviewMode.LIVE -> liveUiState.activeQueue.ifEmpty { listOf(sampleMedia, sampleWeather) }
        IslandPreviewMode.MEDIA -> listOf(sampleMedia)
        IslandPreviewMode.SPLIT -> listOf(sampleMedia, sampleWeather, sampleMaps)
        IslandPreviewMode.MAPS -> listOf(sampleMaps)
        IslandPreviewMode.DOWNLOAD -> listOf(sampleDownload)
        IslandPreviewMode.WEATHER -> listOf(sampleWeather)
        IslandPreviewMode.NOTIFICATION -> listOf(sampleAlert)
    }
    val clampedIdx = previewIndex.coerceIn(0, (previewItems.size - 1).coerceAtLeast(0))
    val primary = previewItems.getOrNull(clampedIdx)
    val secondary = if (previewMode == IslandPreviewMode.SPLIT || previewMode == IslandPreviewMode.LIVE) {
        previewItems.firstOrNull { it.id != primary?.id }
    } else {
        null
    }

    val previewPalette = if (previewMode == IslandPreviewMode.LIVE && liveUiState.primaryItem != null) {
        livePalette
    } else {
        DynamicColorEngine.resolvePalette(
            context = context,
            style = style,
            colorMode = colorMode,
            customAccentColor = customAccentColor,
            dynamicMediaEnabled = dynamicMediaColor && primary is DynamicIslandItem.MediaItem,
            mediaSurfaceTint = sampleMediaColors?.first,
            mediaVibrantAccent = sampleMediaColors?.second,
            opacity = opacity,
        )
    }

    val previewState = DynamicIslandUiState(
        isEnabled = true,
        isExpanded = previewExpanded,
        isHiddenByFullscreenOrLandscape = false,
        primaryItem = primary,
        secondaryItem = secondary,
        activeQueue = previewItems,
        selectedIndex = clampedIdx,
        dimensions = effectiveDims,
        cutoutMetrics = previewCutout,
        style = style,
        colorMode = colorMode,
        dynamicMediaColor = dynamicMediaColor,
        customAccentColorInt = customAccentColor,
        opacity = opacity,
        motionPreset = motionPreset,
        bounciness = bounciness,
        animationSpeed = speed,
    )

    PreferenceGroup(heading = stringResource(id = R.string.preview_label)) {
        Surface(
            color = preferenceGroupColor(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Simulated Galaxy S24 Ultra top screen bezel with punch-hole camera cutout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(238.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1D2640),
                                    Color(0xFF2E2246),
                                    Color(0xFF152938),
                                ),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Simulated S24 Ultra front camera lens
                    Box(
                        modifier = Modifier
                            .offset(y = 12.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF06070A))
                            .border(1.5.dp, Color(0xFF1F2430), CircleShape),
                    )

                    Box(
                        modifier = Modifier
                            .offset(
                                x = effectiveDims.offsetX.coerceIn(-48f, 48f).dp,
                                y = effectiveDims.offsetY.coerceIn(0f, 52f).dp,
                            ),
                    ) {
                        DynamicIslandOverlayRoot(
                            uiState = previewState,
                            palette = previewPalette,
                            onSingleTap = { previewExpanded = !previewExpanded },
                            onLongPress = { previewExpanded = !previewExpanded },
                            onExpand = { previewExpanded = true },
                            onCollapse = { previewExpanded = false },
                            onHorizontalSwipe = { dir ->
                                if (previewItems.size > 1) {
                                    previewIndex = (clampedIdx + dir).mod(previewItems.size)
                                }
                            },
                            onPlayPause = { previewMediaPlaying = !previewMediaPlaying },
                            onNext = {
                                if (previewItems.size > 1) {
                                    previewIndex = (clampedIdx + 1).mod(previewItems.size)
                                }
                            },
                            onPrevious = {
                                if (previewItems.size > 1) {
                                    previewIndex = (clampedIdx - 1).mod(previewItems.size)
                                }
                            },
                            onSeek = { _, _ -> },
                            onOpenApp = { previewExpanded = !previewExpanded },
                            onDismiss = { previewExpanded = false },
                            onRefreshWeather = {},
                            onSecondaryTap = {
                                if (previewItems.size > 1) {
                                    previewIndex = (clampedIdx + 1).mod(previewItems.size)
                                }
                            },
                            onUserInteraction = {},
                            onCycleItem = { dir ->
                                if (previewItems.size > 1) {
                                    previewIndex = (clampedIdx + dir).mod(previewItems.size)
                                }
                            },
                        )
                    }

                    Text(
                        text = "Tap / Long-press / Swipe preview • S24 Ultra Cutout",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = previewExpanded,
                        onClick = { previewExpanded = !previewExpanded },
                        label = { Text(if (previewExpanded) "Collapse" else "Expand") },
                    )
                    IslandPreviewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = previewMode == mode,
                            onClick = {
                                previewMode = mode
                                previewIndex = 0
                            },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    PreferenceTemplate(
        title = { Text(text = title) },
        description = { Text(text = subtitle) },
        endWidget = {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        },
        onClick = onClick,
    )
}

@Composable
fun DynamicIslandAppFilterPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs2 = preferenceManager2()
    val filteredAppsAdapter = prefs2.dynamicIslandFilteredApps.getAdapter()
    val filterMode by prefs2.dynamicIslandAppFilterMode.getAdapter().state
    val apps by appsState()
    var query by remember { mutableStateOf("") }

    val distinctApps = remember(apps, query) {
        val uniqueByPackage = apps.distinctBy { it.key.componentName.packageName }
        if (query.isBlank()) {
            uniqueByPackage
        } else {
            uniqueByPackage.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.key.componentName.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    PreferenceLayout(
        label = stringResource(id = R.string.dynamic_island_app_filter_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = if (filterMode == DynamicIslandAppFilterMode.BLOCKLIST) {
                "Selected apps are hidden from Dynamic Island"
            } else {
                "Only selected apps appear in Dynamic Island"
            },
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search apps") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val currentSet = filteredAppsAdapter.state.value
            distinctApps.forEach { app ->
                val pkg = app.key.componentName.packageName
                val checked = pkg in currentSet
                PreferenceTemplate(
                    title = { Text(text = app.label) },
                    description = { Text(text = pkg) },
                    startWidget = {
                        Image(
                            bitmap = app.icon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                    },
                    endWidget = {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                val next = currentSet.toMutableSet()
                                if (isChecked) next.add(pkg) else next.remove(pkg)
                                filteredAppsAdapter.onChange(next)
                            },
                        )
                    },
                    onClick = {
                        val next = currentSet.toMutableSet()
                        if (checked) next.remove(pkg) else next.add(pkg)
                        filteredAppsAdapter.onChange(next)
                    },
                )
            }
        }
    }
}

private fun moduleDisplayName(type: DynamicIslandModuleType): String = when (type) {
    DynamicIslandModuleType.CALLS -> "Calls"
    DynamicIslandModuleType.NAVIGATION -> "Maps & Navigation"
    DynamicIslandModuleType.TIMERS -> "Timers & Stopwatch"
    DynamicIslandModuleType.MEDIA -> "Universal Media Player"
    DynamicIslandModuleType.DOWNLOADS -> "Downloads & Progress"
    DynamicIslandModuleType.NOTIFICATIONS -> "Notifications"
    DynamicIslandModuleType.SYSTEM -> "System Events"
    DynamicIslandModuleType.WEATHER -> "Weather"
}

private fun createSampleAlbumArtBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            128f,
            128f,
            intArrayOf(0xFF7C3AED.toInt(), 0xFFEC4899.toInt(), 0xFFF59E0B.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, 128f, 128f, paint)
    return bmp
}
