package app.lawnchair.smartspace.provider

import android.app.Activity
import android.app.Notification
import android.app.Person
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.core.content.getSystemService
import app.lawnchair.BlankActivity
import app.lawnchair.NotificationManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.smartspace.model.SmartspaceAction
import app.lawnchair.smartspace.model.SmartspaceNotificationBadge
import app.lawnchair.smartspace.model.SmartspaceScores
import app.lawnchair.smartspace.model.SmartspaceTarget
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.components.isNotificationServiceEnabled
import app.lawnchair.ui.preferences.components.notificationDotsEnabled
import app.lawnchair.ui.preferences.navigation.General
import com.android.launcher3.R
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

class NotificationSummaryProvider(context: Context) :
    SmartspaceDataSource(
        context,
        R.string.smartspace_notifications,
        { smartspaceNotifications },
    ) {

    private val notificationManager = NotificationManager.INSTANCE.get(context)
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val dismissedBoostTimestamp = MutableStateFlow(0L)

    private val filterConfigFlow = combine(
        prefs2.smartspaceNotificationsWhatsApp.get(),
        prefs2.smartspaceNotificationsEmail.get(),
        prefs2.smartspaceNotificationsCalls.get(),
        prefs2.smartspaceNotificationsSms.get(),
        prefs2.smartspaceNotificationsHidePreviews.get(),
    ) { whatsApp, email, calls, sms, hidePreviews ->
        FilterConfig(
            whatsApp = whatsApp,
            email = email,
            calls = calls,
            sms = sms,
            hidePreviews = hidePreviews,
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val internalTargets: Flow<List<SmartspaceTarget>> = combine(
        notificationManager.notifications,
        filterConfigFlow,
        dismissedBoostTimestamp,
    ) { notifications, config, dismissedTs ->
        Triple(buildSummary(notifications, config), config, dismissedTs)
    }.flatMapLatest { (summary, config, dismissedTs) ->
        if (summary == null) {
            flowOf(emptyList())
        } else {
            val now = System.currentTimeMillis()
            val remainingBoostMs = if (summary.latestPostTime > dismissedTs) {
                (summary.latestPostTime + PRIORITY_BOOST_DURATION_MS) - now
            } else {
                0L
            }
            if (remainingBoostMs > 0L) {
                flow {
                    emit(listOf(createTarget(summary, config, boosted = true)))
                    delay(remainingBoostMs)
                    emit(listOf(createTarget(summary, config, boosted = false)))
                }
            } else {
                flowOf(listOf(createTarget(summary, config, boosted = false)))
            }
        }
    }

    fun dismissPriorityBoost(boostTimestamp: Long) {
        if (boostTimestamp > dismissedBoostTimestamp.value) {
            dismissedBoostTimestamp.value = boostTimestamp
        }
    }

    override suspend fun requiresSetup(): Boolean = isNotificationServiceEnabled(context = context).not() ||
        notificationDotsEnabled(context = context).first().not()

    override suspend fun startSetup(activity: Activity) {
        val intent = PreferenceActivity.createIntent(activity, General)
        val message = activity.getString(
            R.string.event_provider_missing_notification_dots,
            activity.getString(providerName),
        )
        BlankActivity.startBlankActivityDialog(
            activity,
            intent,
            activity.getString(R.string.title_missing_notification_access),
            message,
            context.getString(R.string.title_change_settings),
        )
    }

    private fun buildSummary(
        allNotifications: List<StatusBarNotification>,
        config: FilterConfig,
    ): NotificationSummary? {
        if (!config.anyEnabled) return null

        val defaultDialerPkg = runCatching {
            context.getSystemService<TelecomManager>()?.defaultDialerPackage
        }.getOrNull()
        val defaultSmsPkg = runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)
        }.getOrNull()

        val candidates = allNotifications.mapNotNull { sbn ->
            classifyNotification(
                sbn = sbn,
                config = config,
                defaultDialerPkg = defaultDialerPkg,
                defaultSmsPkg = defaultSmsPkg,
            )
        }
        if (candidates.isEmpty()) return null

        val deduplicated = deduplicateGroupSummaries(candidates)
        if (deduplicated.isEmpty()) return null

        val groupsByCategory = deduplicated
            .groupBy { it.category }
            .map { (category, items) ->
                val latest = items.maxWith(
                    compareBy<TrackedNotification> { it.isActiveCall }
                        .thenBy { it.postTime },
                )
                val count = items.sumOf { it.itemCount }.coerceAtLeast(1)
                CategoryGroup(
                    category = category,
                    count = count,
                    latestNotification = latest,
                )
            }
            .sortedWith(
                compareByDescending<CategoryGroup> { it.latestNotification.isActiveCall }
                    .thenByDescending { it.latestNotification.postTime },
            )

        if (groupsByCategory.isEmpty()) return null

        val headlineGroup = groupsByCategory.first()
        val latestPostTime = groupsByCategory.maxOf { it.latestNotification.postTime }

        return NotificationSummary(
            headlineGroup = headlineGroup,
            categoryGroups = groupsByCategory,
            latestPostTime = latestPostTime,
        )
    }

    private fun classifyNotification(
        sbn: StatusBarNotification,
        config: FilterConfig,
        defaultDialerPkg: String?,
        defaultSmsPkg: String?,
    ): TrackedNotification? {
        val pkg = sbn.packageName
        if (pkg == context.packageName) return null

        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: Bundle.EMPTY

        // Media sessions are already handled by NowPlayingProvider
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null

        val flags = notification.flags
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val notifCategory = notification.category

        val isCallNotification = notifCategory == Notification.CATEGORY_CALL
        val isMissedCallNotification = notifCategory == CATEGORY_MISSED_CALL

        // Ignore ongoing background/sync notifications except active phone/WhatsApp calls
        if (isOngoing && !isCallNotification) return null

        val category = when {
            pkg in WHATSAPP_PACKAGES || pkg.startsWith("com.whatsapp.") -> {
                if (config.whatsApp) NotificationCategory.WHATSAPP else null
            }

            isCallNotification ||
                isMissedCallNotification ||
                isDialerPackage(pkg, defaultDialerPkg) -> {
                if (config.calls) NotificationCategory.CALL else null
            }

            notifCategory == Notification.CATEGORY_EMAIL || pkg in EMAIL_PACKAGES -> {
                if (config.email) NotificationCategory.EMAIL else null
            }

            isSmsPackage(pkg, defaultSmsPkg) -> {
                if (config.sms) NotificationCategory.SMS else null
            }

            else -> null
        } ?: return null

        val content = extractContent(extras)
        if (!content.hasReadableText && !isCallNotification && !isMissedCallNotification) {
            return null
        }

        val count = estimateNotificationCount(notification, extras, isGroupSummary)

        return TrackedNotification(
            sbn = sbn,
            category = category,
            postTime = sbn.postTime,
            isGroupSummary = isGroupSummary,
            isActiveCall = isCallNotification && isOngoing,
            isMissedCall = isMissedCallNotification ||
                (category == NotificationCategory.CALL && !isOngoing),
            itemCount = count,
            content = content,
        )
    }

    private fun deduplicateGroupSummaries(
        items: List<TrackedNotification>,
    ): List<TrackedNotification> {
        val nonSummaryGroupKeys = items
            .asSequence()
            .filter { !it.isGroupSummary && it.sbn.isGroup && it.sbn.groupKey != null }
            .map { it.sbn.packageName to it.sbn.groupKey }
            .toSet()

        return items.filter { item ->
            if (!item.isGroupSummary) {
                true
            } else {
                val key = item.sbn.packageName to item.sbn.groupKey
                key !in nonSummaryGroupKeys
            }
        }
    }

    private fun estimateNotificationCount(
        notification: Notification,
        extras: Bundle,
        isGroupSummary: Boolean,
    ): Int {
        if (notification.number > 0) {
            return notification.number
        }
        if (isGroupSummary) {
            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (!textLines.isNullOrEmpty()) {
                return textLines.size
            }
        }
        return 1
    }

    private fun extractContent(extras: Bundle): ExtractedContent {
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.cleanText()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.cleanText()
        val rawText = (
            extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            )?.firstLineClean()

        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!messages.isNullOrEmpty()) {
            val lastMessage = messages.lastOrNull() as? Bundle
            if (lastMessage != null) {
                val msgSender = extractMessageSender(lastMessage)?.cleanText()
                val msgText = lastMessage.getCharSequence("text")?.firstLineClean()
                if (!msgSender.isNullOrEmpty() || !msgText.isNullOrEmpty()) {
                    return ExtractedContent(
                        sender = msgSender ?: rawTitle,
                        snippet = msgText ?: rawText,
                        conversationTitle = conversationTitle,
                    )
                }
            }
        }

        return ExtractedContent(
            sender = rawTitle,
            snippet = rawText,
            conversationTitle = conversationTitle,
        )
    }

    private fun extractMessageSender(messageBundle: Bundle): CharSequence? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val person = messageBundle.getParcelable<Person>("sender_person")
            if (person?.name != null) {
                return person.name
            }
        }
        return messageBundle.getCharSequence("sender")
    }

    private fun createTarget(
        summary: NotificationSummary,
        config: FilterConfig,
        boosted: Boolean,
    ): SmartspaceTarget {
        val headline = summary.headlineGroup
        val title = formatBriefSummary(headline, config.hidePreviews)
        val headlineAction = buildNotificationAction(
            id = "notificationHeadlineAction",
            notification = headline.latestNotification,
            title = title,
        )

        val badges = summary.categoryGroups.map { group ->
            val fallbackIcon = Icon.createWithResource(context, group.category.fallbackIconRes)
            val badgeIcon = group.latestNotification.sbn.notification.smallIcon ?: fallbackIcon
            val categoryLabel = context.getString(group.category.labelRes)
            SmartspaceNotificationBadge(
                id = "notificationBadge_${group.category.name}",
                icon = badgeIcon,
                fallbackIcon = fallbackIcon,
                count = group.count,
                contentDescription = context.getString(
                    R.string.smartspace_notifications_badge_desc,
                    group.count,
                    categoryLabel,
                ),
                action = buildNotificationAction(
                    id = "notificationBadgeAction_${group.category.name}",
                    notification = group.latestNotification,
                    title = categoryLabel,
                ),
            )
        }

        return SmartspaceTarget(
            id = TARGET_ID,
            headerAction = headlineAction,
            score = if (boosted) {
                SmartspaceScores.SCORE_NOTIFICATIONS_BOOSTED
            } else {
                SmartspaceScores.SCORE_NOTIFICATIONS
            },
            featureType = SmartspaceTarget.FeatureType.FEATURE_NOTIFICATION_SUMMARY,
            notificationBadges = badges,
            priorityBoostTimestamp = summary.latestPostTime,
            isPriorityBoosted = boosted,
        )
    }

    private fun formatBriefSummary(
        group: CategoryGroup,
        hidePreviews: Boolean,
    ): String {
        val notif = group.latestNotification
        val category = group.category

        if (hidePreviews) {
            return if (notif.isActiveCall) {
                context.getString(R.string.smartspace_notifications_active_call)
            } else {
                context.resources.getQuantityString(category.countPluralsRes, group.count, group.count)
            }
        }

        val sender = notif.content.sender
        val snippet = notif.content.snippet
        val conversationTitle = notif.content.conversationTitle
        val categoryLabel = context.getString(category.labelRes)

        if (notif.isActiveCall) {
            return if (!sender.isNullOrEmpty()) {
                context.getString(R.string.smartspace_notifications_active_call_from, sender)
            } else {
                context.getString(R.string.smartspace_notifications_active_call)
            }
        }

        if (category == NotificationCategory.CALL) {
            return when {
                !sender.isNullOrEmpty() && !snippet.isNullOrEmpty() &&
                    sender.contains("missed", ignoreCase = true) -> {
                    context.getString(R.string.smartspace_notifications_missed_call_from, snippet)
                }

                !sender.isNullOrEmpty() -> {
                    context.getString(R.string.smartspace_notifications_missed_call_from, sender)
                }

                else -> {
                    context.resources.getQuantityString(category.countPluralsRes, group.count, group.count)
                }
            }
        }

        val detail = when {
            !conversationTitle.isNullOrEmpty() &&
                !sender.isNullOrEmpty() &&
                !snippet.isNullOrEmpty() &&
                !conversationTitle.equals(sender, ignoreCase = true) -> {
                "$conversationTitle · " + context.getString(
                    R.string.smartspace_notifications_sender_message_format,
                    sender,
                    snippet,
                )
            }

            !sender.isNullOrEmpty() && !snippet.isNullOrEmpty() -> {
                context.getString(
                    R.string.smartspace_notifications_sender_message_format,
                    sender,
                    snippet,
                )
            }

            !sender.isNullOrEmpty() -> sender
            !snippet.isNullOrEmpty() -> snippet
            else -> null
        }

        return if (!detail.isNullOrEmpty()) {
            context.getString(
                R.string.smartspace_notifications_summary_format,
                categoryLabel,
                detail,
            )
        } else {
            context.resources.getQuantityString(category.countPluralsRes, group.count, group.count)
        }
    }

    private fun buildNotificationAction(
        id: String,
        notification: TrackedNotification,
        title: CharSequence,
    ): SmartspaceAction {
        val pendingIntent = notification.sbn.notification.contentIntent
        val fallbackIntent = if (pendingIntent == null) {
            context.packageManager.getLaunchIntentForPackage(notification.sbn.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            null
        }
        val fallbackIcon = Icon.createWithResource(context, notification.category.fallbackIconRes)
        return SmartspaceAction(
            id = id,
            icon = notification.sbn.notification.smallIcon ?: fallbackIcon,
            title = title,
            pendingIntent = pendingIntent,
            intent = fallbackIntent,
        )
    }

    private fun isDialerPackage(pkg: String, defaultDialerPkg: String?): Boolean {
        return pkg == defaultDialerPkg || pkg in DIALER_PACKAGES
    }

    private fun isSmsPackage(pkg: String, defaultSmsPkg: String?): Boolean {
        return pkg == defaultSmsPkg || pkg in SMS_PACKAGES
    }

    private fun CharSequence.cleanText(): String? {
        val cleaned = toString().replace(WHITESPACE_REGEX, " ").trim()
        return cleaned.takeIf { it.isNotEmpty() }
    }

    private fun CharSequence.firstLineClean(): String? {
        val firstLine = toString().lineSequence().firstOrNull { it.isNotBlank() } ?: return null
        return firstLine.replace(WHITESPACE_REGEX, " ").trim().takeIf { it.isNotEmpty() }
    }

    private enum class NotificationCategory(
        @StringRes val labelRes: Int,
        @DrawableRes val fallbackIconRes: Int,
        @PluralsRes val countPluralsRes: Int,
    ) {
        WHATSAPP(
            labelRes = R.string.smartspace_notifications_whatsapp,
            fallbackIconRes = R.drawable.ic_smartspace_whatsapp,
            countPluralsRes = R.plurals.smartspace_notifications_whatsapp_count,
        ),
        EMAIL(
            labelRes = R.string.smartspace_notifications_email,
            fallbackIconRes = R.drawable.ic_smartspace_email,
            countPluralsRes = R.plurals.smartspace_notifications_email_count,
        ),
        CALL(
            labelRes = R.string.smartspace_notifications_calls,
            fallbackIconRes = R.drawable.ic_phone,
            countPluralsRes = R.plurals.smartspace_notifications_call_count,
        ),
        SMS(
            labelRes = R.string.smartspace_notifications_sms,
            fallbackIconRes = R.drawable.ic_message,
            countPluralsRes = R.plurals.smartspace_notifications_sms_count,
        ),
    }

    private data class FilterConfig(
        val whatsApp: Boolean,
        val email: Boolean,
        val calls: Boolean,
        val sms: Boolean,
        val hidePreviews: Boolean,
    ) {
        val anyEnabled: Boolean
            get() = whatsApp || email || calls || sms
    }

    private data class ExtractedContent(
        val sender: String?,
        val snippet: String?,
        val conversationTitle: String?,
    ) {
        val hasReadableText: Boolean
            get() = !sender.isNullOrEmpty() || !snippet.isNullOrEmpty()
    }

    private data class TrackedNotification(
        val sbn: StatusBarNotification,
        val category: NotificationCategory,
        val postTime: Long,
        val isGroupSummary: Boolean,
        val isActiveCall: Boolean,
        val isMissedCall: Boolean,
        val itemCount: Int,
        val content: ExtractedContent,
    )

    private data class CategoryGroup(
        val category: NotificationCategory,
        val count: Int,
        val latestNotification: TrackedNotification,
    )

    private data class NotificationSummary(
        val headlineGroup: CategoryGroup,
        val categoryGroups: List<CategoryGroup>,
        val latestPostTime: Long,
    )

    companion object {
        const val TARGET_ID = "notificationSummary"
        const val PRIORITY_BOOST_DURATION_MS = 60_000L
        private const val CATEGORY_MISSED_CALL = "missed_call"

        private val WHITESPACE_REGEX = Regex("\\s+")

        private val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
        )

        private val DIALER_PACKAGES = setOf(
            "com.android.server.telecom",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.oneplus.dialer",
            "com.truecaller",
        )

        private val EMAIL_PACKAGES = setOf(
            "com.google.android.gm",
            "com.google.android.gm.lite",
            "com.microsoft.office.outlook",
            "com.microsoft.office.outlook.lite",
            "com.yahoo.mobile.client.android.mail",
            "ch.protonmail.android",
            "me.proton.android.mail",
            "com.fsck.k9",
            "net.thunderbird.android",
            "net.thunderbird.android.beta",
            "com.samsung.android.email.provider",
            "eu.faircode.email",
            "com.readdle.spark",
            "com.fastmail.app",
            "com.zoho.mail",
            "me.bluemail.mail",
            "com.easilydo.mail",
            "de.tutao.tutanota",
            "ru.mail.mailapp",
            "com.yandex.mail",
            "com.android.email",
        )

        private val SMS_PACKAGES = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.messaging",
            "com.android.mms",
            "com.textra",
            "com.moez.QKSMS",
            "dev.octoshrimpy.quik",
            "org.fossify.messages",
            "com.simplemobiletools.smsmessenger",
            "com.oneplus.mms",
            "com.motorola.messaging",
            "com.sonyericsson.conversations",
            "com.verizon.messaging.vzmsgs",
        )
    }
}
