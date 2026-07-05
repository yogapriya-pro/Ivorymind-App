package com.example.parentmode.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.parentmode.notification.AlertManager

class NightUsageReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val alertManager = AlertManager(context)
        alertManager.showNotification("Night Usage Alert", "You are using the device late at night!")
    }
}
