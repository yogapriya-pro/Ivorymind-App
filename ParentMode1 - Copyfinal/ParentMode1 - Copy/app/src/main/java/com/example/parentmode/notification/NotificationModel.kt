package com.example.parentmode.notification

data class NotificationModel(
    val title: String,
    val message: String,
    val type: String,       // TODO / AI / SYSTEM / INSIGHT
    val time: Long = System.currentTimeMillis(),
    val packageName: String = "",
    val category: String = "",
    val isBlocked: Boolean = false,
    val isUnread: Boolean = true,
    val tag: String = "",   // URGENT / DETAILS / EMPTY
    val iconType: String = "SYSTEM" // PERSON / CHART / ALERT / BOT / SYSTEM
)