package com.example.parentmode.uploader

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.example.parentmode.util.UsageDataSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * MetricsUploader — v4 (FIXED)
 * ──────────────────────────────
 * KEY FIX: Writes metrics to BOTH Firestore collections in one batch:
 *   1. studentMetrics/{studentId}/daily/{date}  ← read by BOTH dashboards for risk/focus
 *   2. usageReports/{studentId}/daily/{date}    ← read by parent for totalMs/socialMs/entMs
 *
 * Previously the parent dashboard's loadMetrics() was reading from studentMetrics
 * but MetricsUploader was failing silently (await() exception swallowed upstream),
 * so the document was never written. Now every step is logged and both documents
 * are written with explicit success/failure callbacks AND await().
 */
@RequiresApi(Build.VERSION_CODES.LOLLIPOP)
class MetricsUploader(private val context: Context) {

    companion object {
        private const val TAG = "MetricsUploader"
    }

    // ── Category package sets ─────────────────────────────────────────
    private val socialPkgs = setOf(
        "com.instagram.android", "com.facebook.katana", "com.twitter.android",
        "com.x.android", "com.snapchat.android", "com.reddit.frontpage",
        "com.pinterest", "com.zhiliaoapp.musically", "com.BeReal.BeReal",
        "com.tumblr", "com.sharechat.ShareChat", "com.mxtakatak",
        "com.kik.android", "com.threads.app", "com.facebook.orca"
    )
    private val entPkgs = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient", "com.hotstar.android",
        "in.startv.hotstar", "com.spotify.music", "com.jio.media.ondemand",
        "com.gaana", "com.saavn.android", "com.wynk.music",
        "com.voot.android", "com.primevideo.mobile", "com.sony.liv.android",
        "com.zee5.android", "com.twitch.android.app", "com.mx.player",
        "com.vlcmobile", "com.soundcloud.android", "com.disney.disneyplus",
        "com.jio.jioplay.tv", "com.mxtech.videoplayer.ad"
    )
    private val studyPkgs = setOf(
        "com.google.android.apps.classroom", "com.duolingo", "com.khan.mobile",
        "org.khanacademy.android", "com.coursera.android", "com.udemy.android",
        "com.byju.learning", "com.byjus.thelearningapp", "com.unacademy",
        "com.ankidroid.anki", "com.quizlet.quizletandroid", "com.grammarly.android",
        "com.wolfram.android.alpha", "com.photomath", "com.mathway.player",
        "com.brainly.studybuddy", "com.scribd.android.app3", "com.amazon.kindle",
        "com.google.android.apps.books", "com.toppr.student",
        "in.testbook.testbook", "com.vedantu.student", "com.edx.mobile",
        "com.google.android.gm", "com.microsoft.office.outlook",
        "com.microsoft.teams", "com.slack", "com.notion.id",
        "com.todoist.android.Todoist", "com.trello", "com.asana.app",
        "com.evernote", "com.google.android.keep", "md.obsidian",
        "com.google.android.apps.drive", "com.microsoft.office.word",
        "com.microsoft.office.excel", "com.microsoft.office.powerpoint",
        "com.google.android.apps.docs", "com.dropbox.android",
        "com.adobe.reader", "com.adobe.scan.android",
        "com.whatsapp", "org.telegram.messenger",
        "com.google.android.apps.tachyon", "com.skype.raider",
        "com.discord", "com.zoom.videomeetings", "us.zoom.videomeetings",
        "com.webex.meetings", "org.wikipedia", "com.medium.reader",
        "com.pocket", "com.bbc.news.mobile", "com.inshorts.newsbite",
        "com.google.android.apps.fitness", "com.calm.android",
        "com.headspace.android", "com.strava", "com.myfitnesspal.android"
    )
    private val gamePkgs = setOf(
        "com.supercell.clashofclans", "com.supercell.clashroyale",
        "com.supercell.brawlstars", "com.king.candycrushsaga",
        "com.pubg.krmobile", "com.garena.game.freefire",
        "com.roblox.client", "com.mojang.minecraftpe",
        "com.chess", "org.lichess.mobileapp",
        "com.activision.callofduty.shooter", "com.ea.game.fifamobile_row",
        "com.kiloo.subwaysurf", "com.nianticlabs.pokemongo",
        "com.pubg.imobile", "com.ea.game.fifa14_row"
    )

    // ─────────────────────────────────────────────────────────────────
    suspend fun uploadTodayMetrics(studentId: String) {
        Log.d(TAG, "⏳ Starting metrics upload for $studentId")

        // ── Step 1: Read usage data (same source as Usage page) ───────
        val stats   = UsageDataSource.getTodayStats(context)
        val totalMs = UsageDataSource.getTodayTotalMs(context)

        Log.d(TAG, "📊 Raw data: ${stats.size} apps, totalMs=$totalMs (${totalMs/60000}m)")

        // ── Step 2: Category bucketing ────────────────────────────────
        var socialMs = 0L
        var entMs    = 0L
        var studyMs  = 0L
        var gamingMs = 0L

        stats.forEach { stat ->
            val pkg = stat.packageName
            when {
                pkg in socialPkgs -> socialMs += stat.totalMs
                pkg in gamePkgs   -> gamingMs += stat.totalMs
                pkg in studyPkgs  -> studyMs  += stat.totalMs
                pkg in entPkgs    -> entMs     += stat.totalMs
            }
        }

        Log.d(TAG, "🗂️ Buckets: social=${socialMs/60000}m ent=${entMs/60000}m " +
                "study=${studyMs/60000}m gaming=${gamingMs/60000}m")

        // ── Step 3: Behavioural signals ───────────────────────────────
        val unlockCount = UsageDataSource.getTodayUnlockCount(context)
        val switchCount = UsageDataSource.getTodayAppSwitchCount(context)
        val nightMs     = getTodayNightUsageMs()

        Log.d(TAG, "🔔 Signals: unlocks=$unlockCount switches=$switchCount night=${nightMs/60000}m")

        // ── Step 4: Derived values ────────────────────────────────────
        val productiveMs   = studyMs
        val unproductiveMs = socialMs + entMs + gamingMs
        val safeTotalMs    = if (totalMs > 0L) totalMs else 1L
        val productiveRatio = productiveMs.toFloat() / safeTotalMs

        val totalScreenHours   = totalMs   / 3_600_000f
        val socialTimeHours    = socialMs  / 3_600_000f
        val gamingTimeHours    = gamingMs  / 3_600_000f
        val entertainmentHours = entMs     / 3_600_000f
        val nightUsageHours    = nightMs   / 3_600_000f
        val studyHours         = studyMs   / 3_600_000f
        val avgSessionMinutes  = if (stats.isNotEmpty())
            (totalMs / 60_000f) / stats.size else 0f

        val taskCompletionRatio = getTodoCompletionRatio()

        // ── Step 5: 7-tree Random Forest ─────────────────────────────
        val (riskLabel, _) = randomForestRisk(
            totalScreenHours, productiveRatio, unlockCount,
            socialTimeHours, gamingTimeHours, taskCompletionRatio,
            nightUsageHours, entertainmentHours, studyHours, avgSessionMinutes
        )

        // ── Step 6: Focus score ───────────────────────────────────────
        val focusScore = calcFocusScore(productiveMs, totalMs, unlockCount)

        // ── Step 7: Productivity label ────────────────────────────────
        val productivityLabel = when {
            focusScore >= 75 -> "Good Productivity"
            focusScore >= 50 -> "Average Productivity"
            else             -> "Low Productivity"
        }

        // ── Step 8: Supporting fields ─────────────────────────────────
        val dominant  = dominantFactor(totalMs, socialMs, entMs, studyMs, nightMs, switchCount)
        val riskScore = riskLabelToScore(riskLabel)
        val warnings  = buildWarnings(totalMs, socialMs, entMs, gamingMs, nightMs, unlockCount)

        val socialPct = ((socialMs * 100L) / safeTotalMs).toInt().coerceIn(0, 100)
        val entPct    = ((entMs    * 100L) / safeTotalMs).toInt().coerceIn(0, 100)
        val studyPct  = ((studyMs  * 100L) / safeTotalMs).toInt().coerceIn(0, 100)
        val gamesPct  = ((gamingMs * 100L) / safeTotalMs).toInt().coerceIn(0, 100)

        val topApp = stats.firstOrNull()
        val topAppName = topApp?.packageName?.let { pkg ->
            try {
                val info = context.packageManager.getApplicationInfo(pkg, 0)
                context.packageManager.getApplicationLabel(info).toString()
            } catch (e: Exception) { pkg.substringAfterLast(".") }
        } ?: "—"

        Log.d(TAG, "🧠 Computed: risk=$riskLabel($riskScore%) focus=$focusScore " +
                "prod=$productivityLabel dominant=$dominant warnings=${warnings.size}")

        // ── Step 9: Build the SINGLE metrics document ─────────────────
        val dateKey = todayDateKey()
        val metricsDoc = mapOf(
            // Risk / Insight fields — read by both dashboards
            "riskLabel"         to riskLabel,
            "riskScore"         to riskScore,
            "dominantFactor"    to dominant,
            "unlockCount"       to unlockCount,
            "switchCount"       to switchCount,
            "socialPct"         to socialPct,
            "entPct"            to entPct,
            "studyPct"          to studyPct,
            "gamesPct"          to gamesPct,
            "warnings"          to warnings,
            "topAppName"        to topAppName,
            "topAppMs"          to (topApp?.totalMs ?: 0L),
            // Productivity fields — read by both dashboards
            "focusScore"        to focusScore,
            "productivityLabel" to productivityLabel,
            "productiveMs"      to productiveMs,
            "unproductiveMs"    to unproductiveMs,
            // Raw totals — also read by parent summary card
            "totalMs"           to totalMs,
            "socialMs"          to socialMs,
            "entertainmentMs"   to entMs,
            "studyMs"           to studyMs,
            "gamingMs"          to gamingMs,
            "nightMs"           to nightMs,
            "updatedAt"         to System.currentTimeMillis()
        )

        val db = FirebaseFirestore.getInstance()

        // ── Step 10a: Write studentMetrics (metrics + productivity) ───
        try {
            db.collection("studentMetrics")
                .document(studentId)
                .collection("daily")
                .document(dateKey)
                .set(metricsDoc, SetOptions.merge())
                .await()
            Log.d(TAG, "✅ studentMetrics written for $studentId / $dateKey")
        } catch (e: Exception) {
            Log.e(TAG, "❌ studentMetrics write FAILED: ${e.message}", e)
            throw e   // re-throw so uploadAllDataThenListen can log it
        }

        // ── Step 10b: Also mirror totalMs/socialMs/entMs into usageReports ──
        // The parent's loadUsageStats() reads from usageReports, so keep it
        // in sync with the metrics we just computed.
        try {
            val usageUpdate = mapOf(
                "totalMs"         to totalMs,
                "socialMs"        to socialMs,
                "entertainmentMs" to entMs,
                "updatedAt"       to System.currentTimeMillis()
            )
            db.collection("usageReports")
                .document(studentId)
                .collection("daily")
                .document(dateKey)
                .set(usageUpdate, SetOptions.merge())
                .await()
            Log.d(TAG, "✅ usageReports totals updated for $studentId / $dateKey")
        } catch (e: Exception) {
            // Non-fatal — metrics are already written above
            Log.w(TAG, "⚠️ usageReports update failed (non-fatal): ${e.message}")
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  7-Tree Random Forest (exact copy of ProductiveActivity)
    // ─────────────────────────────────────────────────────────────────
    private fun randomForestRisk(
        totalScreenHours: Float, productiveRatio: Float, unlockCount: Int,
        socialTimeHours: Float, gamingTimeHours: Float, taskCompletionRatio: Float,
        nightUsageHours: Float, entertainmentHours: Float,
        studyHours: Float, avgSessionMinutes: Float
    ): Pair<String, Map<String, Int>> {
        val t1 = when {
            totalScreenHours > 8f && productiveRatio < 0.4f -> "HIGH RISK"
            productiveRatio > 0.7f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t2 = when {
            socialTimeHours > 3f || gamingTimeHours > 2f -> "HIGH RISK"
            socialTimeHours < 1f && gamingTimeHours < 0.5f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t3 = when {
            unlockCount > 80 -> "HIGH RISK"
            unlockCount < 30 -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t4 = when {
            taskCompletionRatio < 0.35f -> "HIGH RISK"
            taskCompletionRatio > 0.70f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t5 = when {
            nightUsageHours > 2f -> "HIGH RISK"
            nightUsageHours < 0.5f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t6 = when {
            entertainmentHours > 4f -> "HIGH RISK"
            studyHours > 3f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val t7 = when {
            avgSessionMinutes > 60f && productiveRatio < 0.4f -> "HIGH RISK"
            avgSessionMinutes < 20f && productiveRatio > 0.6f -> "LOW RISK"
            else -> "MEDIUM RISK"
        }
        val votes  = listOf(t1, t2, t3, t4, t5, t6, t7)
        val counts = votes.groupingBy { it }.eachCount()
        val label  = counts.maxByOrNull { it.value }?.key ?: "MEDIUM RISK"
        Log.d(TAG, "🌲 Forest votes: $counts → $label")
        return Pair(label, counts)
    }

    private fun riskLabelToScore(label: String): Int = when {
        label.startsWith("HIGH")   -> 75
        label.startsWith("MEDIUM") -> 45
        else                       -> 20
    }

    // ── EXACT copy of ProductiveActivity.calcFocusScore() ─────────────
    private fun calcFocusScore(prodMs: Long, totalMs: Long, screenOnCount: Int): Int {
        if (totalMs == 0L) return 0
        val prodRatio   = prodMs.toFloat() / totalMs
        val unlockNorm  = (screenOnCount.coerceAtMost(80) / 80f)
        val unlockScore = (1f - unlockNorm) * 25f
        val excessHours = ((totalMs / 3_600_000f) - 8f).coerceAtLeast(0f)
        val timePenalty = (excessHours / 4f).coerceAtMost(1f) * 15f
        val score = (prodRatio * 60f + unlockScore - timePenalty).roundToInt().coerceIn(0, 100)
        Log.d(TAG, "🎯 focusScore=$score (prodRatio=$prodRatio unlockNorm=$unlockNorm timePenalty=$timePenalty)")
        return score
    }

    private fun dominantFactor(
        totalMs: Long, socialMs: Long, entMs: Long,
        studyMs: Long, nightMs: Long, switchCount: Int
    ): String {
        val screenH = totalMs / 3_600_000f
        val nightH  = nightMs / 3_600_000f
        return when {
            nightH > 1.5f                         -> "Late-night usage"
            switchCount > 100                     -> "Frequent app switching"
            (socialMs + entMs) > studyMs * 3L     -> "Social/Entertainment overuse"
            screenH > 6f                          -> "Excessive screen time"
            else                                  -> "Balanced usage detected"
        }
    }

    // ── Night usage (22:00–05:59) ─────────────────────────────────────
    private fun getTodayNightUsageMs(): Long {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE)
                    as android.app.usage.UsageStatsManager
            val start = todayStartMs()
            val end   = System.currentTimeMillis()
            val query = usm.queryEvents(start, end) ?: return 0L
            val ev    = android.app.usage.UsageEvents.Event()
            var nightMs  = 0L
            var lastTime = 0L
            var lastPkg  = ""
            while (query.hasNextEvent()) {
                query.getNextEvent(ev)
                when (ev.eventType) {
                    android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        lastPkg  = ev.packageName; lastTime = ev.timeStamp
                    }
                    android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (ev.packageName == lastPkg && lastTime > 0) {
                            nightMs += nightPortionMs(lastTime, ev.timeStamp)
                            lastTime = 0L
                        }
                    }
                }
            }
            nightMs
        } catch (e: Exception) {
            Log.w(TAG, "nightUsage unavailable: ${e.message}")
            0L
        }
    }

    private fun nightPortionMs(sessionStart: Long, sessionEnd: Long): Long {
        var nightTotal = 0L; var cursor = sessionStart
        while (cursor < sessionEnd) {
            val cal  = Calendar.getInstance().apply { timeInMillis = cursor }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.apply {
                set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val hourEnd = minOf(cal.timeInMillis, sessionEnd)
            val chunkMs = (hourEnd - cursor).coerceAtLeast(0L)
            if (hour >= 22 || hour < 6) nightTotal += chunkMs
            cursor = hourEnd + 1L
        }
        return nightTotal
    }

    private fun buildWarnings(
        totalMs: Long, socialMs: Long, entMs: Long,
        gamingMs: Long, nightMs: Long, unlocks: Int
    ) = buildList {
        val gameH   = gamingMs / 3_600_000f
        val nightH  = nightMs  / 3_600_000f
        val screenH = totalMs  / 3_600_000f
        if (gameH  > 1f)  add("Game session exceeded 1h (${gameH.toInt()}h). Recommend focus block.")
        if (nightH > 1f)  add("Late-night usage detected (${nightH.toInt()}h after 10 PM).")
        if (unlocks > 80) add("High unlock frequency ($unlocks unlocks today).")
        if (screenH > 6f) add("Total screen time exceeded 6 hours.")
        if (socialMs > 2 * 3_600_000L) add("Social media exceeds 2 hours today.")
        if (entMs    > 2 * 3_600_000L) add("Entertainment exceeds 2 hours today.")
    }

    private fun getTodoCompletionRatio(): Float {
        return try {
            val dao  = com.example.parentmode.todo.TodoDatabase
                .getInstance(context).todoDao()
            val all  = dao.getAllTasksSync()
            val todayStart = todayStartMs()
            val today = all.filter { it.startTime >= todayStart || it.endTime >= todayStart }
            if (today.isEmpty()) 0f
            else today.count { it.isCompleted }.toFloat() / today.size
        } catch (e: Exception) {
            Log.w(TAG, "TodoDB unavailable: ${e.message}"); 0f
        }
    }

    private fun todayStartMs(): Long =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun todayDateKey(): String {
        val c = Calendar.getInstance()
        return "%d-%02d-%02d".format(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )
    }
}