package app.lawnchair.smartspace.model

import android.graphics.drawable.Icon

data class SmartspaceNotificationBadge(
    val id: String,
    val icon: Icon,
    val fallbackIcon: Icon? = null,
    val count: Int,
    val contentDescription: CharSequence,
    val action: SmartspaceAction? = null,
)
