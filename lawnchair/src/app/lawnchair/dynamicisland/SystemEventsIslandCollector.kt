package app.lawnchair.dynamicisland

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import app.lawnchair.NotificationManager
import app.lawnchair.getAppName
import app.lawnchair.util.formatShortElapsedTimeRoundingUpToMinutes
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SystemEventsIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _callItem = MutableStateFlow<DynamicIslandItem.CallItem?>(null)
    val callItem: StateFlow<DynamicIslandItem.CallItem?> = _callItem.asStateFlow()

    private val _timerItem = MutableStateFlow<DynamicIslandItem.TimerItem?>(null)
    val timerItem: StateFlow<DynamicIslandItem.TimerItem?> = _timerItem.asStateFlow()

    private val _systemEvent = MutableStateFlow<DynamicIslandItem.SystemEventItem?>(null)
    val systemEvent: StateFlow<DynamicIslandItem.SystemEventItem?> = _systemEvent.asStateFlow()

    private val _deviceStatus = MutableStateFlow(DeviceStatusSnapshot())
    val deviceStatus: StateFlow<DeviceStatusSnapshot> = _deviceStatus.asStateFlow()

    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val telephonyManager = context.getSystemService(TelephonyManager::class.java)
    private var transientExpireJob: Job? = null
    private var notificationsJob: Job? = null
    private var isStarted = false
    private var isScreenInteractive = true
    private var receiverRegistered = false
    private var networkCallbackRegistered = false
    private var lastChargingState: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lowBatteryAlertedForCycle = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkSignalOnly()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateSignalFromCapabilities(networkCapabilities)
        }

        override fun onLost(network: Network) {
            refreshNetworkSignalOnly()
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryChanged(intent)
                Intent.ACTION_POWER_CONNECTED -> showChargingEvent(intent)
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastChargingState = false
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(intent, connected = true)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(intent, connected = false)
                AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerModeChanged(intent)
            }
        }
    }

    fun start() {
        if (isStarted) return
        isStarted = true
        if (isScreenInteractive) {
            registerScreenObservers()
            refreshDeviceStatusSnapshot()
        }

        notificationsJob?.cancel()
        notificationsJob = scope.launch {
            NotificationManager.INSTANCE.get(context).notifications.collect { sbns ->
                _callItem.value = sbns.firstOrNull(::isCallNotification)?.let(::parseCall)
                _timerItem.value = sbns.firstOrNull(::isTimerNotification)?.let(::parseTimer)
            }
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        unregisterScreenObservers()
        notificationsJob?.cancel()
        notificationsJob = null
        transientExpireJob?.cancel()
        _callItem.value = null
        _timerItem.value = null
        _systemEvent.value = null
    }

    fun setScreenInteractive(interactive: Boolean) {
        if (isScreenInteractive == interactive) return
        isScreenInteractive = interactive
        if (!isStarted) return
        if (interactive) {
            registerScreenObservers()
            refreshDeviceStatusSnapshot()
        } else {
            unregisterScreenObservers()
        }
    }

    private fun registerScreenObservers() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(
                context,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            receiverRegistered = true
        }
        if (!networkCallbackRegistered) {
            runCatching {
                connectivityManager?.registerDefaultNetworkCallback(networkCallback)
                networkCallbackRegistered = true
            }
        }
    }

    private fun unregisterScreenObservers() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(systemReceiver) }
            receiverRegistered = false
        }
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
    }

    fun refreshDeviceStatusSnapshot() {
        val sticky = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        if (sticky != null) {
            updateBatterySnapshotFromIntent(sticky, allowTransientAlerts = false)
        }
        refreshNetworkSignalOnly()
    }

    private fun handleBatteryChanged(intent: Intent) {
        updateBatterySnapshotFromIntent(intent, allowTransientAlerts = true)
    }

    private fun updateBatterySnapshotFromIntent(intent: Intent, allowTransientAlerts: Boolean) {
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val level = (
            100f * intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) /
                intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            ).roundToInt().coerceIn(0, 100)
        val watts = if (isCharging) computeChargingWatts(intent) else 0f

        _deviceStatus.value = _deviceStatus.value.copy(
            batteryPercent = level,
            isCharging = isCharging,
            chargeWatts = watts,
        )

        if (!allowTransientAlerts) {
            lastChargingState = isCharging
            return
        }

        if (lastChargingState == false && isCharging) {
            showChargingEvent(intent, level)
        }
        lastChargingState = isCharging

        if (isCharging) {
            lowBatteryAlertedForCycle = false
        } else if (level <= 15 && !lowBatteryAlertedForCycle) {
            lowBatteryAlertedForCycle = true
            emitTransientEvent(
                DynamicIslandItem.SystemEventItem(
                    id = "sys:battery_low",
                    timestampMs = System.currentTimeMillis(),
                    kind = SystemEventKind.BATTERY_LOW,
                    title = "Battery Low",
                    subtitle = "$level% remaining — connect charger",
                    badgeText = "$level%",
                    levelPercent = level,
                    isTransientBoost = true,
                ),
                durationMs = 6_000L,
            )
        }
    }

    private fun refreshNetworkSignalOnly() {
        val caps = runCatching {
            val active = connectivityManager?.activeNetwork ?: return@runCatching null
            connectivityManager?.getNetworkCapabilities(active)
        }.getOrNull()
        updateSignalFromCapabilities(caps)
    }

    private fun updateSignalFromCapabilities(caps: NetworkCapabilities?) {
        if (caps == null) {
            _deviceStatus.value = _deviceStatus.value.copy(
                isConnected = false,
                isWifi = false,
                signalBars = 0,
                signalLabel = "Offline",
            )
            return
        }
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    caps.signalStrength
                } else {
                    Int.MIN_VALUE
                }
                val bars = when {
                    rssi == Int.MIN_VALUE -> 3
                    rssi >= -55 -> 4
                    rssi >= -67 -> 3
                    rssi >= -77 -> 2
                    rssi >= -88 -> 1
                    else -> 0
                }
                _deviceStatus.value = _deviceStatus.value.copy(
                    isConnected = true,
                    isWifi = true,
                    signalBars = bars,
                    signalLabel = "Wi-Fi",
                )
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val bars = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { telephonyManager?.signalStrength?.level?.coerceIn(0, 4) }.getOrNull() ?: 2
                } else {
                    2
                }
                val label = resolveCellularLabel()
                _deviceStatus.value = _deviceStatus.value.copy(
                    isConnected = true,
                    isWifi = false,
                    signalBars = bars,
                    signalLabel = label,
                )
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                _deviceStatus.value = _deviceStatus.value.copy(
                    isConnected = true,
                    isWifi = false,
                    signalBars = 4,
                    signalLabel = "Ethernet",
                )
            }
            else -> {
                _deviceStatus.value = _deviceStatus.value.copy(
                    isConnected = false,
                    isWifi = false,
                    signalBars = 0,
                    signalLabel = "Offline",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveCellularLabel(): String {
        val type = runCatching { telephonyManager?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN }
            .getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        return when (type) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G"
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
            else -> "Mobile"
        }
    }

    private fun showChargingEvent(intent: Intent, knownLevel: Int? = null) {
        val level = knownLevel ?: run {
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (sticky != null) {
                (
                    100f * sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) /
                        sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    ).roundToInt().coerceIn(0, 100)
            } else {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
            }
        }
        val watts = computeChargingWatts(intent)
        val remainingMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { batteryManager?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
        } else {
            -1L
        }
        val title = when {
            watts >= 25f -> "Super Fast Charging"
            watts >= 15f -> "Fast Charging"
            else -> "Charging"
        }
        val subtitle = buildString {
            append("$level%")
            if (watts >= 2f) append(" • ${watts.roundToInt()}W")
            if (remainingMs > 60_000L) {
                append(" • ${formatShortElapsedTimeRoundingUpToMinutes(context, remainingMs)} left")
            }
        }
        emitTransientEvent(
            DynamicIslandItem.SystemEventItem(
                id = "sys:charging",
                timestampMs = System.currentTimeMillis(),
                kind = SystemEventKind.CHARGING,
                title = title,
                subtitle = subtitle,
                badgeText = "$level%",
                levelPercent = level,
                isTransientBoost = true,
            ),
            durationMs = 5_000L,
        )
    }

    private fun computeChargingWatts(intent: Intent): Float {
        return runCatching {
            val mv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val ua = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
            if (mv <= 0 || ua == Long.MIN_VALUE) return 0f
            (abs(ua) / 1_000_000f) * (mv / 1_000f)
        }.getOrDefault(0f)
    }

    @SuppressLint("MissingPermission")
    private fun handleBluetoothEvent(intent: Intent, connected: Boolean) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        val canReadName = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

        val deviceName = if (canReadName) {
            runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Bluetooth Device"
        } else {
            "Bluetooth Device"
        }

        emitTransientEvent(
            DynamicIslandItem.SystemEventItem(
                id = "sys:bt:${device.address}",
                timestampMs = System.currentTimeMillis(),
                kind = if (connected) SystemEventKind.BLUETOOTH_CONNECTED else SystemEventKind.BLUETOOTH_DISCONNECTED,
                title = deviceName,
                subtitle = if (connected) "Connected" else "Disconnected",
                badgeText = if (connected) "BT" else "OFF",
                isTransientBoost = true,
            ),
            durationMs = 4_500L,
        )
    }

    private fun handleRingerModeChanged(intent: Intent) {
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        if (lastRingerMode == null) {
            lastRingerMode = mode
            return
        }
        if (lastRingerMode == mode) return
        lastRingerMode = mode

        val (kind, title, badge) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Triple(SystemEventKind.RINGER_SILENT, "Silent Mode", "Mute")
            AudioManager.RINGER_MODE_VIBRATE -> Triple(SystemEventKind.RINGER_VIBRATE, "Vibrate Mode", "Vibrate")
            else -> Triple(SystemEventKind.RINGER_NORMAL, "Sound On", "Ring")
        }

        emitTransientEvent(
            DynamicIslandItem.SystemEventItem(
                id = "sys:ringer:$mode",
                timestampMs = System.currentTimeMillis(),
                kind = kind,
                title = title,
                subtitle = "Ringer profile updated",
                badgeText = badge,
                isTransientBoost = true,
            ),
            durationMs = 3_500L,
        )
    }

    private fun emitTransientEvent(item: DynamicIslandItem.SystemEventItem, durationMs: Long) {
        transientExpireJob?.cancel()
        _systemEvent.value = item
        transientExpireJob = scope.launch {
            delay(durationMs)
            if (_systemEvent.value?.id == item.id) {
                _systemEvent.value = null
            }
        }
    }

    private fun parseCall(sbn: StatusBarNotification): DynamicIslandItem.CallItem? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: Bundle.EMPTY
        val caller = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: context.getAppName(sbn.packageName).toString()
        val status = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val isIncoming = notif.fullScreenIntent != null ||
            status.contains("incoming", ignoreCase = true) ||
            status.contains("ringing", ignoreCase = true)
        val avatar = (notif.getLargeIcon()?.loadDrawable(context) as? BitmapDrawable)?.bitmap

        // Notification `when` is wall-clock epoch; convert to elapsedRealtime base for chronometer
        val baseElapsed = if (notif.`when` > 0L) {
            SystemClock.elapsedRealtime() - (System.currentTimeMillis() - notif.`when`)
        } else {
            SystemClock.elapsedRealtime()
        }

        val actions = notif.actions.orEmpty().take(3).mapNotNull { action ->
            val title = action.title ?: return@mapNotNull null
            NotificationActionItem(title = title, actionIntent = action.actionIntent)
        }

        return DynamicIslandItem.CallItem(
            id = "call:${sbn.key}",
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            timestampMs = sbn.postTime,
            contentIntent = notif.contentIntent,
            callerName = caller,
            statusText = status.ifEmpty { if (isIncoming) "Incoming call" else "Ongoing call" },
            isIncoming = isIncoming,
            baseElapsedRealtimeMs = baseElapsed,
            isChronometerRunning = notif.extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) == true || !isIncoming,
            avatarBitmap = avatar,
            actions = actions,
        )
    }

    private fun parseTimer(sbn: StatusBarNotification): DynamicIslandItem.TimerItem? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: Bundle.EMPTY
        val label = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Timer"
        val subText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val isCountdown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false) ||
            label.contains("timer", ignoreCase = true)
        val targetOrBase = if (notif.`when` > 0L) notif.`when` else System.currentTimeMillis()
        val isPaused = subText.contains("paused", ignoreCase = true)

        val actions = notif.actions.orEmpty().take(2).mapNotNull { action ->
            val title = action.title ?: return@mapNotNull null
            NotificationActionItem(title = title, actionIntent = action.actionIntent)
        }

        return DynamicIslandItem.TimerItem(
            id = "timer:${sbn.key}",
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            timestampMs = sbn.postTime,
            contentIntent = notif.contentIntent,
            label = label,
            subText = subText,
            targetOrBaseTimeMs = targetOrBase,
            isCountdown = isCountdown,
            isPaused = isPaused,
            actions = actions,
        )
    }

    companion object {
        private val CLOCK_PACKAGES = setOf(
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.android.deskclock",
            "com.oneplus.deskclock",
        )

        fun isCallNotification(sbn: StatusBarNotification): Boolean {
            val notif = sbn.notification ?: return false
            return notif.category == Notification.CATEGORY_CALL
        }

        fun isTimerNotification(sbn: StatusBarNotification): Boolean {
            val notif = sbn.notification ?: return false
            if (notif.category == Notification.CATEGORY_CALL || notif.category == Notification.CATEGORY_NAVIGATION) {
                return false
            }
            if (notif.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) return false
            val isChrono = notif.extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) == true
            val isClockOngoing = sbn.packageName in CLOCK_PACKAGES &&
                ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0)
            return isChrono || isClockOngoing
        }
    }
}
