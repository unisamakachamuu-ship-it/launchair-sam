package app.lawnchair.dynamicisland

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import app.lawnchair.LawnchairApp
import app.lawnchair.ui.preferences.components.isNotificationServiceEnabled
import com.android.launcher3.notification.NotificationListener
import com.android.launcher3.settings.SettingsActivity.EXTRA_FRAGMENT_ARGS
import com.android.launcher3.settings.SettingsActivity.EXTRA_FRAGMENT_HIGHLIGHT_KEY

data class DynamicIslandPermissionStatus(
    val overlayGranted: Boolean,
    val accessibilityGranted: Boolean,
    val notificationListenerGranted: Boolean,
    val postNotificationsGranted: Boolean,
    val locationGranted: Boolean,
    val bluetoothConnectGranted: Boolean,
) {
    val canShowOverlay: Boolean
        get() = overlayGranted || accessibilityGranted

    val corePermissionsGranted: Boolean
        get() = canShowOverlay && notificationListenerGranted
}

object DynamicIslandPermissions {

    fun checkStatus(context: Context): DynamicIslandPermissionStatus {
        val overlayGranted = Settings.canDrawOverlays(context)
        val accessibilityGranted = LawnchairApp.instance.isAccessibilityServiceBound()
        val notificationListenerGranted = isNotificationServiceEnabled(context)
        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val locationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val bluetoothConnectGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return DynamicIslandPermissionStatus(
            overlayGranted = overlayGranted,
            accessibilityGranted = accessibilityGranted,
            notificationListenerGranted = notificationListenerGranted,
            postNotificationsGranted = postNotificationsGranted,
            locationGranted = locationGranted,
            bluetoothConnectGranted = bluetoothConnectGranted,
        )
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri(),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationListenerSettings(context: Context) {
        val cn = ComponentName(context, NotificationListener::class.java)
        val showFragmentArgs = Bundle().apply {
            putString(EXTRA_FRAGMENT_HIGHLIGHT_KEY, cn.flattenToString())
        }
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_FRAGMENT_HIGHLIGHT_KEY, cn.flattenToString())
            putExtra(EXTRA_FRAGMENT_ARGS, showFragmentArgs)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
