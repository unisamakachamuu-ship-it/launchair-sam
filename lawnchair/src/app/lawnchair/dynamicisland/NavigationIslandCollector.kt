package app.lawnchair.dynamicisland

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.service.notification.StatusBarNotification
import app.lawnchair.NotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NavigationIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _navigationItem = MutableStateFlow<DynamicIslandItem.NavigationItem?>(null)
    val navigationItem: StateFlow<DynamicIslandItem.NavigationItem?> = _navigationItem.asStateFlow()

    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true
        scope.launch {
            NotificationManager.INSTANCE.get(context).notifications.collect { sbns ->
                val nav = sbns.firstOrNull(::isNavigationNotification)?.let(::parseNavigation)
                _navigationItem.value = nav
            }
        }
    }

    private fun parseNavigation(sbn: StatusBarNotification): DynamicIslandItem.NavigationItem? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: Bundle.EMPTY

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val rawSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        if (rawTitle.isEmpty() && rawText.isEmpty()) return null

        val combined = listOf(rawTitle, rawText, rawSubText).filter { it.isNotEmpty() }.joinToString(" • ")
        val distanceMatch = DISTANCE_REGEX.find(rawTitle) ?: DISTANCE_REGEX.find(rawText)
        val distanceText = distanceMatch?.value ?: ""

        val etaMatch = ETA_REGEX.find(rawSubText) ?: ETA_REGEX.find(rawText)
        val etaText = etaMatch?.value ?: rawSubText

        val instruction = when {
            rawText.isNotEmpty() && rawTitle.isNotEmpty() -> {
                if (distanceText.isNotEmpty() && rawTitle.contains(distanceText)) {
                    rawText
                } else {
                    "$rawTitle • $rawText"
                }
            }
            rawTitle.isNotEmpty() -> rawTitle
            else -> rawText
        }

        val maneuverBitmap = notification.getLargeIcon()?.loadDrawable(context)?.toBitmapSafe()
        val directionKind = inferDirection(combined)

        return DynamicIslandItem.NavigationItem(
            id = "nav:${sbn.packageName}",
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            timestampMs = sbn.postTime,
            contentIntent = notification.contentIntent,
            distanceText = distanceText.ifEmpty { "NAV" },
            instruction = instruction,
            etaText = etaText,
            directionKind = directionKind,
            maneuverIcon = maneuverBitmap,
            appIcon = notification.smallIcon,
        )
    }

    private fun inferDirection(text: String): NavigationDirectionKind {
        val lower = text.lowercase()
        return when {
            "u-turn" in lower || "uturn" in lower -> NavigationDirectionKind.UTURN
            "roundabout" in lower || "rotary" in lower -> NavigationDirectionKind.ROUNDABOUT
            "slight left" in lower || "keep left" in lower -> NavigationDirectionKind.SLIGHT_LEFT
            "slight right" in lower || "keep right" in lower -> NavigationDirectionKind.SLIGHT_RIGHT
            "left" in lower -> NavigationDirectionKind.LEFT
            "right" in lower -> NavigationDirectionKind.RIGHT
            "destination" in lower || "arrive" in lower -> NavigationDirectionKind.DESTINATION
            else -> NavigationDirectionKind.STRAIGHT
        }
    }

    private fun Drawable.toBitmapSafe(): Bitmap? {
        if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
            return bitmap
        }
        val w = intrinsicWidth.coerceIn(24, 128)
        val h = intrinsicHeight.coerceIn(24, 128)
        return runCatching {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            setBounds(0, 0, w, h)
            draw(canvas)
            bmp
        }.getOrNull()
    }

    companion object {
        private val NAVIGATION_PACKAGES = setOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.here.app.maps",
            "net.osmand",
            "net.osmand.plus",
            "com.sygic.aura",
            "com.mapfactor.navigator",
        )

        private val DISTANCE_REGEX = Regex(
            """\b\d+(?:[.,]\d+)?\s?(?:m|km|ft|mi|yd|meters|miles)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ETA_REGEX = Regex(
            """\b(?:\d+\s?(?:hr|hrs|h)\s?)?\d+\s?(?:min|mins|m)\b""",
            RegexOption.IGNORE_CASE,
        )

        fun isNavigationNotification(sbn: StatusBarNotification): Boolean {
            val notif = sbn.notification ?: return false
            val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notif.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            if (!isOngoing) return false
            if (notif.category == Notification.CATEGORY_NAVIGATION) return true
            if (sbn.packageName in NAVIGATION_PACKAGES) {
                val extras = notif.extras ?: return false
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                return DISTANCE_REGEX.containsMatchIn(title) ||
                    DISTANCE_REGEX.containsMatchIn(text) ||
                    ETA_REGEX.containsMatchIn(text)
            }
            return false
        }
    }
}
