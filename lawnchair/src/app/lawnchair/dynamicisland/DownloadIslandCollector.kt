package app.lawnchair.dynamicisland

import android.app.Notification
import android.content.Context
import android.os.Bundle
import android.service.notification.StatusBarNotification
import app.lawnchair.NotificationManager
import app.lawnchair.getAppName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DownloadIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _downloads = MutableStateFlow<List<DynamicIslandItem.DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DynamicIslandItem.DownloadItem>> = _downloads.asStateFlow()

    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true
        scope.launch {
            NotificationManager.INSTANCE.get(context).notifications.collect { sbns ->
                val items = sbns.filter(::isProgressDownloadNotification)
                    .mapNotNull(::parseDownload)
                    .sortedByDescending { it.timestampMs }
                _downloads.value = items
            }
        }
    }

    private fun parseDownload(sbn: StatusBarNotification): DynamicIslandItem.DownloadItem? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: Bundle.EMPTY
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0).coerceAtLeast(0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        if (max <= 0 && !indeterminate) return null

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: context.getAppName(sbn.packageName).toString()

        val status = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            ?: ""

        return DynamicIslandItem.DownloadItem(
            id = "dl:${sbn.key}",
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            timestampMs = sbn.postTime,
            contentIntent = notif.contentIntent,
            title = title,
            statusText = status,
            progress = progress,
            maxProgress = max,
            isIndeterminate = indeterminate,
            appIcon = notif.smallIcon,
        )
    }

    companion object {
        fun isProgressDownloadNotification(sbn: StatusBarNotification): Boolean {
            val notif = sbn.notification ?: return false
            if (notif.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) return false
            val extras = notif.extras ?: return false
            val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            val isProgressFlag = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                notif.category == Notification.CATEGORY_PROGRESS
            return isProgressFlag && (max > 0 || indeterminate)
        }
    }
}
