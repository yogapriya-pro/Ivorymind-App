package com.example.parentmode.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ParentModeMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title ?: message.data["title"] ?: "Parent Mode"
        val body  = message.notification?.body  ?: message.data["body"]  ?: ""

        showNotification(title, body)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs  = com.example.parentmode.util.SessionPrefs(this)
        val userId = prefs.getUserId() ?: return
        val role   = prefs.getRole()   ?: return

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                FirestoreManager().saveFcmToken(userId, token, role)
            }
        }
    }

    private fun showNotification(title: String, body: String) {
        val channelId = "parentmode_fcm"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // NotificationChannel only available on API 26+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Parent Mode Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(System.currentTimeMillis().toInt(), notification)
    }
}