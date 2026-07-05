package com.example.parentmode.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.parentmode.notification.AlertManager

class TodoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val task = intent?.getStringExtra("task") ?: return
        val alertManager = AlertManager(context)
        alertManager.showNotification("To-Do Reminder", task)
    }
}
