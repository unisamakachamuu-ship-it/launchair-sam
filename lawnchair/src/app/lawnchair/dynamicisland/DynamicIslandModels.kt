package app.lawnchair.dynamicisland

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.session.MediaController
import kotlinx.serialization.Serializable

@Serializable
enum class DynamicIslandModuleType(val defaultPriority: Int) {
    CALLS(0),
    NAVIGATION(1),
    TIMERS(2),
    MEDIA(3),
    DOWNLOADS(4),
    NOTIFICATIONS(5),
    SYSTEM(6),
    WEATHER(7),
    ;

    companion object {
        val DEFAULT_ORDER: List<DynamicIslandModuleType> = entries.sortedBy { it.defaultPriority }
    }
}

enum class DynamicIslandPositionPreset {
    S24_ULTRA_DEFAULT,
    CENTERED_PILL,
    BELOW_CUTOUT,
    CUSTOM,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandPositionPreset = entries.firstOrNull { it.name == value } ?: S24_ULTRA_DEFAULT
    }
}

enum class DynamicIslandStyle {
    SOLID_AMOLED,
    TONAL_M3,
    FROSTED_GLASS,
    OUTLINE_GLOW,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandStyle = entries.firstOrNull { it.name == value } ?: SOLID_AMOLED
    }
}

enum class DynamicIslandColorMode {
    MATERIAL_YOU,
    PITCH_BLACK,
    FROSTED_GLASS,
    CUSTOM_ACCENT,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandColorMode = entries.firstOrNull { it.name == value } ?: PITCH_BLACK
    }
}

enum class DynamicIslandMotionPreset(
    val dampingRatio: Float,
    val stiffness: Float,
) {
    EXPRESSIVE_BOUNCY(dampingRatio = 0.68f, stiffness = 420f),
    SMOOTH_STANDARD(dampingRatio = 0.85f, stiffness = 360f),
    SNAPPY_FAST(dampingRatio = 0.78f, stiffness = 680f),
    ;

    companion object {
        fun fromString(value: String): DynamicIslandMotionPreset = entries.firstOrNull { it.name == value } ?: EXPRESSIVE_BOUNCY
    }
}

enum class DynamicIslandGestureAction {
    OPEN_APP,
    TOGGLE_EXPAND,
    PLAY_PAUSE_OR_PRIMARY,
    DISMISS,
    NONE,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandGestureAction = entries.firstOrNull { it.name == value } ?: OPEN_APP
    }
}

enum class DynamicIslandSwipeAction {
    SWITCH_OR_DISMISS,
    SWITCH_ONLY,
    DISMISS_ONLY,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandSwipeAction = entries.firstOrNull { it.name == value } ?: SWITCH_OR_DISMISS
    }
}

enum class DynamicIslandAppFilterMode {
    BLOCKLIST,
    ALLOWLIST,
    ;

    companion object {
        fun fromString(value: String): DynamicIslandAppFilterMode = entries.firstOrNull { it.name == value } ?: BLOCKLIST
    }
}

data class DynamicIslandDimensions(
    val offsetX: Float = 0f,
    val offsetY: Float = 9f,
    val compactWidth: Float = 126f,
    val compactHeight: Float = 34f,
    val expandedWidth: Float = 364f,
    val expandedHeight: Float = 196f,
    val horizontalPadding: Float = 12f,
    val cornerRadius: Float = 28f,
) {
    companion object {
        val S24_ULTRA_DEFAULT = DynamicIslandDimensions(
            offsetX = 0f,
            offsetY = 9f,
            compactWidth = 126f,
            compactHeight = 34f,
            expandedWidth = 364f,
            expandedHeight = 196f,
            horizontalPadding = 12f,
            cornerRadius = 28f,
        )

        val CENTERED_PILL = DynamicIslandDimensions(
            offsetX = 0f,
            offsetY = 12f,
            compactWidth = 138f,
            compactHeight = 36f,
            expandedWidth = 364f,
            expandedHeight = 196f,
            horizontalPadding = 12f,
            cornerRadius = 28f,
        )

        val BELOW_CUTOUT = DynamicIslandDimensions(
            offsetX = 0f,
            offsetY = 44f,
            compactWidth = 156f,
            compactHeight = 36f,
            expandedWidth = 364f,
            expandedHeight = 196f,
            horizontalPadding = 12f,
            cornerRadius = 26f,
        )
    }
}

