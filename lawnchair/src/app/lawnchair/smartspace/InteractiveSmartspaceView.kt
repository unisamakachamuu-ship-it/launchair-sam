@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.lawnchair.smartspace

import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.os.SystemClock
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.lawnchair.dynamicisland.DeviceStatusSnapshot
import app.lawnchair.dynamicisland.DynamicIslandController
import app.lawnchair.dynamicisland.DynamicIslandItem
import app.lawnchair.dynamicisland.NavigationDirectionKind
import app.lawnchair.dynamicisland.SmartspaceInteractiveState
import app.lawnchair.dynamicisland.SmartspaceThemeStyle
import app.lawnchair.dynamicisland.SystemEventKind
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.views.ComposeBottomSheet
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun InteractiveSmartspaceView(
    controller: DynamicIslandController,
    previewMode: Boolean,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val state by controller.smartspaceState.collectAsState()
    val isDarkWorkspaceText = remember(context) {
        Themes.getAttrBoolean(context, R.attr.isWorkspaceDarkText)
    }

    var isExpanded by remember { mutableStateOf(false) }
    var lastSlideDirection by remember { mutableIntStateOf(1) }
    var previousSlideIndex by remember { mutableIntStateOf(0) }
    var dialogReplyItem by remember { mutableStateOf<DynamicIslandItem.NotificationItem?>(null) }
    var dialogWeatherItem by remember { mutableStateOf<DynamicIslandItem.WeatherItem?>(null) }

    val (dayLabel, timeLabel) = rememberLiveDayAndTime(
        context = context,
        isScreenInteractive = state.isScreenInteractive,
    )

    LaunchedEffect(state.clampedSlideIndex) {
        if (state.clampedSlideIndex != previousSlideIndex) {
            lastSlideDirection = if (state.clampedSlideIndex > previousSlideIndex) 1 else -1
            previousSlideIndex = state.clampedSlideIndex
        }
    }

    LaunchedEffect(state.isScreenInteractive) {
        if (!state.isScreenInteractive) {
            isExpanded = false
        }
    }

    val previewSampleQueue = remember(previewMode, state.activeQueue) {
        if (previewMode && state.activeQueue.isEmpty()) {
            listOf(createPreviewSampleItem())
        } else {
            state.activeQueue
        }
    }
    val totalSlides = 1 + previewSampleQueue.size
    val slideIndex = state.clampedSlideIndex.coerceIn(0, totalSlides - 1)
    val activeItem = if (slideIndex == 0) null else previewSampleQueue.getOrNull(slideIndex - 1)

    val openReplyFlow: (DynamicIslandItem.NotificationItem) -> Unit = { notifItem ->
        isExpanded = false
        val launcher = findLauncherContext(context)
        if (launcher != null) {
            ComposeBottomSheet.show(launcher) {
                InlineReplySheetContent(
                    item = notifItem,
                    onSendReply = { text -> controller.sendNotificationReply(notifItem, text) },
                    onOpenApp = {
                        close(true)
                        controller.openItemApp(notifItem)
                    },
                    onDismiss = { close(true) },
                )
            }
        } else {
            dialogReplyItem = notifItem
        }
    }

    val openWeatherFlow: (DynamicIslandItem.WeatherItem) -> Unit = { weather ->
        isExpanded = false
        val launcher = findLauncherContext(context)
        if (launcher != null) {
            ComposeBottomSheet.show(launcher) {
                WeatherDetailSheetContent(
                    item = weather,
                    onRefresh = { controller.weatherCollector.refreshWeather(force = true) },
                    onDismiss = { close(true) },
                )
            }
        } else {
            dialogWeatherItem = weather
        }
    }

    val isMinimalTheme = state.themeStyle == SmartspaceThemeStyle.MINIMAL
    val mediaActive = activeItem is DynamicIslandItem.MediaItem ||
        (slideIndex == 0 && previewSampleQueue.any { it is DynamicIslandItem.MediaItem && it.isPlaying })

    val targetCardColor = when {
        isMinimalTheme -> Color.Transparent
        mediaActive && state.mediaSurfaceTint != null -> {
            val mediaColor = Color(state.mediaSurfaceTint!!)
            if (isDarkWorkspaceText) {
                Color(ColorUtils.blendARGB(Color.White.toArgb(), mediaColor.toArgb(), 0.26f)).copy(alpha = 0.88f)
            } else {
                Color(ColorUtils.blendARGB(Color(0xFF141820).toArgb(), mediaColor.toArgb(), 0.55f)).copy(alpha = 0.82f)
            }
        }
        isDarkWorkspaceText -> Color.White.copy(alpha = 0.74f)
        else -> Color(0xFF12161E).copy(alpha = 0.58f)
    }

    val animatedCardColor by animateColorAsState(
        targetValue = targetCardColor,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "smartspace_card_bg",
    )

    val defaultAccent = MaterialTheme.colorScheme.primary
    val animatedAccent by animateColorAsState(
        targetValue = if (mediaActive && state.mediaVibrantAccent != null) {
            Color(state.mediaVibrantAccent!!)
        } else {
            defaultAccent
        },
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "smartspace_accent",
    )

    val primaryTextColor = if (isDarkWorkspaceText) Color(0xFF14181F) else Color.White
    val secondaryTextColor = if (isDarkWorkspaceText) Color(0xFF3A434F) else Color.White.copy(alpha = 0.82f)
    val borderColor = when {
        isMinimalTheme -> Color.Transparent
        isDarkWorkspaceText -> Color.Black.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val minimalTextShadow = if (isMinimalTheme) {
        Shadow(
            color = if (isDarkWorkspaceText) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.65f),
            offset = Offset(0.5f, 1.2f),
            blurRadius = 3.5f,
        )
    } else {
        null
    }

    val compactChevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 180f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "smartspace_chevron_rot",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {
                    when (activeItem) {
                        is DynamicIslandItem.WeatherItem -> openWeatherFlow(activeItem)
                        null -> {
                            val weather = state.weatherItem
                            if (weather != null) openWeatherFlow(weather) else openCalendarApp(context)
                        }
                        else -> controller.openItemApp(activeItem)
                    }
                },
                onLongClick = { onOpenOptions() },
            )
            .pointerInput(totalSlides, state.expandGestureEnabled) {
                val thresholdPx = with(density) { 28.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    var lastPos = down.position
                    var dxTotal = 0f
                    var dyTotal = 0f
                    var handled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.position - lastPos
                        lastPos = change.position
                        dxTotal += delta.x
                        dyTotal += delta.y

                        if (!handled && abs(dyTotal) > thresholdPx && abs(dyTotal) > abs(dxTotal) * 1.15f) {
                            if (dyTotal > 0f && state.expandGestureEnabled) {
                                isExpanded = true
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                change.consume()
                                handled = true
                            }
                        } else if (!handled && totalSlides > 1 && abs(dxTotal) > thresholdPx && abs(dxTotal) > abs(dyTotal) * 1.15f) {
                            lastSlideDirection = if (dxTotal < 0f) 1 else -1
                            controller.cycleSmartspaceItem(lastSlideDirection, view)
                            change.consume()
                            handled = true
                        }
                    }
                }
            },
        verticalArrangement = Arrangement.Center,
    ) {
        // Compact 18dp control strip: fits even tight workspace cells cleanly without clipping
        SmartspaceTopMicroBar(
            slideIndex = slideIndex,
            totalSlides = totalSlides,
            activeCount = previewSampleQueue.size,
            notifCount = previewSampleQueue.count { it is DynamicIslandItem.NotificationItem },
            dayLabel = dayLabel,
            timeLabel = timeLabel,
            primaryTextColor = primaryTextColor,
            secondaryTextColor = secondaryTextColor,
            accentColor = animatedAccent,
            textShadow = minimalTextShadow,
            expandEnabled = state.expandGestureEnabled,
            chevronRotation = compactChevronRotation,
            onDateClick = { openCalendarApp(context) },
            onCyclePrev = {
                lastSlideDirection = -1
                controller.cycleSmartspaceItem(-1, view)
            },
            onCycleNext = {
                lastSlideDirection = 1
                controller.cycleSmartspaceItem(1, view)
            },
            onToggleExpand = {
                isExpanded = !isExpanded
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            },
            onClearNotifications = { controller.clearAllNotifications() },
        )

        Spacer(modifier = Modifier.height(2.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = if (isMinimalTheme) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
            color = animatedCardColor,
            border = if (isMinimalTheme) null else BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            AnimatedContent(
                targetState = slideIndex to activeItem,
                transitionSpec = {
                    val dir = lastSlideDirection
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> dir * (fullWidth / 5) },
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                    ) + fadeIn(tween(200))) togetherWith (
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> -dir * (fullWidth / 6) },
                            animationSpec = tween(150),
                        ) + fadeOut(tween(140))
                        ) using SizeTransform(clip = false)
                },
                label = "smartspace_slide_pager",
            ) { (_, item) ->
                if (item == null) {
                    StatusOverviewCompactSlide(
                        dayLabel = dayLabel,
                        timeLabel = timeLabel,
                        weatherItem = state.weatherItem,
                        deviceStatus = state.deviceStatus,
                        activeCount = previewSampleQueue.size,
                        isMinimalTheme = isMinimalTheme,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        textShadow = minimalTextShadow,
                        onWeatherClick = { state.weatherItem?.let(openWeatherFlow) ?: controller.weatherCollector.refreshWeather(force = true) },
                        onDateClick = { openCalendarApp(context) },
                        onOpenLive = {
                            if (totalSlides > 1) {
                                lastSlideDirection = 1
                                controller.selectSmartspaceSlide(1, view)
                            }
                        },
                    )
                } else {
                    when (item) {
                        is DynamicIslandItem.MediaItem -> MediaSmartspaceCardContent(
                            item = item,
                            isMinimalTheme = isMinimalTheme,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onTogglePlayPause = { controller.mediaCollector.togglePlayPause(item) },
                            onPrev = { controller.mediaCollector.skipPrevious(item) },
                            onNext = { controller.mediaCollector.skipNext(item) },
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.NotificationItem -> NotificationSmartspaceCardContent(
                            item = item,
                            inlineReplyEnabled = state.inlineReplyEnabled,
                            isMinimalTheme = isMinimalTheme,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onReplyClick = { openReplyFlow(item) },
                            onDismissClick = { controller.dismissSmartspaceNotification(item) },
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.NavigationItem -> NavigationSmartspaceCardContent(
                            item = item,
                            isScreenInteractive = state.isScreenInteractive,
                            isMinimalTheme = isMinimalTheme,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.DownloadItem -> DownloadSmartspaceCardContent(
                            item = item,
                            isScreenInteractive = state.isScreenInteractive,
                            isMinimalTheme = isMinimalTheme,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.WeatherItem -> WeatherSmartspaceCardContent(
                            item = item,
                            isMinimalTheme = isMinimalTheme,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onClick = { openWeatherFlow(item) },
                        )
                        is DynamicIslandItem.CallItem -> CallSmartspaceCardContent(
                            item = item,
                            isScreenInteractive = state.isScreenInteractive,
                            primaryTextColor = primaryTextColor,
                            textShadow = minimalTextShadow,
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.TimerItem -> TimerSmartspaceCardContent(
                            item = item,
                            isScreenInteractive = state.isScreenInteractive,
                            primaryTextColor = primaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onOpenApp = { controller.openItemApp(item) },
                        )
                        is DynamicIslandItem.SystemEventItem -> SystemSmartspaceCardContent(
                            item = item,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = animatedAccent,
                            textShadow = minimalTextShadow,
                            onDismissClick = { controller.dismissItem(item) },
                        )
                    }
                }
            }
        }
    }

    if (isExpanded) {
        Popup(
            alignment = Alignment.TopCenter,
            offset = IntOffset(0, with(density) { 4.dp.roundToPx() }),
            onDismissRequest = { isExpanded = false },
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
        ) {
            ExpandedSmartspacePopupCard(
                dayLabel = dayLabel,
                timeLabel = timeLabel,
                state = state,
                previewQueue = previewSampleQueue,
                slideIndex = slideIndex,
                activeItem = activeItem,
                accentColor = animatedAccent,
                onSelectSlide = { idx ->
                    controller.selectSmartspaceSlide(idx, view)
                },
                onCollapse = { isExpanded = false },
                onDateClick = {
                    isExpanded = false
                    openCalendarApp(context)
                },
                onRefreshWeather = { controller.weatherCollector.refreshWeather(force = true) },
                onOpenApp = { item ->
                    isExpanded = false
                    controller.openItemApp(item)
                },
                onReply = openReplyFlow,
                onDismissItem = { item ->
                    if (item is DynamicIslandItem.NotificationItem) {
                        controller.dismissSmartspaceNotification(item)
                    } else {
                        controller.dismissItem(item)
                    }
                },
                onMediaPlayPause = { controller.mediaCollector.togglePlayPause(it) },
                onMediaPrev = { controller.mediaCollector.skipPrevious(it) },
                onMediaNext = { controller.mediaCollector.skipNext(it) },
            )
        }
    }

    dialogReplyItem?.let { notif ->
        Dialog(onDismissRequest = { dialogReplyItem = null }) {
            LawnchairTheme {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    InlineReplySheetContent(
                        item = notif,
                        onSendReply = { text -> controller.sendNotificationReply(notif, text) },
                        onOpenApp = {
                            dialogReplyItem = null
                            controller.openItemApp(notif)
                        },
                        onDismiss = { dialogReplyItem = null },
                    )
                }
            }
        }
    }

    dialogWeatherItem?.let { weather ->
        Dialog(onDismissRequest = { dialogWeatherItem = null }) {
            LawnchairTheme {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    WeatherDetailSheetContent(
                        item = weather,
                        onRefresh = { controller.weatherCollector.refreshWeather(force = true) },
                        onDismiss = { dialogWeatherItem = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartspaceTopMicroBar(
    slideIndex: Int,
    totalSlides: Int,
    activeCount: Int,
    notifCount: Int,
    dayLabel: String,
    timeLabel: String,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    expandEnabled: Boolean,
    chevronRotation: Float,
    onDateClick: () -> Unit,
    onCyclePrev: () -> Unit,
    onCycleNext: () -> Unit,
    onToggleExpand: () -> Unit,
    onClearNotifications: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val leftText = if (slideIndex == 0) {
            if (activeCount > 0) "$activeCount active · Swipe" else dayLabel
        } else {
            "$dayLabel · $timeLabel"
        }

        Text(
            text = leftText,
            style = compactTextStyle(
                color = if (slideIndex == 0 && activeCount > 0) accentColor else secondaryTextColor,
                fontSize = 11f,
                fontWeight = FontWeight.SemiBold,
                shadow = textShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(6.dp))
                .clickable { onDateClick() },
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (notifCount > 1) {
                Text(
                    text = "Clear",
                    style = compactTextStyle(
                        color = secondaryTextColor,
                        fontSize = 10.5f,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClearNotifications() }
                        .padding(horizontal = 4.dp),
                )
            }

            if (totalSlides > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(primaryTextColor.copy(alpha = 0.08f))
                        .padding(horizontal = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous slide",
                        tint = primaryTextColor,
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .clickable { onCyclePrev() },
                    )
                    Text(
                        text = "${slideIndex + 1}/$totalSlides",
                        style = compactTextStyle(
                            color = secondaryTextColor,
                            fontSize = 10.5f,
                            fontWeight = FontWeight.SemiBold,
                            shadow = textShadow,
                        ),
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next slide",
                        tint = primaryTextColor,
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .clickable { onCycleNext() },
                    )
                }
            }

            if (expandEnabled) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(primaryTextColor.copy(alpha = 0.08f))
                        .clickable { onToggleExpand() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand Smartspace",
                        tint = primaryTextColor,
                        modifier = Modifier
                            .size(14.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusOverviewCompactSlide(
    dayLabel: String,
    timeLabel: String,
    weatherItem: DynamicIslandItem.WeatherItem?,
    deviceStatus: DeviceStatusSnapshot,
    activeCount: Int,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onWeatherClick: () -> Unit,
    onDateClick: () -> Unit,
    onOpenLive: () -> Unit,
) {
    val chipFill = if (isMinimalTheme) Color.Transparent else primaryTextColor.copy(alpha = 0.07f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isMinimalTheme) 4.dp else 11.dp,
                vertical = 3.dp,
            ),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        // Row 1: Day + Live Time (+ quick Live pill when active items wait on next slide)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onDateClick() },
            ) {
                Text(
                    text = dayLabel,
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 13.5f,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "·",
                    style = compactTextStyle(
                        color = secondaryTextColor,
                        fontSize = 13.5f,
                        fontWeight = FontWeight.Bold,
                        shadow = textShadow,
                    ),
                )
                Text(
                    text = timeLabel,
                    style = compactTextStyle(
                        color = accentColor,
                        fontSize = 13.5f,
                        fontWeight = FontWeight.Bold,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                )
            }

            if (activeCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (isMinimalTheme) 0.14f else 0.18f))
                        .clickable { onOpenLive() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "$activeCount live",
                        style = compactTextStyle(
                            color = primaryTextColor,
                            fontSize = 10.5f,
                            fontWeight = FontWeight.SemiBold,
                            shadow = textShadow,
                        ),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = primaryTextColor,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        // Row 2: Weather + Signal Strength + Battery % with icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Weather chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(chipFill)
                    .clickable { onWeatherClick() }
                    .padding(horizontal = if (isMinimalTheme) 0.dp else 6.dp, vertical = 2.dp),
            ) {
                Icon(
                    imageVector = if (weatherItem != null) {
                        weatherIconFor(weatherItem.weatherCode, weatherItem.isDay)
                    } else {
                        Icons.Rounded.WbSunny
                    },
                    contentDescription = "Weather",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (weatherItem != null) {
                        "${weatherItem.temperatureText} ${weatherItem.conditionText}"
                    } else {
                        "Weather"
                    },
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 11.5f,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Signal Strength chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(chipFill)
                    .padding(horizontal = if (isMinimalTheme) 0.dp else 6.dp, vertical = 2.dp),
            ) {
                SignalStrengthIcon(
                    bars = deviceStatus.signalBars,
                    isConnected = deviceStatus.isConnected,
                    activeColor = if (deviceStatus.isConnected) accentColor else secondaryTextColor,
                    inactiveColor = secondaryTextColor.copy(alpha = 0.35f),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = deviceStatus.signalLabel,
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 11.5f,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                )
            }

            // Battery % chip
            val batteryColor = when {
                deviceStatus.isCharging -> Color(0xFF22C55E)
                deviceStatus.batteryPercent <= 15 -> Color(0xFFEF4444)
                else -> accentColor
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(chipFill)
                    .padding(horizontal = if (isMinimalTheme) 0.dp else 6.dp, vertical = 2.dp),
            ) {
                BatteryGaugeIcon(
                    percent = deviceStatus.batteryPercent,
                    isCharging = deviceStatus.isCharging,
                    fillColor = batteryColor,
                    outlineColor = primaryTextColor.copy(alpha = 0.78f),
                    modifier = Modifier.size(width = 16.dp, height = 11.dp),
                )
                Text(
                    text = "${deviceStatus.batteryPercent}%",
                    style = compactTextStyle(
                        color = if (deviceStatus.isCharging) batteryColor else primaryTextColor,
                        fontSize = 11.5f,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MediaSmartspaceCardContent(
    item: DynamicIslandItem.MediaItem,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = if (isMinimalTheme) 4.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.artwork,
            icon = item.appIcon,
            fallbackIcon = Icons.Rounded.MusicNote,
            accentColor = accentColor,
            size = 36,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = item.title.ifBlank { item.appName },
                style = compactTextStyle(
                    color = primaryTextColor,
                    fontSize = 12.5f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = item.artist.ifBlank { item.appName },
                style = compactTextStyle(
                    color = secondaryTextColor,
                    fontSize = 11f,
                    fontWeight = FontWeight.Normal,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.durationMs > 0L) {
                Spacer(modifier = Modifier.height(3.dp))
                val rawProgress = (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = rawProgress,
                    animationSpec = tween(250),
                    label = "media_progress",
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = accentColor,
                    trackColor = primaryTextColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(CircleShape),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier.size(26.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = primaryTextColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable { onTogglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (item.isPlaying) "Pause" else "Play",
                    tint = contrastTextColorFor(accentColor),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(26.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = primaryTextColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NotificationSmartspaceCardContent(
    item: DynamicIslandItem.NotificationItem,
    inlineReplyEnabled: Boolean,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onReplyClick: () -> Unit,
    onDismissClick: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val hasReplyAction = inlineReplyEnabled &&
        item.actions.any { it.hasRemoteInput && it.actionIntent != null }
    val firstQuickAction = if (!hasReplyAction) {
        item.actions.firstOrNull { !it.hasRemoteInput && it.actionIntent != null }
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = if (isMinimalTheme) 4.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.largeIconBitmap,
            icon = item.appIcon,
            fallbackIcon = Icons.Rounded.Notifications,
            accentColor = accentColor,
            size = 36,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.senderOrTitle,
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 12.5f,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = "· ${item.appName}",
                    style = compactTextStyle(
                        color = secondaryTextColor,
                        fontSize = 10.5f,
                        fontWeight = FontWeight.Normal,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.messagePreview,
                style = compactTextStyle(
                    color = secondaryTextColor,
                    fontSize = 11.5f,
                    fontWeight = FontWeight.Normal,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (hasReplyAction) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onReplyClick() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = "Reply",
                            tint = contrastTextColorFor(accentColor),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Reply",
                            style = compactTextStyle(
                                color = contrastTextColorFor(accentColor),
                                fontSize = 11f,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            } else if (firstQuickAction != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { runCatching { firstQuickAction.actionIntent?.send() } },
                ) {
                    Text(
                        text = firstQuickAction.title.toString(),
                        style = compactTextStyle(
                            color = primaryTextColor,
                            fontSize = 11f,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            IconButton(
                onClick = onDismissClick,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun NavigationSmartspaceCardContent(
    item: DynamicIslandItem.NavigationItem,
    isScreenInteractive: Boolean,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onOpenApp: () -> Unit,
) {
    val navGreen = Color(0xFF10B981)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = if (isMinimalTheme) 4.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedNavigationBadge(
            directionKind = item.directionKind,
            maneuverIcon = item.maneuverIcon,
            isScreenInteractive = isScreenInteractive,
            accentColor = navGreen,
            size = 36,
        )

        AnimatedContent(
            targetState = "${item.distanceText}|${item.instruction}|${item.etaText}",
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier.weight(1f),
            label = "nav_text_anim",
        ) { _ ->
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.distanceText.isNotBlank()) {
                        Text(
                            text = item.distanceText,
                            style = compactTextStyle(
                                color = navGreen,
                                fontSize = 13f,
                                fontWeight = FontWeight.Bold,
                                shadow = textShadow,
                            ),
                            maxLines = 1,
                        )
                    }
                    if (item.etaText.isNotBlank()) {
                        Text(
                            text = item.etaText,
                            style = compactTextStyle(
                                color = secondaryTextColor,
                                fontSize = 11f,
                                fontWeight = FontWeight.Medium,
                                shadow = textShadow,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = item.instruction.ifBlank { "Turn-by-turn navigation active" },
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 12f,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DownloadSmartspaceCardContent(
    item: DynamicIslandItem.DownloadItem,
    isScreenInteractive: Boolean,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onOpenApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = if (isMinimalTheme) 4.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedDownloadBadge(
            progressFraction = if (item.isIndeterminate) null else (item.percent / 100f).coerceIn(0f, 1f),
            isScreenInteractive = isScreenInteractive,
            accentColor = accentColor,
            size = 36,
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 12.5f,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!item.isIndeterminate) {
                    Text(
                        text = "${item.percent}%",
                        style = compactTextStyle(
                            color = accentColor,
                            fontSize = 11.5f,
                            fontWeight = FontWeight.Bold,
                            shadow = textShadow,
                        ),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (item.statusText.isNotBlank()) {
                Text(
                    text = item.statusText,
                    style = compactTextStyle(
                        color = secondaryTextColor,
                        fontSize = 10.5f,
                        fontWeight = FontWeight.Normal,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            AnimatedDownloadProgressBar(
                percent = if (item.isIndeterminate) null else item.percent,
                isScreenInteractive = isScreenInteractive,
                accentColor = accentColor,
                trackColor = primaryTextColor.copy(alpha = 0.16f),
                heightDp = 3f,
            )
        }
    }
}

@Composable
private fun WeatherSmartspaceCardContent(
    item: DynamicIslandItem.WeatherItem,
    isMinimalTheme: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onClick() }
            .padding(horizontal = if (isMinimalTheme) 4.dp else 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = weatherIconFor(item.weatherCode, item.isDay),
                contentDescription = item.conditionText,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${item.temperatureText} · ${item.conditionText}",
                style = compactTextStyle(
                    color = primaryTextColor,
                    fontSize = 13f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(
                item.highLowText.takeIf { it.isNotBlank() },
                item.rainChanceText.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifEmpty { item.locationLabel }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = compactTextStyle(
                        color = secondaryTextColor,
                        fontSize = 11f,
                        fontWeight = FontWeight.Normal,
                        shadow = textShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CallSmartspaceCardContent(
    item: DynamicIslandItem.CallItem,
    isScreenInteractive: Boolean,
    primaryTextColor: Color,
    textShadow: Shadow?,
    onOpenApp: () -> Unit,
) {
    var nowElapsed by remember(item.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.id, item.isChronometerRunning, isScreenInteractive) {
        while (item.isChronometerRunning && isScreenInteractive) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }

    val callAccent = if (item.isIncoming) Color(0xFF10B981) else Color(0xFF22C55E)
    val durationLabel = if (item.isChronometerRunning && item.baseElapsedRealtimeMs > 0L) {
        formatElapsedTime((nowElapsed - item.baseElapsedRealtimeMs).coerceAtLeast(0L))
    } else {
        item.statusText
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.avatarBitmap,
            icon = null,
            fallbackIcon = Icons.Rounded.Call,
            accentColor = callAccent,
            size = 36,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.callerName,
                style = compactTextStyle(
                    color = primaryTextColor,
                    fontSize = 12.5f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = durationLabel,
                style = compactTextStyle(
                    color = callAccent,
                    fontSize = 11.5f,
                    fontWeight = FontWeight.Bold,
                    shadow = textShadow,
                ),
                maxLines = 1,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item.actions.take(2).forEach { action ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = callAccent.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { runCatching { action.actionIntent?.send() } },
                ) {
                    Text(
                        text = action.title.toString(),
                        style = compactTextStyle(
                            color = primaryTextColor,
                            fontSize = 11f,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerSmartspaceCardContent(
    item: DynamicIslandItem.TimerItem,
    isScreenInteractive: Boolean,
    primaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onOpenApp: () -> Unit,
) {
    var nowEpochMs by remember(item.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(item.id, item.isPaused, isScreenInteractive) {
        while (!item.isPaused && isScreenInteractive) {
            nowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val remainingText = if (item.isPaused) {
        item.subText.ifBlank { "Paused" }
    } else if (item.isCountdown) {
        formatElapsedTime((item.targetOrBaseTimeMs - nowEpochMs).coerceAtLeast(0L))
    } else {
        formatElapsedTime((nowEpochMs - item.targetOrBaseTimeMs).coerceAtLeast(0L))
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = null,
            icon = null,
            fallbackIcon = Icons.Rounded.Timer,
            accentColor = accentColor,
            size = 34,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = compactTextStyle(
                    color = primaryTextColor,
                    fontSize = 12f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = remainingText,
                style = compactTextStyle(
                    color = accentColor,
                    fontSize = 13f,
                    fontWeight = FontWeight.Bold,
                    shadow = textShadow,
                ),
                maxLines = 1,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item.actions.take(2).forEach { action ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { runCatching { action.actionIntent?.send() } },
                ) {
                    Text(
                        text = action.title.toString(),
                        style = compactTextStyle(
                            color = primaryTextColor,
                            fontSize = 11f,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemSmartspaceCardContent(
    item: DynamicIslandItem.SystemEventItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    textShadow: Shadow?,
    onDismissClick: () -> Unit,
) {
    val iconColor = when (item.kind) {
        SystemEventKind.CHARGING -> Color(0xFF22C55E)
        SystemEventKind.BATTERY_LOW -> Color(0xFFEF4444)
        else -> accentColor
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = null,
            icon = null,
            fallbackIcon = systemIconFor(item.kind),
            accentColor = iconColor,
            size = 34,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = compactTextStyle(
                    color = primaryTextColor,
                    fontSize = 12.5f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                style = compactTextStyle(
                    color = secondaryTextColor,
                    fontSize = 11f,
                    fontWeight = FontWeight.Normal,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (item.badgeText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconColor.copy(alpha = 0.2f),
            ) {
                Text(
                    text = item.badgeText,
                    style = compactTextStyle(
                        color = primaryTextColor,
                        fontSize = 11f,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }

        IconButton(
            onClick = onDismissClick,
            modifier = Modifier.size(24.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = secondaryTextColor,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun ExpandedSmartspacePopupCard(
    dayLabel: String,
    timeLabel: String,
    state: SmartspaceInteractiveState,
    previewQueue: List<DynamicIslandItem>,
    slideIndex: Int,
    activeItem: DynamicIslandItem?,
    accentColor: Color,
    onSelectSlide: (Int) -> Unit,
    onCollapse: () -> Unit,
    onDateClick: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenApp: (DynamicIslandItem) -> Unit,
    onReply: (DynamicIslandItem.NotificationItem) -> Unit,
    onDismissItem: (DynamicIslandItem) -> Unit,
    onMediaPlayPause: (DynamicIslandItem.MediaItem) -> Unit,
    onMediaPrev: (DynamicIslandItem.MediaItem) -> Unit,
    onMediaNext: (DynamicIslandItem.MediaItem) -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    var dragUpAccum by remember { mutableFloatStateOf(0f) }

    LawnchairTheme {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(tween(180)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(130)),
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { dragUpAccum = 0f },
                            onVerticalDrag = { _, delta -> dragUpAccum += delta },
                            onDragEnd = {
                                if (dragUpAccum < -40f) {
                                    onCollapse()
                                }
                            },
                        )
                    },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header: Day + Live Clock + Status + Collapse
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onDateClick() },
                        ) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SignalStrengthIcon(
                                        bars = state.deviceStatus.signalBars,
                                        isConnected = state.deviceStatus.isConnected,
                                        activeColor = accentColor,
                                        inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "${state.deviceStatus.signalLabel} ${state.deviceStatus.signalBars}/4",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            val batColor = if (state.deviceStatus.isCharging) Color(0xFF22C55E) else accentColor
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    BatteryGaugeIcon(
                                        percent = state.deviceStatus.batteryPercent,
                                        isCharging = state.deviceStatus.isCharging,
                                        fillColor = batColor,
                                        outlineColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(width = 18.dp, height = 12.dp),
                                    )
                                    Text(
                                        text = if (state.deviceStatus.isCharging && state.deviceStatus.chargeWatts >= 2f) {
                                            "${state.deviceStatus.batteryPercent}% · ${state.deviceStatus.chargeWatts.roundToInt()}W"
                                        } else {
                                            "${state.deviceStatus.batteryPercent}%"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            IconButton(
                                onClick = onCollapse,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Collapse",
                                )
                            }
                        }
                    }

                    // Slide Selector Pills when multiple slides are active
                    if (previewQueue.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = slideIndex == 0,
                                onClick = { onSelectSlide(0) },
                                label = { Text("Overview") },
                            )
                            previewQueue.forEachIndexed { idx, qItem ->
                                val targetSlide = idx + 1
                                val chipLabel = when (qItem) {
                                    is DynamicIslandItem.MediaItem -> qItem.title.ifBlank { "Media" }.take(14)
                                    is DynamicIslandItem.NotificationItem -> qItem.senderOrTitle.take(14)
                                    is DynamicIslandItem.NavigationItem -> "Maps"
                                    is DynamicIslandItem.DownloadItem -> "Download ${qItem.percent}%"
                                    is DynamicIslandItem.CallItem -> qItem.callerName.take(14)
                                    is DynamicIslandItem.TimerItem -> qItem.label.take(14)
                                    is DynamicIslandItem.WeatherItem -> qItem.temperatureText
                                    is DynamicIslandItem.SystemEventItem -> qItem.title.take(14)
                                }
                                FilterChip(
                                    selected = slideIndex == targetSlide,
                                    onClick = { onSelectSlide(targetSlide) },
                                    label = { Text(chipLabel, maxLines = 1) },
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Expanded Card Body
                    when (activeItem) {
                        null -> {
                            val w = state.weatherItem
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (w != null) weatherIconFor(w.weatherCode, w.isDay) else Icons.Rounded.WbSunny,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (w != null) "${w.temperatureText} · ${w.conditionText}" else "Weather unavailable",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (w != null) {
                                            Text(
                                                text = listOfNotNull(
                                                    w.locationLabel.takeIf { it.isNotBlank() },
                                                    w.highLowText.takeIf { it.isNotBlank() },
                                                    w.rainChanceText.takeIf { it.isNotBlank() }?.let { "Rain $it" },
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = onRefreshWeather) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh weather",
                                        )
                                    }
                                }
                            }
                        }
                        is DynamicIslandItem.MediaItem -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ArtworkOrAppBadge(
                                        bitmap = activeItem.artwork,
                                        icon = activeItem.appIcon,
                                        fallbackIcon = Icons.Rounded.MusicNote,
                                        accentColor = accentColor,
                                        size = 54,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeItem.title.ifBlank { activeItem.appName },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(),
                                        )
                                        Text(
                                            text = activeItem.artist.ifBlank { activeItem.appName },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    TextButton(onClick = { onOpenApp(activeItem) }) {
                                        Text("Open")
                                    }
                                }
                                if (activeItem.durationMs > 0L) {
                                    val fraction = (activeItem.positionMs.toFloat() / activeItem.durationMs.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        color = accentColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { onMediaPrev(activeItem) }) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                                    }
                                    FilledTonalButton(onClick = { onMediaPlayPause(activeItem) }) {
                                        Icon(
                                            imageVector = if (activeItem.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (activeItem.isPlaying) "Pause" else "Play",
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (activeItem.isPlaying) "Pause" else "Play")
                                    }
                                    IconButton(onClick = { onMediaNext(activeItem) }) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                                    }
                                }
                            }
                        }
                        is DynamicIslandItem.NotificationItem -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ArtworkOrAppBadge(
                                        bitmap = activeItem.largeIconBitmap,
                                        icon = activeItem.appIcon,
                                        fallbackIcon = Icons.Rounded.Notifications,
                                        accentColor = accentColor,
                                        size = 44,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeItem.senderOrTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = activeItem.appName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDismissItem(activeItem) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                                    }
                                }
                                Text(
                                    text = activeItem.messagePreview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                ) {
                                    if (state.inlineReplyEnabled && activeItem.actions.any { it.hasRemoteInput && it.actionIntent != null }) {
                                        Button(onClick = { onReply(activeItem) }) {
                                            Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reply")
                                        }
                                    }
                                    FilledTonalButton(onClick = { onOpenApp(activeItem) }) {
                                        Text("Open ${activeItem.appName}")
                                    }
                                }
                            }
                        }
                        is DynamicIslandItem.NavigationItem -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenApp(activeItem) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AnimatedNavigationBadge(
                                    directionKind = activeItem.directionKind,
                                    maneuverIcon = activeItem.maneuverIcon,
                                    isScreenInteractive = state.isScreenInteractive,
                                    accentColor = Color(0xFF10B981),
                                    size = 50,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeItem.distanceText.ifBlank { "Navigating" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF10B981),
                                    )
                                    Text(
                                        text = activeItem.instruction,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (activeItem.etaText.isNotBlank()) {
                                        Text(
                                            text = activeItem.etaText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        is DynamicIslandItem.DownloadItem -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AnimatedDownloadBadge(
                                        progressFraction = if (activeItem.isIndeterminate) null else (activeItem.percent / 100f).coerceIn(0f, 1f),
                                        isScreenInteractive = state.isScreenInteractive,
                                        accentColor = accentColor,
                                        size = 46,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeItem.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = activeItem.statusText.ifBlank { "Downloading..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!activeItem.isIndeterminate) {
                                        Text(
                                            text = "${activeItem.percent}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor,
                                        )
                                    }
                                }
                                AnimatedDownloadProgressBar(
                                    percent = if (activeItem.isIndeterminate) null else activeItem.percent,
                                    isScreenInteractive = state.isScreenInteractive,
                                    accentColor = accentColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    heightDp = 6f,
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenApp(activeItem) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Tap to open",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                TextButton(onClick = { onOpenApp(activeItem) }) {
                                    Text("Open")
                                }
                            }
                        }
                    }

                    Text(
                        text = "Swipe up or tap outside to collapse",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedNavigationBadge(
    directionKind: NavigationDirectionKind,
    maneuverIcon: Bitmap?,
    isScreenInteractive: Boolean,
    accentColor: Color,
    size: Int,
) {
    val (nudgeX, nudgeY) = when (directionKind) {
        NavigationDirectionKind.LEFT, NavigationDirectionKind.SLIGHT_LEFT -> -2.5f to 0f
        NavigationDirectionKind.RIGHT, NavigationDirectionKind.SLIGHT_RIGHT -> 2.5f to 0f
        else -> 0f to -2.5f
    }

    val phase = if (isScreenInteractive) {
        val transition = rememberInfiniteTransition(label = "nav_pulse")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(950, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "nav_phase",
        )
        p
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.16f + (0.08f * phase))),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = directionKind,
            transitionSpec = {
                (scaleIn(initialScale = 0.72f) + fadeIn(tween(180))) togetherWith (scaleOut(targetScale = 0.8f) + fadeOut(tween(120)))
            },
            label = "nav_dir_icon",
        ) { kind ->
            if (maneuverIcon != null && !maneuverIcon.isRecycled) {
                Image(
                    bitmap = maneuverIcon.asImageBitmap(),
                    contentDescription = "Direction",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size((size * 0.62f).dp)
                        .offset(x = (nudgeX * phase).dp, y = (nudgeY * phase).dp),
                )
            } else {
                Icon(
                    imageVector = navIconFor(kind),
                    contentDescription = "Direction",
                    tint = accentColor,
                    modifier = Modifier
                        .size((size * 0.56f).dp)
                        .offset(x = (nudgeX * phase).dp, y = (nudgeY * phase).dp),
                )
            }
        }
    }
}

@Composable
private fun AnimatedDownloadBadge(
    progressFraction: Float?,
    isScreenInteractive: Boolean,
    accentColor: Color,
    size: Int,
) {
    val dropPhase = if (isScreenInteractive) {
        val transition = rememberInfiniteTransition(label = "dl_arrow_loop")
        val p by transition.animateFloat(
            initialValue = -1.5f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dl_arrow_y",
        )
        p
    } else {
        0f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = progressFraction ?: 0.35f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "dl_ring_fraction",
    )

    Box(
        modifier = Modifier.size(size.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.6.dp.toPx()
            val arcInset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = accentColor.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = "Downloading",
            tint = accentColor,
            modifier = Modifier
                .size((size * 0.5f).dp)
                .offset(y = dropPhase.dp),
        )
    }
}

@Composable
private fun AnimatedDownloadProgressBar(
    percent: Int?,
    isScreenInteractive: Boolean,
    accentColor: Color,
    trackColor: Color,
    heightDp: Float,
) {
    if (percent == null) {
        LinearProgressIndicator(
            color = accentColor,
            trackColor = trackColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(CircleShape),
        )
        return
    }

    val targetFraction = (percent / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "dl_bar_progress",
    )

    val shimmerShift = if (isScreenInteractive) {
        val transition = rememberInfiniteTransition(label = "dl_shimmer")
        val s by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dl_shimmer_shift",
        )
        s
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillWidth = (size.width * animatedFraction).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = accentColor,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
                if (isScreenInteractive) {
                    val glintW = (fillWidth * 0.25f).coerceAtLeast(8.dp.toPx()).coerceAtMost(fillWidth)
                    val glintX = (fillWidth - glintW) * shimmerShift
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(glintX, 0f),
                        size = Size(glintW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalStrengthIcon(
    bars: Int,
    isConnected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barCount = 4
        val gap = size.width * 0.1f
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.5f)
        for (i in 0 until barCount) {
            val frac = (i + 1) / barCount.toFloat()
            val barHeight = size.height * (0.32f + 0.68f * frac)
            val left = i * (barWidth + gap)
            val top = size.height - barHeight
            val filled = isConnected && (i < bars)
            drawRoundRect(
                color = if (filled) activeColor else inactiveColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun BatteryGaugeIcon(
    percent: Int,
    isCharging: Boolean,
    fillColor: Color,
    outlineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val capWidth = size.width * 0.12f
        val bodyWidth = size.width - capWidth - 1.dp.toPx()
        val bodyHeight = size.height
        val strokePx = 1.2.dp.toPx()

        // Battery body outline
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(0f, 0f),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
            style = Stroke(width = strokePx),
        )

        // Positive terminal nub
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(bodyWidth + 1.dp.toPx(), bodyHeight * 0.28f),
            size = Size(capWidth, bodyHeight * 0.44f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )

        // Inner fill level
        val inset = strokePx + 0.8.dp.toPx()
        val maxFillW = (bodyWidth - inset * 2f).coerceAtLeast(0f)
        val fillW = maxFillW * (percent.coerceIn(0, 100) / 100f)
        if (fillW > 0f) {
            drawRoundRect(
                color = if (isCharging) Color(0xFF22C55E) else fillColor,
                topLeft = Offset(inset, inset),
                size = Size(fillW, (bodyHeight - inset * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun InlineReplySheetContent(
    item: DynamicIslandItem.NotificationItem,
    onSendReply: (String) -> Boolean,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    var replyText by remember(item.id) { mutableStateOf("") }
    var sendFailed by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(item.id) {
        runCatching { focusRequester.requestFocus() }
    }

    val submitReply = {
        val text = replyText.trim()
        if (text.isNotEmpty()) {
            val ok = onSendReply(text)
            if (ok) {
                onDismiss()
            } else {
                sendFailed = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArtworkOrAppBadge(
                bitmap = item.largeIconBitmap,
                icon = item.appIcon,
                fallbackIcon = Icons.Rounded.Notifications,
                accentColor = MaterialTheme.colorScheme.primary,
                size = 42,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.senderOrTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            TextButton(onClick = onOpenApp) {
                Text("Open app")
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = item.messagePreview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QUICK_REPLIES.forEach { preset ->
                AssistChip(
                    onClick = { replyText = preset },
                    label = { Text(preset) },
                )
            }
        }

        OutlinedTextField(
            value = replyText,
            onValueChange = {
                replyText = it
                sendFailed = false
            },
            placeholder = { Text("Reply without opening ${item.appName}...") },
            singleLine = false,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submitReply() }),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )

        if (sendFailed) {
            Text(
                text = "Could not send directly to ${item.appName}. Tap Open app to reply.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = submitReply,
                enabled = replyText.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Reply")
            }
        }
    }
}

@Composable
private fun WeatherDetailSheetContent(
    item: DynamicIslandItem.WeatherItem,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = weatherIconFor(item.weatherCode, item.isDay),
                    contentDescription = item.conditionText,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.temperatureText} · ${item.conditionText}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (item.locationLabel.isNotBlank()) {
                    Text(
                        text = item.locationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                WeatherStatColumn("Range", item.highLowText.ifBlank { "--" })
                WeatherStatColumn("Humidity", item.humidityText.ifBlank { "--" })
                WeatherStatColumn("Rain", item.rainChanceText.ifBlank { "--" })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            FilledTonalButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun WeatherStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ArtworkOrAppBadge(
    bitmap: Bitmap?,
    icon: Icon?,
    fallbackIcon: ImageVector,
    accentColor: Color,
    size: Int,
) {
    val context = LocalContext.current
    val resolvedBitmap = remember(bitmap, icon) {
        when {
            bitmap != null && !bitmap.isRecycled -> bitmap
            icon != null -> runCatching {
                (icon.loadDrawable(context) as? BitmapDrawable)?.bitmap
            }.getOrNull()
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(accentColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (resolvedBitmap != null && !resolvedBitmap.isRecycled) {
            Image(
                bitmap = resolvedBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size((size * 0.54f).dp),
            )
        }
    }
}

@Composable
private fun rememberLiveDayAndTime(
    context: Context,
    isScreenInteractive: Boolean,
): Pair<String, String> {
    var snapshot by remember { mutableStateOf(formatCurrentDayAndTime(context)) }

    DisposableEffect(context, isScreenInteractive) {
        if (!isScreenInteractive) {
            onDispose {}
        } else {
            snapshot = formatCurrentDayAndTime(context)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    snapshot = formatCurrentDayAndTime(context)
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }
    return snapshot
}

private fun compactTextStyle(
    color: Color,
    fontSize: Float,
    fontWeight: FontWeight,
    shadow: Shadow? = null,
): TextStyle = TextStyle(
    color = color,
    fontSize = fontSize.sp,
    lineHeight = (fontSize + 2.5f).sp,
    fontWeight = fontWeight,
    shadow = shadow,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

private fun contrastTextColorFor(bg: Color): Color {
    return if (ColorUtils.calculateLuminance(bg.toArgb()) > 0.55) {
        Color(0xFF101318)
    } else {
        Color.White
    }
}

private fun formatCurrentDayAndTime(context: Context): Pair<String, String> {
    val now = Date()
    val locale = Locale.getDefault()
    val dayPattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
    val dayText = SimpleDateFormat(dayPattern, locale).format(now)
    val timeText = DateFormat.getTimeFormat(context).format(now)
    return dayText to timeText
}

private fun formatElapsedTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun openCalendarApp(context: Context) {
    val calendarIntent = Intent.makeMainSelectorActivity(
        Intent.ACTION_MAIN,
        Intent.CATEGORY_APP_CALENDAR,
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(calendarIntent) }.isSuccess) return
    val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(clockIntent) }
}

private tailrec fun findLauncherContext(ctx: Context): Launcher? = when (ctx) {
    is Launcher -> ctx
    is ContextWrapper -> findLauncherContext(ctx.baseContext)
    else -> null
}

private fun navIconFor(kind: NavigationDirectionKind): ImageVector = when (kind) {
    NavigationDirectionKind.STRAIGHT -> Icons.Rounded.ArrowUpward
    NavigationDirectionKind.LEFT -> Icons.Rounded.TurnLeft
    NavigationDirectionKind.RIGHT -> Icons.Rounded.TurnRight
    NavigationDirectionKind.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    NavigationDirectionKind.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    NavigationDirectionKind.UTURN -> Icons.Rounded.RotateLeft
    NavigationDirectionKind.ROUNDABOUT -> Icons.Rounded.Sync
    NavigationDirectionKind.DESTINATION -> Icons.Rounded.Flag
}

private fun weatherIconFor(code: Int, isDay: Boolean): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Rounded.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WbSunny
}

private fun systemIconFor(kind: SystemEventKind): ImageVector = when (kind) {
    SystemEventKind.CHARGING -> Icons.Rounded.BatteryChargingFull
    SystemEventKind.BATTERY_LOW -> Icons.Rounded.BatteryAlert
    SystemEventKind.BLUETOOTH_CONNECTED -> Icons.Rounded.Bluetooth
    SystemEventKind.BLUETOOTH_DISCONNECTED -> Icons.Rounded.BluetoothDisabled
    SystemEventKind.RINGER_SILENT -> Icons.Rounded.NotificationsOff
    SystemEventKind.RINGER_VIBRATE -> Icons.Rounded.Vibration
    SystemEventKind.RINGER_NORMAL -> Icons.Rounded.VolumeUp
}

private fun createPreviewSampleItem(): DynamicIslandItem {
    return DynamicIslandItem.NotificationItem(
        id = "preview:sample",
        sbnKey = "preview:sample",
        packageName = "app.lawnchair.sam",
        timestampMs = System.currentTimeMillis(),
        contentIntent = null,
        appName = "Messages",
        senderOrTitle = "Alex",
        messagePreview = "Hey! Interactive Smartspace is live — reply right here.",
        appIcon = null,
        largeIconBitmap = null,
        actions = listOf(
            app.lawnchair.dynamicisland.NotificationActionItem(
                title = "Reply",
                actionIntent = null,
                hasRemoteInput = true,
            ),
        ),
        isTransientBoost = false,
    )
}

private val QUICK_REPLIES = listOf(
    "On my way",
    "Okay 👍",
    "Sounds good!",
    "Call you back",
    "In a meeting",
)
