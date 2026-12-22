@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.lawnchair.dynamicisland

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DynamicIslandOverlayRoot(
    uiState: DynamicIslandUiState,
    palette: DynamicIslandPalette,
    onSingleTap: (DynamicIslandItem) -> Unit,
    onLongPress: (DynamicIslandItem) -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onHorizontalSwipe: (Int) -> Unit,
    onPlayPause: (DynamicIslandItem.MediaItem) -> Unit,
    onNext: (DynamicIslandItem.MediaItem) -> Unit,
    onPrevious: (DynamicIslandItem.MediaItem) -> Unit,
    onSeek: (DynamicIslandItem.MediaItem, Long) -> Unit,
    onOpenApp: (DynamicIslandItem) -> Unit,
    onDismiss: (DynamicIslandItem) -> Unit,
    onRefreshWeather: () -> Unit,
    onSecondaryTap: () -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    onClearAllNotifications: () -> Unit = {},
    onCycleItem: (Int) -> Unit = {},
) {
    val primary = uiState.primaryItem
    val visible = uiState.isEnabled && !uiState.isHiddenByFullscreenOrLandscape && primary != null
    var lastItem by remember { mutableStateOf<DynamicIslandItem?>(null) }
    if (primary != null) {
        lastItem = primary
    }
    val renderItem = if (visible) primary else lastItem

    val effectiveDamping = (
        uiState.motionPreset.dampingRatio *
            (1.18f - uiState.bounciness.coerceIn(0f, 1f) * 0.55f)
        ).coerceIn(0.42f, 0.95f)
    val effectiveStiffness = (
        uiState.motionPreset.stiffness * uiState.animationSpeed.coerceIn(0.5f, 2.0f)
        ).coerceIn(180f, 1100f)

    val containerColor by animateColorAsState(
        targetValue = Color(palette.containerColor),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "di_container_color",
    )
    val accentColor by animateColorAsState(
        targetValue = Color(palette.accentColor),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "di_accent_color",
    )
    val borderColor by animateColorAsState(
        targetValue = Color(palette.borderColor),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "di_border_color",
    )
    val onContainerColor by animateColorAsState(
        targetValue = Color(palette.onContainerColor),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "di_on_container_color",
    )
    val onMutedColor by animateColorAsState(
        targetValue = Color(palette.onContainerMutedColor),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "di_on_muted_color",
    )

    val cutoutW = (uiState.cutoutMetrics?.cutoutWidthDp?.takeIf { it > 0f } ?: 24f)
    val cutoutH = (uiState.cutoutMetrics?.cutoutHeightDp?.takeIf { it > 0f } ?: 24f)

    val targetWidth = when {
        !visible -> cutoutW.dp
        uiState.isExpanded -> uiState.dimensions.expandedWidth.dp
        else -> uiState.dimensions.compactWidth.dp
    }
    val targetHeight = when {
        !visible -> cutoutH.dp
        uiState.isExpanded -> uiState.dimensions.expandedHeight.dp
        else -> uiState.dimensions.compactHeight.dp
    }
    val targetCorner = when {
        !visible -> (cutoutH / 2f).dp
        uiState.isExpanded -> uiState.dimensions.cornerRadius.dp
        else -> (uiState.dimensions.compactHeight / 2f).dp
    }

    val morphSpring = if (visible) {
        spring<androidx.compose.ui.unit.Dp>(dampingRatio = effectiveDamping, stiffness = effectiveStiffness)
    } else {
        spring<androidx.compose.ui.unit.Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = morphSpring,
        label = "di_width",
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = morphSpring,
        label = "di_height",
    )
    val animatedCorner by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = morphSpring,
        label = "di_corner",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 180 else 90),
        label = "di_content_alpha",
    )
    val shellAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (visible) 120 else 140,
            delayMillis = if (visible) 0 else 160,
        ),
        label = "di_shell_alpha",
    )

    if (renderItem != null && (visible || shellAlpha > 0.01f)) {
        val shape = RoundedCornerShape(animatedCorner)
        val isGlow = uiState.style == DynamicIslandStyle.OUTLINE_GLOW
        val isGlass = uiState.style == DynamicIslandStyle.FROSTED_GLASS ||
            uiState.colorMode == DynamicIslandColorMode.FROSTED_GLASS
        val borderWidth = if (isGlow) 1.5.dp else 1.dp

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = modifier.alpha(shellAlpha),
        ) {
            Box(
                modifier = Modifier
                    .size(width = animatedWidth, height = animatedHeight)
                    .shadow(
                        elevation = if (uiState.isExpanded) 18.dp else if (visible) 8.dp else 0.dp,
                        shape = shape,
                        ambientColor = accentColor.copy(alpha = 0.45f),
                        spotColor = accentColor.copy(alpha = 0.5f),
                    )
                    .clip(shape)
                    .background(containerColor)
                    .then(
                        if (isGlass) {
                            Modifier.background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.14f),
                                        Color.Transparent,
                                        accentColor.copy(alpha = 0.08f),
                                    ),
                                ),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .border(width = borderWidth, color = borderColor, shape = shape)
                    .pointerInput(renderItem.id, uiState.isExpanded, visible) {
                        if (!visible) return@pointerInput
                        coroutineScope {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                onUserInteraction()
                                val startPos = down.position
                                var totalDx = 0f
                                var totalDy = 0f
                                var lastPos = startPos
                                var exceededTapSlop = false
                                var longPressTriggered = false
                                val tapSlopPx = 10f * density
                                val swipeThresholdPx = 28f * density

                                val longPressJob = launch {
                                    delay(380L)
                                    if (!exceededTapSlop) {
                                        longPressTriggered = true
                                        onLongPress(renderItem)
                                    }
                                }

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break

                                    if (change.isConsumed) {
                                        longPressJob.cancel()
                                        break
                                    }

                                    if (!change.pressed) {
                                        longPressJob.cancel()
                                        if (!longPressTriggered) {
                                            if (abs(totalDy) > abs(totalDx) && abs(totalDy) > swipeThresholdPx) {
                                                if (totalDy > 0 && !uiState.isExpanded) {
                                                    onExpand()
                                                } else if (totalDy < 0 && uiState.isExpanded) {
                                                    onCollapse()
                                                }
                                            } else if (abs(totalDx) > swipeThresholdPx) {
                                                onHorizontalSwipe(if (totalDx > 0) 1 else -1)
                                            } else if (!exceededTapSlop) {
                                                if (uiState.isExpanded) {
                                                    onOpenApp(renderItem)
                                                } else {
                                                    onSingleTap(renderItem)
                                                }
                                            }
                                        }
                                        break
                                    }

                                    val delta = change.position - lastPos
                                    lastPos = change.position
                                    totalDx += delta.x
                                    totalDy += delta.y

                                    if (!exceededTapSlop &&
                                        (abs(totalDx) > tapSlopPx || abs(totalDy) > tapSlopPx)
                                    ) {
                                        exceededTapSlop = true
                                        longPressJob.cancel()
                                    }
                                    if (exceededTapSlop) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(contentAlpha),
                ) {
                    AnimatedContent(
                        targetState = uiState.isExpanded to renderItem.id,
                        transitionSpec = {
                            (
                                fadeIn(animationSpec = tween(160)) +
                                    scaleIn(
                                        initialScale = 0.92f,
                                        animationSpec = spring(
                                            dampingRatio = effectiveDamping,
                                            stiffness = effectiveStiffness,
                                        ),
                                    )
                                ) togetherWith fadeOut(animationSpec = tween(110)) using
                                SizeTransform(clip = false)
                        },
                        label = "di_content_morph",
                    ) { (expanded, _) ->
                        if (!expanded) {
                            CompactPillContent(
                                item = renderItem,
                                notificationCount = uiState.activeQueue.count { it is DynamicIslandItem.NotificationItem },
                                cutoutMetrics = uiState.cutoutMetrics,
                                accentColor = accentColor,
                                onColor = onContainerColor,
                                mutedColor = onMutedColor,
                                horizontalPadding = uiState.dimensions.horizontalPadding.dp,
                            )
                        } else {
                            ExpandedCardContent(
                                item = renderItem,
                                queueCount = uiState.activeQueue.size,
                                selectedIndex = uiState.selectedIndex,
                                notificationCount = uiState.activeQueue.count { it is DynamicIslandItem.NotificationItem },
                                accentColor = accentColor,
                                onColor = onContainerColor,
                                mutedColor = onMutedColor,
                                horizontalPadding = uiState.dimensions.horizontalPadding.dp,
                                onPlayPause = {
                                    onUserInteraction()
                                    onPlayPause(it)
                                },
                                onNext = {
                                    onUserInteraction()
                                    onNext(it)
                                },
                                onPrevious = {
                                    onUserInteraction()
                                    onPrevious(it)
                                },
                                onSeek = { media, pos ->
                                    onUserInteraction()
                                    onSeek(media, pos)
                                },
                                onOpenApp = {
                                    onUserInteraction()
                                    onOpenApp(renderItem)
                                },
                                onDismiss = {
                                    onUserInteraction()
                                    onDismiss(renderItem)
                                },
                                onClearAllNotifications = {
                                    onUserInteraction()
                                    onClearAllNotifications()
                                },
                                onCycleItem = { dir ->
                                    onUserInteraction()
                                    onCycleItem(dir)
                                },
                                onCollapse = onCollapse,
                                onRefreshWeather = {
                                    onUserInteraction()
                                    onRefreshWeather()
                                },
                            )
                        }
                    }
                }
            }

            // Multi-bubble Split View when 2+ active modules are running in compact state
            val secondary = uiState.secondaryItem
            AnimatedVisibility(
                visible = visible && !uiState.isExpanded && secondary != null,
                enter = scaleIn(
                    initialScale = 0.25f,
                    animationSpec = spring(dampingRatio = effectiveDamping, stiffness = effectiveStiffness),
                ) + fadeIn(tween(180)),
                exit = scaleOut(
                    targetScale = 0.2f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                ) + fadeOut(tween(120)),
            ) {
                if (secondary != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SecondarySplitBubble(
                        item = secondary,
                        height = uiState.dimensions.compactHeight.dp,
                        containerColor = containerColor,
                        borderColor = borderColor,
                        accentColor = accentColor,
                        onColor = onContainerColor,
                        onClick = {
                            onUserInteraction()
                            onSecondaryTap()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactPillContent(
    item: DynamicIslandItem,
    notificationCount: Int,
    cutoutMetrics: CutoutMetricsDp?,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    horizontalPadding: Dp,
) {
    // Keep camera punch-hole area clear in the center when wrapping around top-center cutout
    val cutoutReserve = if (cutoutMetrics?.hasTopCenterCutout == true && !cutoutMetrics.isLandscape) {
        cutoutMetrics.cutoutWidthDp.coerceIn(18f, 32f).dp
    } else {
        8.dp
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding.coerceAtMost(14.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left Wing: Artwork or Module Icon
        Box(
            modifier = Modifier.size(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompactLeadingVisual(item = item, accentColor = accentColor, onColor = onColor)
        }

        Spacer(modifier = Modifier.width(cutoutReserve))

        // Right Wing: Live animated status / metric / visualizer
        Box(
            modifier = Modifier.widthIn(min = 24.dp, max = 56.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            CompactTrailingVisual(
                item = item,
                notificationCount = notificationCount,
                accentColor = accentColor,
                onColor = onColor,
                mutedColor = mutedColor,
            )
        }
    }
}

@Composable
private fun CompactLeadingVisual(
    item: DynamicIslandItem,
    accentColor: Color,
    onColor: Color,
) {
    when (item) {
        is DynamicIslandItem.MediaItem -> {
            if (item.artwork != null && !item.artwork.isRecycled) {
                Image(
                    bitmap = item.artwork.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        is DynamicIslandItem.NotificationItem -> {
            AppOrBitmapAvatar(bitmap = item.largeIconBitmap, icon = item.appIcon, tint = accentColor, size = 20.dp)
        }
        is DynamicIslandItem.NavigationItem -> {
            Icon(
                imageVector = navigationIconFor(item.directionKind),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        is DynamicIslandItem.DownloadItem -> {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        is DynamicIslandItem.WeatherItem -> {
            Icon(
                imageVector = weatherIconFor(item.weatherCode, item.isDay),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        is DynamicIslandItem.CallItem -> {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = null,
                tint = Color(0xFF4ADE80),
                modifier = Modifier.size(18.dp),
            )
        }
        is DynamicIslandItem.TimerItem -> {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        is DynamicIslandItem.SystemEventItem -> {
            Icon(
                imageVector = systemEventIconFor(item.kind),
                contentDescription = null,
                tint = systemEventTintFor(item.kind, accentColor),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CompactTrailingVisual(
    item: DynamicIslandItem,
    notificationCount: Int,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
) {
    when (item) {
        is DynamicIslandItem.MediaItem -> {
            AudioWaveformBars(isPlaying = item.isPlaying, color = accentColor)
        }
        is DynamicIslandItem.NotificationItem -> {
            if (notificationCount > 1) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.24f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$notificationCount",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = accentColor,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            }
        }
        is DynamicIslandItem.NavigationItem -> {
            Text(
                text = item.distanceText,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = onColor,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
        is DynamicIslandItem.DownloadItem -> {
            if (item.isIndeterminate) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = accentColor,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = "${item.percent}%",
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = accentColor,
                    maxLines = 1,
                )
            }
        }
        is DynamicIslandItem.WeatherItem -> {
            Text(
                text = item.temperatureText,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = onColor,
                maxLines = 1,
            )
        }
        is DynamicIslandItem.CallItem -> {
            LiveTimerText(
                baseElapsedMs = item.baseElapsedRealtimeMs,
                isCountdown = false,
                targetEpochMs = 0L,
                isPaused = !item.isChronometerRunning,
                color = Color(0xFF4ADE80),
            )
        }
        is DynamicIslandItem.TimerItem -> {
            LiveTimerText(
                baseElapsedMs = 0L,
                isCountdown = item.isCountdown,
                targetEpochMs = item.targetOrBaseTimeMs,
                isPaused = item.isPaused,
                color = accentColor,
            )
        }
        is DynamicIslandItem.SystemEventItem -> {
            Text(
                text = item.badgeText,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = systemEventTintFor(item.kind, mutedColor),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SecondarySplitBubble(
    item: DynamicIslandItem,
    height: Dp,
    containerColor: Color,
    borderColor: Color,
    accentColor: Color,
    onColor: Color,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .height(height)
            .widthIn(min = height, max = 64.dp)
            .shadow(6.dp, shape, ambientColor = accentColor.copy(alpha = 0.35f))
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (item) {
            is DynamicIslandItem.WeatherItem -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = weatherIconFor(item.weatherCode, item.isDay),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = item.temperatureText,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = onColor,
                        maxLines = 1,
                    )
                }
            }
            else -> CompactLeadingVisual(item = item, accentColor = accentColor, onColor = onColor)
        }
    }
}

@Composable
private fun ExpandedCardContent(
    item: DynamicIslandItem,
    queueCount: Int,
    selectedIndex: Int,
    notificationCount: Int,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    horizontalPadding: Dp,
    onPlayPause: (DynamicIslandItem.MediaItem) -> Unit,
    onNext: (DynamicIslandItem.MediaItem) -> Unit,
    onPrevious: (DynamicIslandItem.MediaItem) -> Unit,
    onSeek: (DynamicIslandItem.MediaItem, Long) -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
    onClearAllNotifications: () -> Unit,
    onCycleItem: (Int) -> Unit,
    onCollapse: () -> Unit,
    onRefreshWeather: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding.coerceAtLeast(12.dp), vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Intuitive top bar: explicit Prev/Next switcher + Clear all + Collapse button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (queueCount > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Surface(
                        onClick = { onCycleItem(-1) },
                        shape = CircleShape,
                        color = onColor.copy(alpha = 0.1f),
                        modifier = Modifier.size(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous item",
                                tint = onColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "${selectedIndex + 1}/$queueCount",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = mutedColor,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Surface(
                        onClick = { onCycleItem(1) },
                        shape = CircleShape,
                        color = onColor.copy(alpha = 0.1f),
                        modifier = Modifier.size(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next item",
                                tint = onColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = moduleBadgeLabel(item),
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = accentColor,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (notificationCount > 1 && item is DynamicIslandItem.NotificationItem) {
                    Surface(
                        onClick = onClearAllNotifications,
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = "Clear all",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Surface(
                    onClick = onCollapse,
                    shape = CircleShape,
                    color = onColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(24.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Collapse",
                            tint = onColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(modifier = Modifier.weight(1f)) {
            when (item) {
                is DynamicIslandItem.MediaItem -> MediaExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onPlayPause = { onPlayPause(item) },
                    onNext = { onNext(item) },
                    onPrevious = { onPrevious(item) },
                    onSeek = { pos -> onSeek(item, pos) },
                    onOpenApp = onOpenApp,
                )
                is DynamicIslandItem.NotificationItem -> NotificationExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onOpenApp = onOpenApp,
                    onDismiss = onDismiss,
                )
                is DynamicIslandItem.NavigationItem -> NavigationExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onOpenApp = onOpenApp,
                )
                is DynamicIslandItem.DownloadItem -> DownloadExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onOpenApp = onOpenApp,
                )
                is DynamicIslandItem.WeatherItem -> WeatherExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onRefresh = onRefreshWeather,
                )
                is DynamicIslandItem.CallItem -> CallExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onOpenApp = onOpenApp,
                )
                is DynamicIslandItem.TimerItem -> TimerExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onOpenApp = onOpenApp,
                )
                is DynamicIslandItem.SystemEventItem -> SystemEventExpandedContent(
                    item = item,
                    accentColor = accentColor,
                    onColor = onColor,
                    mutedColor = mutedColor,
                    onCollapse = onCollapse,
                )
            }
        }
    }
}

private fun moduleBadgeLabel(item: DynamicIslandItem): String = when (item) {
    is DynamicIslandItem.MediaItem -> "Now Playing"
    is DynamicIslandItem.NotificationItem -> item.appName
    is DynamicIslandItem.NavigationItem -> "Navigation"
    is DynamicIslandItem.DownloadItem -> "Download"
    is DynamicIslandItem.WeatherItem -> "Weather"
    is DynamicIslandItem.CallItem -> "Call"
    is DynamicIslandItem.TimerItem -> "Timer"
    is DynamicIslandItem.SystemEventItem -> "System"
}

@Composable
private fun MediaExpandedContent(
    item: DynamicIslandItem.MediaItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenApp: () -> Unit,
) {
    var livePositionMs by remember(item.id, item.positionMs, item.isPlaying) {
        mutableLongStateOf(item.positionMs)
    }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(item.id, item.positionMs, item.isPlaying) {
        livePositionMs = item.positionMs
        while (item.isPlaying && item.durationMs > 0L) {
            delay(1_000L)
            if (!isScrubbing) {
                livePositionMs = (livePositionMs + 1_000L).coerceAtMost(item.durationMs)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.18f))
                    .clickable(onClick = onOpenApp),
                contentAlignment = Alignment.Center,
            ) {
                if (item.artwork != null && !item.artwork.isRecycled) {
                    Image(
                        bitmap = item.artwork.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onColor,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = item.artist.ifEmpty { item.appName },
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            AudioWaveformBars(isPlaying = item.isPlaying, color = accentColor, barHeight = 20.dp)
        }

        if (item.durationMs > 0L) {
            val fraction = if (isScrubbing) {
                scrubFraction
            } else {
                (livePositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
            }
            Column {
                Slider(
                    value = fraction,
                    onValueChange = {
                        isScrubbing = true
                        scrubFraction = it
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        val targetMs = (scrubFraction * item.durationMs).toLong()
                        livePositionMs = targetMs
                        onSeek(targetMs)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = onColor.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDurationMs(if (isScrubbing) (scrubFraction * item.durationMs).toLong() else livePositionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                    )
                    Text(
                        text = formatDurationMs(item.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = onColor,
                    modifier = Modifier.size(28.dp),
                )
            }
            val playShape = if (item.isPlaying) RoundedCornerShape(14.dp) else CircleShape
            Surface(
                onClick = onPlayPause,
                shape = playShape,
                color = accentColor,
                modifier = Modifier.size(width = 64.dp, height = 42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (item.isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = onColor,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun NotificationExpandedContent(
    item: DynamicIslandItem.NotificationItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppOrBitmapAvatar(bitmap = item.largeIconBitmap, icon = item.appIcon, tint = accentColor, size = 38.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.senderOrTitle,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                )
            }
        }

        Text(
            text = item.messagePreview,
            style = MaterialTheme.typography.bodyMedium,
            color = onColor.copy(alpha = 0.92f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item.actions.take(1).forEach { action ->
                FilledTonalButton(
                    onClick = {
                        sendPendingIntentSafely(action.actionIntent) ?: onOpenApp()
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentColor.copy(alpha = 0.22f),
                        contentColor = onColor,
                    ),
                    modifier = Modifier.height(32.dp),
                ) {
                    if (action.hasRemoteInput) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = action.title.toString(),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = onColor.copy(alpha = 0.12f),
                    contentColor = mutedColor,
                ),
                modifier = Modifier.height(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Dismiss",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                )
            }
            FilledTonalButton(
                onClick = onOpenApp,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accentColor,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.height(32.dp),
            ) {
                Text(
                    text = "Open",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                )
            }
        }
    }
}

@Composable
private fun NavigationExpandedContent(
    item: DynamicIslandItem.NavigationItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onOpenApp: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onOpenApp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.maneuverIcon != null && !item.maneuverIcon.isRecycled) {
                    Image(
                        bitmap = item.maneuverIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    Icon(
                        imageVector = navigationIconFor(item.directionKind),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.distanceText,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = accentColor,
                    maxLines = 1,
                )
                Text(
                    text = item.instruction,
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = onColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (item.etaText.isNotEmpty()) "ETA • ${item.etaText}" else "Active Navigation",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = mutedColor,
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.2f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Maps",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = accentColor,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadExpandedContent(
    item: DynamicIslandItem.DownloadItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onOpenApp: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onOpenApp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            AppOrBitmapAvatar(bitmap = null, icon = item.appIcon, tint = accentColor, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.statusText.isNotEmpty()) {
                    Text(
                        text = item.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = if (item.isIndeterminate) "…" else "${item.percent}%",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = accentColor,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.isIndeterminate) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = accentColor,
                    trackColor = onColor.copy(alpha = 0.16f),
                )
            } else {
                LinearProgressIndicator(
                    progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = accentColor,
                    trackColor = onColor.copy(alpha = 0.16f),
                )
            }
            Text(
                text = "Tap to open download",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
            )
        }
    }
}

@Composable
private fun WeatherExpandedContent(
    item: DynamicIslandItem.WeatherItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onRefresh: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = weatherIconFor(item.weatherCode, item.isDay),
                    contentDescription = item.conditionText,
                    tint = accentColor,
                    modifier = Modifier.size(42.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.temperatureText,
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        color = onColor,
                    )
                    Text(
                        text = "${item.conditionText} • ${item.locationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh weather",
                    tint = accentColor,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeatherStatChip(label = item.highLowText, icon = Icons.Rounded.WbSunny, color = accentColor, onColor = onColor, modifier = Modifier.weight(1.3f))
            WeatherStatChip(label = "Rain ${item.rainChanceText}", icon = Icons.Rounded.WaterDrop, color = accentColor, onColor = onColor, modifier = Modifier.weight(1f))
            WeatherStatChip(label = "Hum ${item.humidityText}", icon = Icons.Rounded.Cloud, color = accentColor, onColor = onColor, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeatherStatChip(
    label: String,
    icon: ImageVector,
    color: Color,
    onColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = onColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CallExpandedContent(
    item: DynamicIslandItem.CallItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onOpenApp: () -> Unit,
) {
    val callGreen = Color(0xFF4ADE80)
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppOrBitmapAvatar(bitmap = item.avatarBitmap, icon = null, tint = callGreen, size = 48.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.callerName,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
            LiveTimerText(
                baseElapsedMs = item.baseElapsedRealtimeMs,
                isCountdown = false,
                targetEpochMs = 0L,
                isPaused = !item.isChronometerRunning,
                color = callGreen,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item.actions.forEach { action ->
                val isReject = action.title.toString().contains("decline", true) ||
                    action.title.toString().contains("end", true) ||
                    action.title.toString().contains("hang", true)
                FilledTonalButton(
                    onClick = { sendPendingIntentSafely(action.actionIntent) ?: onOpenApp() },
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isReject) Color(0xFFEF4444) else callGreen,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                ) {
                    Text(
                        text = action.title.toString(),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                    )
                }
            }
            if (item.actions.isEmpty()) {
                FilledTonalButton(
                    onClick = onOpenApp,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open Call", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

@Composable
private fun TimerExpandedContent(
    item: DynamicIslandItem.TimerItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onOpenApp: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = onColor,
                        maxLines = 1,
                    )
                    if (item.subText.isNotEmpty()) {
                        Text(
                            text = item.subText,
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            LiveTimerText(
                baseElapsedMs = 0L,
                isCountdown = item.isCountdown,
                targetEpochMs = item.targetOrBaseTimeMs,
                isPaused = item.isPaused,
                color = accentColor,
                large = true,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item.actions.forEach { action ->
                FilledTonalButton(
                    onClick = { sendPendingIntentSafely(action.actionIntent) ?: onOpenApp() },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentColor.copy(alpha = 0.2f),
                        contentColor = onColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                ) {
                    Text(action.title.toString(), style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
            if (item.actions.isEmpty()) {
                FilledTonalButton(
                    onClick = onOpenApp,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open Clock", style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
        }
    }
}

@Composable
private fun SystemEventExpandedContent(
    item: DynamicIslandItem.SystemEventItem,
    accentColor: Color,
    onColor: Color,
    mutedColor: Color,
    onCollapse: () -> Unit,
) {
    val tint = systemEventTintFor(item.kind, accentColor)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onCollapse),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tint.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = systemEventIconFor(item.kind),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onColor,
                    maxLines = 1,
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    maxLines = 2,
                )
            }
            Text(
                text = item.badgeText,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = tint,
            )
        }

        if (item.levelPercent != null) {
            LinearProgressIndicator(
                progress = { (item.levelPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = tint,
                trackColor = onColor.copy(alpha = 0.16f),
            )
        }
    }
}

@Composable
private fun AudioWaveformBars(
    isPlaying: Boolean,
    color: Color,
    barHeight: Dp = 14.dp,
) {
    val transition = rememberInfiniteTransition(label = "di_waveform")
    val barFactors = listOf(0.45f, 0.9f, 0.65f, 0.8f)
    val animatedValues = barFactors.mapIndexed { idx, base ->
        if (isPlaying) {
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = base.coerceAtLeast(0.75f),
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 360 + idx * 90,
                        easing = FastOutSlowInEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar_$idx",
            ).value
        } else {
            0.28f
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(barHeight),
    ) {
        animatedValues.forEach { factor ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(factor)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun LiveTimerText(
    baseElapsedMs: Long,
    isCountdown: Boolean,
    targetEpochMs: Long,
    isPaused: Boolean,
    color: Color,
    large: Boolean = false,
) {
    var displayText by remember { mutableStateOf("0:00") }

    LaunchedEffect(baseElapsedMs, isCountdown, targetEpochMs, isPaused) {
        while (true) {
            val seconds = if (isCountdown) {
                ((targetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)) / 1000L
            } else if (baseElapsedMs > 0L) {
                ((SystemClock.elapsedRealtime() - baseElapsedMs).coerceAtLeast(0L)) / 1000L
            } else {
                ((System.currentTimeMillis() - targetEpochMs).coerceAtLeast(0L)) / 1000L
            }
            val hrs = seconds / 3600L
            val mins = (seconds % 3600L) / 60L
            val secs = seconds % 60L
            displayText = if (hrs > 0) {
                "%d:%02d:%02d".format(hrs, mins, secs)
            } else {
                "%d:%02d".format(mins, secs)
            }
            if (isPaused) break
            delay(1_000L)
        }
    }

    Text(
        text = displayText,
        style = if (large) {
            MaterialTheme.typography.headlineSmallEmphasized.copy(fontFeatureSettings = "tnum")
        } else {
            MaterialTheme.typography.labelSmallEmphasized.copy(fontFeatureSettings = "tnum")
        },
        color = color,
        maxLines = 1,
    )
}

@Composable
private fun AppOrBitmapAvatar(
    bitmap: Bitmap?,
    icon: Icon?,
    tint: Color,
    size: Dp,
) {
    val context = LocalContext.current
    val drawable = remember(icon) {
        runCatching { icon?.loadDrawable(context) }.getOrNull()
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null && !bitmap.isRecycled -> {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            drawable != null -> {
                Image(
                    painter = rememberDrawablePainter(drawable),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.72f),
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(size * 0.6f),
                )
            }
        }
    }
}

private fun navigationIconFor(kind: NavigationDirectionKind): ImageVector = when (kind) {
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
    0 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    1, 2, 3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WbSunny
}

private fun systemEventIconFor(kind: SystemEventKind): ImageVector = when (kind) {
    SystemEventKind.CHARGING -> Icons.Rounded.BatteryChargingFull
    SystemEventKind.BATTERY_LOW -> Icons.Rounded.BatteryAlert
    SystemEventKind.BLUETOOTH_CONNECTED -> Icons.Rounded.Bluetooth
    SystemEventKind.BLUETOOTH_DISCONNECTED -> Icons.Rounded.BluetoothDisabled
    SystemEventKind.RINGER_SILENT -> Icons.Rounded.NotificationsOff
    SystemEventKind.RINGER_VIBRATE -> Icons.Rounded.Vibration
    SystemEventKind.RINGER_NORMAL -> Icons.Rounded.VolumeUp
}

private fun systemEventTintFor(kind: SystemEventKind, fallback: Color): Color = when (kind) {
    SystemEventKind.CHARGING -> Color(0xFF4ADE80)
    SystemEventKind.BATTERY_LOW -> Color(0xFFF87171)
    SystemEventKind.BLUETOOTH_CONNECTED -> Color(0xFF60A5FA)
    SystemEventKind.BLUETOOTH_DISCONNECTED -> Color(0xFF94A3B8)
    SystemEventKind.RINGER_SILENT -> Color(0xFFFBBF24)
    SystemEventKind.RINGER_VIBRATE -> fallback
    SystemEventKind.RINGER_NORMAL -> fallback
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

private fun sendPendingIntentSafely(pendingIntent: PendingIntent?): Unit? {
    if (pendingIntent == null) return null
    return runCatching { pendingIntent.send() }.getOrNull()
}
