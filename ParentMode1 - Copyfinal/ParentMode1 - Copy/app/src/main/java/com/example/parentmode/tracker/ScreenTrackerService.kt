package com.example.parentmode.tracker

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder

class ScreenTrackerService : Service() {

    private var screenOnTime: Long = 0
    private var totalScreenTime: Long = 0

    private lateinit var prefs: android.content.SharedPreferences

    private val screenReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context?, intent: Intent?) {

            when (intent?.action) {

                Intent.ACTION_SCREEN_ON -> {

                    screenOnTime = System.currentTimeMillis()

                    val count = prefs.getInt("screen_on_count", 0)
                    prefs.edit().putInt("screen_on_count", count + 1).apply()
                }

                Intent.ACTION_SCREEN_OFF -> {

                    val offTime = System.currentTimeMillis()

                    if (screenOnTime != 0L) {
                        totalScreenTime += (offTime - screenOnTime)

                        val storedTime = prefs.getLong("total_screen_time", 0)
                        prefs.edit()
                            .putLong("total_screen_time", storedTime + (offTime - screenOnTime))
                            .apply()
                    }
                }

                Intent.ACTION_USER_PRESENT -> {
                    // phone unlocked
                    val unlock = prefs.getInt("unlock_count", 0)
                    prefs.edit().putInt("unlock_count", unlock + 1).apply()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        prefs = getSharedPreferences("ScreenTimePrefs", Context.MODE_PRIVATE)

        val filter = IntentFilter()

        filter.addAction(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        filter.addAction(Intent.ACTION_USER_PRESENT)

        registerReceiver(screenReceiver, filter)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(screenReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}