package com.example.parentmode.socialapp

import android.content.Context
import com.example.parentmode.socialapp.adapter.SocialAppModel

class SocialUsageEngine(private val context: Context) {

    fun buildSocialUsageList(
        socialApps: List<String>,
        usageMap: Map<String, Int>
    ): List<SocialAppModel> {

        val pm = context.packageManager
        val list = mutableListOf<SocialAppModel>()

        for (pkg in socialApps) {

            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val appName = pm.getApplicationLabel(appInfo).toString()
                val icon = pm.getApplicationIcon(appInfo)

                val usage = usageMap[pkg] ?: 0

                // 🎯 SMART CLASSIFICATION
                val appType = when {

                    pkg.contains("youtube") ->
                        "VIDEO_STREAMING"

                    pkg.contains("instagram") ||
                            pkg.contains("tiktok") ->
                        "VIDEO_SOCIAL"

                    pkg.contains("whatsapp") ||
                            pkg.contains("telegram") ||
                            pkg.contains("messenger") ->
                        "MESSAGING"

                    else ->
                        "SOCIAL"
                }

                list.add(
                    SocialAppModel(
                        packageName = pkg,
                        appName = appName,
                        usageMinutes = usage,
                        limitMinutes = 120,
                        icon = icon,
                        appType = appType
                    )
                )

            } catch (e: Exception) {
                // skip invalid apps
            }
        }

        return list.sortedByDescending { it.usageMinutes }
    }
}