data class DynamicIslandPalette(
    val containerColor: Int,
    val accentColor: Int,
    val visualizerColor: Int,
    val borderColor: Int,
    val onContainerColor: Int,
    val onContainerMutedColor: Int,
    val isFromMediaArt: Boolean = false,
)

data class CutoutMetricsDp(
    val hasTopCenterCutout: Boolean,
    val cutoutCenterXOffsetDp: Float,
    val cutoutTopDp: Float,
    val cutoutWidthDp: Float,
    val cutoutHeightDp: Float,
    val isLandscape: Boolean,
    val isFullscreenImmersive: Boolean,
)

data class NotificationActionItem(
    val title: CharSequence,
    val actionIntent: PendingIntent?,
    val hasRemoteInput: Boolean = false,
    val remoteInputs: List<RemoteInput> = emptyList(),
)

enum class SmartspaceThemeStyle(val storageKey: String) {
    CARD("card"),
    MINIMAL("minimal"),
    ;

    companion object {
        fun fromString(raw: String?): SmartspaceThemeStyle =
            entries.firstOrNull { it.storageKey.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: CARD
    }
}

data class DeviceStatusSnapshot(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val chargeWatts: Float = 0f,
    val isConnected: Boolean = false,
    val isWifi: Boolean = false,
    val signalBars: Int = 0,
    val signalLabel: String = "Offline",
)

data class SmartspaceInteractiveState(
    val isEnabled: Boolean = false,
    val themeStyle: SmartspaceThemeStyle = SmartspaceThemeStyle.CARD,
    val expandGestureEnabled: Boolean = true,
    val isScreenInteractive: Boolean = true,
    val activeQueue: List<DynamicIslandItem> = emptyList(),
    val selectedSlideIndex: Int = 0,
    val weatherItem: DynamicIslandItem.WeatherItem? = null,
    val deviceStatus: DeviceStatusSnapshot = DeviceStatusSnapshot(),
    val mediaSurfaceTint: Int? = null,
    val mediaVibrantAccent: Int? = null,
    val inlineReplyEnabled: Boolean = true,
) {
    /** Total slides: Slide 0 is always Day/Time/Weather/Signal/Battery; Slides 1..N are active items. */
    val totalSlides: Int
        get() = 1 + activeQueue.size

    val clampedSlideIndex: Int
        get() = selectedSlideIndex.coerceIn(0, totalSlides - 1)

    val currentItem: DynamicIslandItem?
        get() = if (clampedSlideIndex == 0) {
            null
        } else {
            activeQueue.getOrNull(clampedSlideIndex - 1)
        }
}

sealed interface DynamicIslandItem {
    val id: String
    val moduleType: DynamicIslandModuleType
    val packageName: String?
    val timestampMs: Long
    val isTransientBoost: Boolean
    val contentIntent: PendingIntent?

    data class MediaItem(
        override val id: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val title: String,
        val artist: String,
        val album: String,
        val appName: String,
        val isPlaying: Boolean,
        val durationMs: Long,
        val positionMs: Long,
        val artwork: Bitmap?,
        val appIcon: Icon?,
        val controller: MediaController? = null,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.MEDIA
        override val isTransientBoost = false
    }

    data class NotificationItem(
        override val id: String,
        val sbnKey: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val appName: String,
        val senderOrTitle: String,
        val messagePreview: String,
        val appIcon: Icon?,
        val largeIconBitmap: Bitmap?,
        val actions: List<NotificationActionItem>,
        override val isTransientBoost: Boolean = true,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.NOTIFICATIONS
    }

