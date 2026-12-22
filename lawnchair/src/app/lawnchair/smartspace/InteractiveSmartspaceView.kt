@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.lawnchair.smartspace

import android.app.PendingIntent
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.lawnchair.dynamicisland.DynamicIslandController
import app.lawnchair.dynamicisland.DynamicIslandItem
import app.lawnchair.dynamicisland.NavigationDirectionKind
import app.lawnchair.dynamicisland.SmartspaceInteractiveState
import app.lawnchair.dynamicisland.SystemEventKind
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.views.ComposeBottomSheet
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.android.launcher3.views.ActivityContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun InteractiveSmartspaceView(
    controller: DynamicIslandController,
    previewMode: Boolean,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by controller.smartspaceState.collectAsState()
    val isDarkWorkspaceText = remember(context) {
        Themes.getAttrBoolean(context, R.attr.isWorkspaceDarkText)
    }

    var dialogReplyItem by remember { mutableStateOf<DynamicIslandItem.NotificationItem?>(null) }
    var dialogWeatherItem by remember { mutableStateOf<DynamicIslandItem.WeatherItem?>(null) }

    val activeItem = remember(state, previewMode) {
        if (previewMode && state.currentItem == null) {
            createPreviewSampleItem()
        } else {
            state.currentItem
        }
    }

    val openReplyFlow: (DynamicIslandItem.NotificationItem) -> Unit = { notifItem ->
        val launcher = findLauncherContext(context)
        if (launcher != null) {
            ComposeBottomSheet.show(context = launcher) {
                InlineReplySheetContent(
                    item = notifItem,
                    onSendReply = { text ->
                        controller.sendNotificationReply(notifItem, text)
                    },
                    onOpenApp = {
                        close(animate = true)
                        controller.openItemApp(notifItem)
                    },
                    onDismiss = {
                        close(animate = true)
                    },
                )
            }
        } else {
            dialogReplyItem = notifItem
        }
    }

    val openWeatherFlow: (DynamicIslandItem.WeatherItem) -> Unit = { weather ->
        val launcher = findLauncherContext(context)
        if (launcher != null) {
            ComposeBottomSheet.show(context = launcher) {
                WeatherDetailSheetContent(
                    item = weather,
                    onRefresh = { controller.weatherCollector.refreshWeather(force = true) },
                    onDismiss = { close(animate = true) },
                )
            }
        } else {
            dialogWeatherItem = weather
        }
    }

    val mediaActive = activeItem is DynamicIslandItem.MediaItem
    val baseCardColor = when {
        mediaActive && state.mediaSurfaceTint != null -> {
            val mediaColor = Color(state.mediaSurfaceTint!!)
            if (isDarkWorkspaceText) {
                Color(ColorUtils.blendARGB(Color.White.toArgb(), mediaColor.toArgb(), 0.28f)).copy(alpha = 0.88f)
            } else {
                Color(ColorUtils.blendARGB(Color(0xFF141820).toArgb(), mediaColor.toArgb(), 0.55f)).copy(alpha = 0.82f)
            }
        }
        isDarkWorkspaceText -> Color.White.copy(alpha = 0.72f)
        else -> Color(0xFF12161E).copy(alpha = 0.56f)
    }

    val animatedCardColor by animateColorAsState(
        targetValue = baseCardColor,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "smartspace_card_bg",
    )

    val defaultAccent = MaterialTheme.colorScheme.primary
    val animatedAccent by animateColorAsState(
        targetValue = if (mediaActive && state.mediaVibrantAccent != null) {
            Color(state.mediaVibrantAccent!!)
        } else {
            defaultAccent
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "smartspace_accent",
    )

    val primaryTextColor = if (isDarkWorkspaceText) Color(0xFF14181F) else Color.White
    val secondaryTextColor = if (isDarkWorkspaceText) Color(0xFF424B57) else Color.White.copy(alpha = 0.76f)
    val borderColor = if (isDarkWorkspaceText) {
        Color.Black.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 2.dp)
            .combinedClickable(
                onClick = {
                    when (activeItem) {
                        is DynamicIslandItem.WeatherItem -> openWeatherFlow(activeItem)
                        null -> {
                            val weather = state.weatherItem
                            if (weather != null) {
                                openWeatherFlow(weather)
                            } else {
                                openCalendarApp(context)
                            }
                        }
                        else -> controller.openItemApp(activeItem)
                    }
                },
                onLongClick = { onOpenOptions() },
            )
            .pointerInput(state.activeQueue.size) {
                if (state.activeQueue.size > 1) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                        },
                        onDragEnd = {
                            if (dragAccum > 42f) {
                                controller.cycleSmartspaceItem(-1)
                            } else if (dragAccum < -42f) {
                                controller.cycleSmartspaceItem(1)
                            }
                            dragAccum = 0f
                        },
                    )
                }
            },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        SmartspaceTopStrip(
            state = state,
            primaryTextColor = primaryTextColor,
            secondaryTextColor = secondaryTextColor,
            accentColor = animatedAccent,
            onDateClick = { openCalendarApp(context) },
            onWeatherClick = { state.weatherItem?.let(openWeatherFlow) },
            onCyclePrev = { controller.cycleSmartspaceItem(-1) },
            onCycleNext = { controller.cycleSmartspaceItem(1) },
            onClearNotifications = { controller.clearAllNotifications() },
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(22.dp),
            color = animatedCardColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            AnimatedContent(
                targetState = activeItem,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    )) togetherWith (fadeOut(tween(140)) + scaleOut(targetScale = 0.97f)) using SizeTransform(clip = false)
                },
                label = "smartspace_active_item",
            ) { item ->
                when (item) {
                    null -> IdleSmartspaceCardContent(
                        weatherItem = state.weatherItem,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onWeatherClick = { state.weatherItem?.let(openWeatherFlow) },
                    )
                    is DynamicIslandItem.MediaItem -> MediaSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onTogglePlayPause = { controller.mediaCollector.togglePlayPause(item) },
                        onPrev = { controller.mediaCollector.skipPrevious(item) },
                        onNext = { controller.mediaCollector.skipNext(item) },
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.NotificationItem -> NotificationSmartspaceCardContent(
                        item = item,
                        inlineReplyEnabled = state.inlineReplyEnabled,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onReplyClick = { openReplyFlow(item) },
                        onDismissClick = { controller.dismissSmartspaceNotification(item) },
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.NavigationItem -> NavigationSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.DownloadItem -> DownloadSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.WeatherItem -> WeatherSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onClick = { openWeatherFlow(item) },
                    )
                    is DynamicIslandItem.CallItem -> CallSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.TimerItem -> TimerSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onOpenApp = { controller.openItemApp(item) },
                    )
                    is DynamicIslandItem.SystemEventItem -> SystemSmartspaceCardContent(
                        item = item,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = animatedAccent,
                        onDismissClick = { controller.dismissItem(item) },
                    )
                }
            }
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
                        onSendReply = { text ->
                            controller.sendNotificationReply(notif, text)
                        },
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
private fun SmartspaceTopStrip(
    state: SmartspaceInteractiveState,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onCyclePrev: () -> Unit,
    onCycleNext: () -> Unit,
    onClearNotifications: () -> Unit,
) {
    val context = LocalContext.current
    var dateLabel by remember { mutableStateOf(formatCurrentDateLabel()) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                dateLabel = formatCurrentDateLabel()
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

    val notifCount = remember(state.activeQueue) {
        state.activeQueue.count { it is DynamicIslandItem.NotificationItem }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = dateLabel,
            color = primaryTextColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onDateClick() }
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.weatherItem?.let { weather ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onWeatherClick() }
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Icon(
                        imageVector = weatherIconFor(weather.weatherCode, weather.isDay),
                        contentDescription = weather.conditionText,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = weather.temperatureText,
                        color = primaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }

            if (notifCount > 1) {
                Text(
                    text = "Clear",
                    color = secondaryTextColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onClearNotifications() }
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }

            if (state.activeQueue.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(primaryTextColor.copy(alpha = 0.08f))
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous",
                        tint = primaryTextColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .clickable { onCyclePrev() },
                    )
                    Text(
                        text = "${state.selectedIndex + 1}/${state.activeQueue.size}",
                        color = secondaryTextColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 3.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next",
                        tint = primaryTextColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .clickable { onCycleNext() },
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleSmartspaceCardContent(
    weatherItem: DynamicIslandItem.WeatherItem?,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onWeatherClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = weatherItem != null) { onWeatherClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (weatherItem != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = weatherIconFor(weatherItem.weatherCode, weatherItem.isDay),
                    contentDescription = weatherItem.conditionText,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${weatherItem.temperatureText} · ${weatherItem.conditionText}",
                    color = primaryTextColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    weatherItem.highLowText.takeIf { it.isNotBlank() },
                    weatherItem.rainChanceText.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifEmpty {
                    weatherItem.locationLabel.ifEmpty { "Smartspace ready" }
                }
                Text(
                    text = subtitle,
                    color = secondaryTextColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Smartspace Live",
                    color = primaryTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = context.getString(R.string.smartspace_interactive_beta_idle_subtitle),
                    color = secondaryTextColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MediaSmartspaceCardContent(
    item: DynamicIslandItem.MediaItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.artwork,
            icon = item.appIcon,
            fallbackIcon = Icons.Rounded.MusicNote,
            accentColor = accentColor,
            size = 44,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = item.title.ifBlank { item.appName },
                color = primaryTextColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = item.artist.ifBlank { item.appName },
                color = secondaryTextColor,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.durationMs > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                val rawProgress = (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = rawProgress,
                    animationSpec = tween(250),
                    label = "media_progress",
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = accentColor,
                    trackColor = primaryTextColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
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
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = primaryTextColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable { onTogglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (item.isPlaying) "Pause" else "Play",
                    tint = contrastTextColorFor(accentColor),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = primaryTextColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun NotificationSmartspaceCardContent(
    item: DynamicIslandItem.NotificationItem,
    inlineReplyEnabled: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.largeIconBitmap,
            icon = item.appIcon,
            fallbackIcon = Icons.Rounded.Notifications,
            accentColor = accentColor,
            size = 42,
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
                    color = primaryTextColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = "· ${item.appName}",
                    color = secondaryTextColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.messagePreview,
                color = secondaryTextColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hasReplyAction) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onReplyClick() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = "Reply",
                            tint = contrastTextColorFor(accentColor),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Reply",
                            color = contrastTextColorFor(accentColor),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            } else if (firstQuickAction != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching { firstQuickAction.actionIntent?.send() }
                        },
                ) {
                    Text(
                        text = firstQuickAction.title.toString(),
                        color = primaryTextColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            IconButton(
                onClick = onDismissClick,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun NavigationSmartspaceCardContent(
    item: DynamicIslandItem.NavigationItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onOpenApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.maneuverIcon,
            icon = null,
            fallbackIcon = navIconFor(item.directionKind),
            accentColor = Color(0xFF10B981),
            size = 42,
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.distanceText.isNotBlank()) {
                    Text(
                        text = item.distanceText,
                        color = accentColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                if (item.etaText.isNotBlank()) {
                    Text(
                        text = item.etaText,
                        color = secondaryTextColor,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = item.instruction.ifBlank { "Turn-by-turn navigation active" },
                color = primaryTextColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DownloadSmartspaceCardContent(
    item: DynamicIslandItem.DownloadItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onOpenApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = null,
            icon = item.appIcon,
            fallbackIcon = Icons.Rounded.Download,
            accentColor = accentColor,
            size = 40,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = primaryTextColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.statusText.isNotBlank()) {
                Text(
                    text = item.statusText,
                    color = secondaryTextColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (item.isIndeterminate) {
                LinearProgressIndicator(
                    color = accentColor,
                    trackColor = primaryTextColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                )
            } else {
                val animatedFraction by animateFloatAsState(
                    targetValue = (item.percent / 100f).coerceIn(0f, 1f),
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    label = "download_progress",
                )
                LinearProgressIndicator(
                    progress = { animatedFraction },
                    color = accentColor,
                    trackColor = primaryTextColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                )
            }
        }

        if (!item.isIndeterminate) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.18f),
            ) {
                Text(
                    text = "${item.percent}%",
                    color = primaryTextColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun WeatherSmartspaceCardContent(
    item: DynamicIslandItem.WeatherItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
) {
    IdleSmartspaceCardContent(
        weatherItem = item,
        primaryTextColor = primaryTextColor,
        secondaryTextColor = secondaryTextColor,
        accentColor = accentColor,
        onWeatherClick = onClick,
    )
}

@Composable
private fun CallSmartspaceCardContent(
    item: DynamicIslandItem.CallItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onOpenApp: () -> Unit,
) {
    var nowElapsed by remember(item.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.id, item.isChronometerRunning) {
        while (item.isChronometerRunning) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(500L)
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = item.avatarBitmap,
            icon = null,
            fallbackIcon = Icons.Rounded.Call,
            accentColor = callAccent,
            size = 42,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.callerName,
                color = primaryTextColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = durationLabel,
                color = callAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item.actions.take(2).forEach { action ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = callAccent.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { runCatching { action.actionIntent?.send() } },
                ) {
                    Text(
                        text = action.title.toString(),
                        color = primaryTextColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerSmartspaceCardContent(
    item: DynamicIslandItem.TimerItem,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    onOpenApp: () -> Unit,
) {
    var nowElapsed by remember(item.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.id, item.isPaused) {
        while (!item.isPaused) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(500L)
        }
    }

    val remainingText = if (item.isPaused) {
        item.subText.ifBlank { "Paused" }
    } else if (item.isCountdown) {
        formatElapsedTime((item.targetOrBaseTimeMs - nowElapsed).coerceAtLeast(0L))
    } else {
        formatElapsedTime((nowElapsed - item.targetOrBaseTimeMs).coerceAtLeast(0L))
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onOpenApp() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = null,
            icon = null,
            fallbackIcon = Icons.Rounded.Timer,
            accentColor = accentColor,
            size = 40,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                color = primaryTextColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = remainingText,
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item.actions.take(2).forEach { action ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.2f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { runCatching { action.actionIntent?.send() } },
                ) {
                    Text(
                        text = action.title.toString(),
                        color = primaryTextColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkOrAppBadge(
            bitmap = null,
            icon = null,
            fallbackIcon = systemIconFor(item.kind),
            accentColor = iconColor,
            size = 40,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = primaryTextColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                color = secondaryTextColor,
                fontSize = 12.sp,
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
                    color = primaryTextColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        IconButton(
            onClick = onDismissClick,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = secondaryTextColor,
                modifier = Modifier.size(16.dp),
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
            .clip(RoundedCornerShape(13.dp))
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
                modifier = Modifier.size((size * 0.52f).dp),
            )
        }
    }
}

private fun contrastTextColorFor(bg: Color): Color {
    return if (ColorUtils.calculateLuminance(bg.toArgb()) > 0.55) {
        Color(0xFF101318)
    } else {
        Color.White
    }
}

private fun formatCurrentDateLabel(): String {
    val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd")
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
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
