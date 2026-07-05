package com.example.parentmode.model

import android.graphics.drawable.Drawable

/**
 * Canonical UI model for per-app usage data.
 *
 * - [totalMs]   Raw foreground time in milliseconds
 * - [category]  Human-readable category e.g. "Social Media", "Games", "Utility"
 *
 * Used by:
 *   • ParentDashboardActivity  (via ListViewAppUsageAdapter)
 *   • StudentDashboardActivity (via AppUsageAdapter / RecyclerView)
 *   • ParentViewModel          (_usageList StateFlow)
 */
data class AppUsageInfo(
    val packageName: String,
    val appName:     String,
    val icon:        Drawable?,
    val totalMs:     Long,
    val category:    String = "Utility"   // ✅ NEW — defaults to "Utility" so existing callers don't break
)