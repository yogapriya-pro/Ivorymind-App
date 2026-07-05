package com.example.parentmode.screen

import android.util.Log

object ScreenTimeLinker {

    fun linkNotification(pkg: String) {
        Log.d("LINK", "Notification received from $pkg → increase engagement score")
        // Later connect with UsageStatsManager analytics
    }
}