    data class NavigationItem(
        override val id: String,
        val sbnKey: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val distanceText: String,
        val instruction: String,
        val etaText: String,
        val directionKind: NavigationDirectionKind,
        val maneuverIcon: Bitmap?,
        val appIcon: Icon?,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.NAVIGATION
        override val isTransientBoost = false
    }

    data class DownloadItem(
        override val id: String,
        val sbnKey: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val title: String,
        val statusText: String,
        val progress: Int,
        val maxProgress: Int,
        val isIndeterminate: Boolean,
        val appIcon: Icon?,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.DOWNLOADS
        override val isTransientBoost = false

        val percent: Int
            get() = if (maxProgress > 0) ((progress.toFloat() / maxProgress) * 100f).toInt().coerceIn(0, 100) else 0
    }

    data class WeatherItem(
        override val id: String,
        override val timestampMs: Long,
        val temperatureText: String,
        val conditionText: String,
        val highLowText: String,
        val humidityText: String,
        val rainChanceText: String,
        val locationLabel: String,
        val weatherCode: Int,
        val isDay: Boolean,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.WEATHER
        override val packageName: String? = null
        override val contentIntent: PendingIntent? = null
        override val isTransientBoost = false
    }

    data class CallItem(
        override val id: String,
        val sbnKey: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val callerName: String,
        val statusText: String,
        val isIncoming: Boolean,
        val baseElapsedRealtimeMs: Long,
        val isChronometerRunning: Boolean,
        val avatarBitmap: Bitmap?,
        val actions: List<NotificationActionItem>,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.CALLS
        override val isTransientBoost = isIncoming
    }

    data class TimerItem(
        override val id: String,
        val sbnKey: String,
        override val packageName: String,
        override val timestampMs: Long,
        override val contentIntent: PendingIntent?,
        val label: String,
        val subText: String,
        val targetOrBaseTimeMs: Long,
        val isCountdown: Boolean,
        val isPaused: Boolean,
        val actions: List<NotificationActionItem>,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.TIMERS
        override val isTransientBoost = false
    }

    data class SystemEventItem(
        override val id: String,
        override val timestampMs: Long,
        val kind: SystemEventKind,
        val title: String,
        val subtitle: String,
        val badgeText: String,
        val levelPercent: Int? = null,
        override val isTransientBoost: Boolean = true,
    ) : DynamicIslandItem {
        override val moduleType = DynamicIslandModuleType.SYSTEM
        override val packageName: String? = null
        override val contentIntent: PendingIntent? = null
    }
}

enum class NavigationDirectionKind {
    STRAIGHT,
    LEFT,
    RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    UTURN,
    ROUNDABOUT,
    DESTINATION,
}

enum class SystemEventKind {
    CHARGING,
    BATTERY_LOW,
    BLUETOOTH_CONNECTED,
    BLUETOOTH_DISCONNECTED,
    RINGER_SILENT,
    RINGER_VIBRATE,
    RINGER_NORMAL,
}

data class DynamicIslandUiState(
    val isEnabled: Boolean = false,
    val isExpanded: Boolean = false,
    val isHiddenByFullscreenOrLandscape: Boolean = false,
    val primaryItem: DynamicIslandItem? = null,
    val secondaryItem: DynamicIslandItem? = null,
    val activeQueue: List<DynamicIslandItem> = emptyList(),
    val selectedIndex: Int = 0,
    val dimensions: DynamicIslandDimensions = DynamicIslandDimensions.S24_ULTRA_DEFAULT,
    val cutoutMetrics: CutoutMetricsDp? = null,
    val style: DynamicIslandStyle = DynamicIslandStyle.SOLID_AMOLED,
    val colorMode: DynamicIslandColorMode = DynamicIslandColorMode.PITCH_BLACK,
    val dynamicMediaColor: Boolean = true,
    val customAccentColorInt: Int = 0xFF007FFF.toInt(),
    val opacity: Float = 0.94f,
    val motionPreset: DynamicIslandMotionPreset = DynamicIslandMotionPreset.EXPRESSIVE_BOUNCY,
    val bounciness: Float = 0.72f,
    val animationSpeed: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
)
