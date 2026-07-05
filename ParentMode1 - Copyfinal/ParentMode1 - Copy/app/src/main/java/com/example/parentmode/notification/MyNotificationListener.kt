package com.example.parentmode.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.parentmode.screen.ScreenTimeLinker

class MyNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {

        val pkg = sbn.packageName
        val extras = sbn.notification.extras

        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""

        val model = NotificationModel(
            title = title,
            message = text,
            type = pkg, // ✅ FIX ADDED HERE
            time = System.currentTimeMillis(),
            packageName = pkg,
            category = classify(pkg, text),
            isBlocked = isBlocked(pkg),
            iconType = getIconType(pkg)

        )

        // 🚫 BLOCK LOGIC
        if (model.isBlocked) {
            cancelNotification(sbn.key)
            return
        }

        // 💾 SAVE
        NotificationDatabase.save(model)

        // 🔗 LINK SCREEN TIME
        ScreenTimeLinker.linkNotification(pkg)
    }

    private fun classify(pkg: String, text: String): String {
        return when {
            pkg.contains("whatsapp") || pkg.contains("instagram") -> "SOCIAL"
            text.contains("homework", true) -> "STUDY"
            text.contains("urgent", true) -> "URGENT"
            else -> "GENERAL"
        }
    }

    private fun isBlocked(pkg: String): Boolean {
        return BlockedAppsStore.isBlocked(pkg)
    }
    private fun getIconType(pkg: String): String {
        return when {
            pkg.contains("whatsapp", true) -> "PERSON"
            pkg.contains("instagram", true) -> "PERSON"
            pkg.contains("youtube", true) -> "CHART"
            pkg.contains("system", true) -> "ALERT"
            else -> "BOT"
        }
    }
}