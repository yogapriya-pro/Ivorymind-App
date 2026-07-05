package com.example.parentmode.uploader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.annotation.RequiresApi
import com.example.parentmode.util.UsageDataSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.Calendar

/**
 * StudentUsageUploader
 * ─────────────────────
 * Reads from UsageDataSource.getTodayStats() — which uses
 * INTERVAL_DAILY, the same query as your Usage page — so the
 * parent dashboard app list and totals will exactly match what
 * the student sees on the Usage page.
 */
@RequiresApi(Build.VERSION_CODES.LOLLIPOP)
class StudentUsageUploader(private val context: Context) {

    suspend fun uploadTodayUsage(studentId: String) {
        val stats   = UsageDataSource.getTodayStats(context)
        val totalMs = stats.sumOf { it.totalMs }   // sum from same list, not a second query

        if (stats.isEmpty()) {
            Log.w("UPLOADER", "No stats — skipping upload")
            return
        }

        // ── Build per-app breakdown (top 25) ──────────────────────────
        val appBreakdown = stats.take(25).map { stat ->

            val appName = try {
                val info = context.packageManager.getApplicationInfo(stat.packageName, 0)
                context.packageManager.getApplicationLabel(info).toString()
            } catch (e: Exception) {
                stat.packageName.substringAfterLast(".")
            }

            // 48×48 PNG icon encoded as Base64 for parent display
            val iconBase64 = try {
                val drawable = context.packageManager.getApplicationIcon(stat.packageName)
                val src = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else {
                    val w = drawable.intrinsicWidth.coerceAtLeast(1)
                    val h = drawable.intrinsicHeight.coerceAtLeast(1)
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                        val c = Canvas(bmp)
                        drawable.setBounds(0, 0, c.width, c.height)
                        drawable.draw(c)
                    }
                }
                val scaled = Bitmap.createScaledBitmap(src, 48, 48, true)
                val baos   = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 80, baos)
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            } catch (e: Exception) { "" }

            mapOf(
                "packageName" to stat.packageName,
                "appName"     to appName,
                "totalMs"     to stat.totalMs,
                "iconBase64"  to iconBase64,
                "category"    to classifyApp(stat.packageName)
            )
        }

        // ── Category totals for parent summary card ───────────────────
        val socialMs = stats
            .filter { it.packageName in SOCIAL_APPS }.sumOf { it.totalMs }
        val entertainmentMs = stats
            .filter { it.packageName in ENTERTAINMENT_APPS }.sumOf { it.totalMs }

        val dateKey = todayDateKey()
        val doc = mapOf(
            "totalMs"         to totalMs,
            "socialMs"        to socialMs,
            "entertainmentMs" to entertainmentMs,
            "appBreakdown"    to appBreakdown,
            "updatedAt"       to System.currentTimeMillis()
        )

        try {
            FirebaseFirestore.getInstance()
                .collection("usageReports")
                .document(studentId)
                .collection("daily")
                .document(dateKey)
                .set(doc, SetOptions.merge())
                .await()
            Log.d("UPLOADER",
                "✅ Uploaded: total=${totalMs/60_000}m, ${stats.size} apps")
        } catch (e: Exception) {
            Log.e("UPLOADER", "❌ Upload failed: ${e.message}", e)
            throw e
        }
    }

    private fun classifyApp(pkg: String): String = when {
        pkg in SOCIAL_APPS        -> "Social Media"
        pkg in ENTERTAINMENT_APPS -> "Entertainment"
        pkg in STUDY_APPS         -> "Study"
        pkg in GAMING_APPS        -> "Games"
        pkg.contains("game",  ignoreCase = true) -> "Games"
        pkg.contains("music", ignoreCase = true) -> "Entertainment"
        else -> "Utility"
    }

    private fun todayDateKey(): String {
        val c = Calendar.getInstance()
        return "%d-%02d-%02d".format(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    companion object {
        val SOCIAL_APPS = setOf(
            "com.instagram.android", "com.facebook.katana", "com.twitter.android",
            "com.whatsapp", "com.snapchat.android", "com.zhiliaoapp.musically",
            "com.linkedin.android", "org.telegram.messenger", "com.facebook.orca"
        )
        val ENTERTAINMENT_APPS = setOf(
            "com.google.android.youtube", "com.netflix.mediaclient",
            "com.spotify.music", "com.amazon.avod.thirdpartyclient",
            "com.hotstar.android", "com.disney.disneyplus"
        )
        val STUDY_APPS = setOf(
            "com.google.android.apps.docs", "com.microsoft.teams", "com.slack",
            "com.notion.id", "com.duolingo", "com.google.android.apps.classroom",
            "org.khanacademy.android", "com.byju.learning"
        )
        val GAMING_APPS = setOf(
            "com.roblox.client", "com.mojang.minecraftpe", "com.supercell.clashofclans",
            "com.king.candycrushsaga", "com.pubg.imobile", "com.garena.game.freefire"
        )
    }
}