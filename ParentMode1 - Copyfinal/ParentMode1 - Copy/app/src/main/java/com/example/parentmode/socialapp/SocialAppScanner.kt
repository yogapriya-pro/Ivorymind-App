package com.example.parentmode.socialapp

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

class SocialAppScanner(private val context: Context) {

    fun getSocialApps(): List<String> {

        val pm = context.packageManager
        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        val socialApps = mutableListOf<String>()

        for (app in installedApps) {

            // ❌ Skip system apps
            if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue

            val pkg = app.packageName.lowercase()

            // 🚫 Remove unwanted apps (ChatGPT, Play Store, etc.)
            if (isExcludedApp(pkg)) continue

            // ✅ Keep only social apps
            if (isSocialApp(pkg)) {
                socialApps.add(pkg)
            }
        }

        return socialApps
    }

    // ✅ SOCIAL APP DETECTION (STRICT)
    private fun isSocialApp(pkg: String): Boolean {

        val socialKeywords = listOf(
            "instagram",
            "facebook",
            "snapchat",
            "twitter",
            "telegram",
            "messenger",
            "linkedin",
            "pinterest",
            "reddit",
            "discord",
            "youtube",
            "tiktok",
            "sharechat"
        )

        return socialKeywords.any { pkg.contains(it) }
    }

    // 🚫 EXCLUDE AI / STORE / SYSTEM APPS
    private fun isExcludedApp(pkg: String): Boolean {

        val excluded = listOf(
            "openai",
            "chatgpt",
            "play.google",
            "android.vending",
            "google.android.apps.books",
            "google.quicksearchbox",
            "assistant",
            "lens",
            "translate"
        )

        return excluded.any { pkg.contains(it) }
    }
}