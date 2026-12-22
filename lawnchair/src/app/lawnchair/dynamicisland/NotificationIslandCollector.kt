package app.lawnchair.dynamicisland

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.service.notification.StatusBarNotification
import app.lawnchair.NotificationManager
import app.lawnchair.getAppName
import com.android.launcher3.notification.NotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _notifications = MutableStateFlow<List<DynamicIslandItem.NotificationItem>>(emptyList())
    val notifications: StateFlow<List<DynamicIslandItem.NotificationItem>> = _notifications.asStateFlow()

    private val dismissedKeys = mutableMapOf<String, Long>()
    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true
        scope.launch {
            NotificationManager.INSTANCE.get(context).notifications.collect { sbns ->
                processNotifications(sbns)
            }
        }
    }

    fun dismissNotification(item: DynamicIslandItem.NotificationItem, cancelInSystemShade: Boolean = true) {
        dismissedKeys[item.sbnKey] = item.timestampMs
        _notifications.value = _notifications.value.filterNot { it.sbnKey == item.sbnKey }
        if (cancelInSystemShade) {
            NotificationListener.getInstanceIfConnected()?.cancelNotificationSafely(item.sbnKey)
        }
    }

    fun dismissAllNotifications(cancelInSystemShade: Boolean = true) {
        val current = _notifications.value
        current.forEach { item ->
            dismissedKeys[item.sbnKey] = item.timestampMs
            if (cancelInSystemShade) {
                NotificationListener.getInstanceIfConnected()?.cancelNotificationSafely(item.sbnKey)
            }
        }
        _notifications.value = emptyList()
    }

    fun sendInlineReply(item: DynamicIslandItem.NotificationItem, replyText: String): Boolean {
        val trimmed = replyText.trim()
        if (trimmed.isEmpty()) return false
        val replyAction = item.actions.firstOrNull { it.hasRemoteInput && it.actionIntent != null }
            ?: return false
        val pendingIntent = replyAction.actionIntent ?: return false
        val remoteInputs = replyAction.remoteInputs.toTypedArray()
        if (remoteInputs.isEmpty()) return false

        return runCatching {
            val fillInIntent = Intent()
            val results = Bundle()
            remoteInputs.forEach { input ->
                results.putCharSequence(input.resultKey, trimmed)
            }
            RemoteInput.addResultsToIntent(remoteInputs, fillInIntent, results)
            pendingIntent.send(context, 0, fillInIntent)
            dismissNotification(item, cancelInSystemShade = false)
            true
        }.getOrDefault(false)
    }

    private fun processNotifications(sbns: List<StatusBarNotification>) {
        val activeKeys = sbns.mapTo(HashSet()) { it.key }
        dismissedKeys.keys.retainAll(activeKeys)

        val now = System.currentTimeMillis()
        val mapped = sbns.mapNotNull { sbn -> toIslandNotification(sbn, now) }
            .sortedByDescending { it.timestampMs }
            .distinctBy { "${it.packageName}:${it.senderOrTitle}" }
            .take(MAX_ACTIVE_NOTIFICATIONS)

        _notifications.value = mapped
    }

    private fun toIslandNotification(sbn: StatusBarNotification, now: Long): DynamicIslandItem.NotificationItem? {
        val pkg = sbn.packageName
        if (pkg == context.packageName || pkg in IGNORED_SYSTEM_PACKAGES) return null

        // Ignore stale notifications older than 30 minutes so old shade clutter doesn't crowd the island
        if ((now - sbn.postTime) > MAX_NOTIFICATION_AGE_MS) return null

        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: Bundle.EMPTY
        val flags = notification.flags

        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        if ((flags and Notification.FLAG_NO_CLEAR) != 0) return null
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null
        if (notification.category == Notification.CATEGORY_CALL) return null
        if (notification.category == Notification.CATEGORY_NAVIGATION) return null
        if (notification.category == Notification.CATEGORY_SERVICE) return null
        if (NavigationIslandCollector.isNavigationNotification(sbn)) return null
        if (DownloadIslandCollector.isProgressDownloadNotification(sbn)) return null
        if (SystemEventsIslandCollector.isTimerNotification(sbn)) return null

        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        if (isOngoing) return null

        val dismissedTs = dismissedKeys[sbn.key]
        if (dismissedTs != null && sbn.postTime <= dismissedTs) {
            return null
        }

        val sender = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: context.getAppName(pkg).toString()

        val message = extractMessagePreview(extras) ?: return null
        val largeBitmap = (notification.getLargeIcon()?.loadDrawable(context) as? BitmapDrawable)?.bitmap
        val actions = notification.actions.orEmpty()
            .take(3)
            .mapNotNull { action ->
                val title = action.title ?: return@mapNotNull null
                val remoteInputList = action.remoteInputs?.toList().orEmpty()
                NotificationActionItem(
                    title = title,
                    actionIntent = action.actionIntent,
                    hasRemoteInput = remoteInputList.isNotEmpty(),
                    remoteInputs = remoteInputList,
                )
            }

        return DynamicIslandItem.NotificationItem(
            id = "notif:${sbn.key}",
            sbnKey = sbn.key,
            packageName = pkg,
            timestampMs = sbn.postTime,
            contentIntent = notification.contentIntent,
            appName = context.getAppName(pkg).toString(),
            senderOrTitle = sender,
            messagePreview = message,
            appIcon = notification.smallIcon,
            largeIconBitmap = largeBitmap,
            actions = actions,
            isTransientBoost = (now - sbn.postTime) < TRANSIENT_BOOST_WINDOW_MS,
        )
    }

    private fun extractMessagePreview(extras: Bundle): String? {
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        if (!bigText.isNullOrEmpty()) return bigText

        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        if (!text.isNullOrEmpty()) return text

        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        val lastLine = textLines?.lastOrNull()?.toString()?.trim()
        if (!lastLine.isNullOrEmpty()) return lastLine

        return null
    }

    companion object {
        private const val TRANSIENT_BOOST_WINDOW_MS = 10_000L
        private const val MAX_NOTIFICATION_AGE_MS = 30 * 60 * 1_000L
        private const val MAX_ACTIVE_NOTIFICATIONS = 4

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.samsung.android.lool",
            "com.samsung.android.app.smartcapture",
        )
    }
}
