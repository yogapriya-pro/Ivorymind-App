package com.example.parentmode.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.parentmode.accessibility.FLockScreenActivity
import com.example.parentmode.utils.UsageUtils
import com.example.parentmode.utils.YouTubeVideoTracker
import kotlinx.coroutines.*

class AppBlockerService : AccessibilityService() {

    // =========================
    // BLOCKED APPS
    // =========================
    private val blockedApps = hashSetOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.whatsapp",
        "com.google.android.youtube"
    )

    // =========================
    // DAILY LIMIT
    // =========================
    private val DAILY_LIMIT_MINUTES = 180L

    private var lastLockTime = 0L

    // =========================
    // COROUTINE SCOPE
    // =========================
    private val serviceScope =
        CoroutineScope(Dispatchers.Main + Job())

    // =========================
    // ACCESSIBILITY EVENTS
    // =========================
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {

        if (event == null) return

        val packageName =
            event.packageName?.toString() ?: return

        // =====================================================
        // 🔥 YOUTUBE VIDEO TITLE TRACKER
        // =====================================================

        if (packageName.contains("youtube")) {

            val text =
                event.text?.joinToString(" ") ?: ""

            if (text.isNotEmpty()) {

                YouTubeVideoTracker.currentVideoTitle =
                    text
            }
        }

        // =====================================================
        // 🔥 APP BLOCKER LOGIC
        // =====================================================

        serviceScope.launch {

            val todayUsage =
                UsageUtils(this@AppBlockerService)
                    .getTodayUsageMinutes()

            if (
                todayUsage >= DAILY_LIMIT_MINUTES &&
                blockedApps.contains(packageName)
            ) {

                val now =
                    System.currentTimeMillis()

                // prevent multiple opens
                if (now - lastLockTime > 3000) {

                    lastLockTime = now

                    openLockScreen(packageName)
                }
            }
        }
    }

    // =========================
    // INTERRUPT
    // =========================
    override fun onInterrupt() {
    }

    // =========================
    // DESTROY
    // =========================
    override fun onDestroy() {
        super.onDestroy()

        serviceScope.cancel()
    }
    // =========================
    // OPEN LOCK SCREEN
    // =========================
    private fun openLockScreen(appPackage: String) {

        val intent =
            Intent(this, FLockScreenActivity::class.java).apply {

                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                putExtra("blocked_app", appPackage)
            }
        startActivity(intent)
    }
}