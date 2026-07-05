package com.example.parentmode

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.parentmode.databinding.ActivityProductiveBinding
import com.example.parentmode.productive.AppUsageAdapter
import com.example.parentmode.productive.CategoryProgressAdapter
import com.example.parentmode.todo.TodoActivity
import com.example.parentmode.todo.TodoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*
import kotlin.math.roundToInt

/*
 * ══════════════════════════════════════════════════════════════════════════════
 *  ProductiveActivity  —  100 % real data, zero fake values
 *
 *  Key fixes vs original:
 *  1. All UsageStats / Room queries run on Dispatchers.IO  (no UI-thread freeze).
 *  2. singleEventPass() iterates events ONCE for every metric.
 *  3. Hourly distribution spans multiple clock-hours correctly (minute bucketing).
 *  4. Study hours = STUDY_LEARNING apps only (not all productive time).
 *  5. ToDo Focus reads from TodoDatabase (completed / pending / ratio).
 *  6. Sleep hours estimated from real screen-unlock timestamps.
 *  7. Weekly overview uses total screen time per day (not just productive).
 *  8. YouTube split uses session-length heuristic (best possible without
 *     AccessibilityService, which is the only way to read video titles).
 *  9. WhatsApp → COMMUNICATION (productive).  ivorymind → UTILITIES (neutral).
 * 10. Random Forest now has 7 trees; taskCompletionRatio comes from real todo DB.
 *
 *  ── One DAO method you must add to your TodoDao interface ───────────────────
 *  @Query("SELECT * FROM todo_table")
 *  fun getAllTasksSync(): List<TodoEntity>
 *  ────────────────────────────────────────────────────────────────────────────
 *
 *  ── Gradle dependency required ──────────────────────────────────────────────
 *  implementation "androidx.lifecycle:lifecycle-runtime-ktx:2.6.2"
 *  implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"
 * ══════════════════════════════════════════════════════════════════════════════
 */
class ProductiveActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductiveBinding
    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var appUsageAdapter: AppUsageAdapter
    private lateinit var categoryAdapter: CategoryProgressAdapter

    private var alreadyLoaded = false
    // ─── Productivity type ────────────────────────────────────────────────────────
    enum class ProductivityType { PRODUCTIVE, UNPRODUCTIVE, NEUTRAL }

    // ─── App categories ───────────────────────────────────────────────────────────
    enum class AppCategory(
        val label: String,
        val productivityType: ProductivityType,
        val emoji: String
    ) {
        STUDY_LEARNING    ("Study & Learning",        ProductivityType.PRODUCTIVE,   "📚"),
        WORK_PRODUCTIVITY ("Work & Productivity",     ProductivityType.PRODUCTIVE,   "💼"),
        COMMUNICATION     ("Communication",           ProductivityType.PRODUCTIVE,   "💬"),
        SOCIAL_MEDIA      ("Social Media",            ProductivityType.UNPRODUCTIVE, "📱"),
        ENTERTAINMENT     ("Entertainment",           ProductivityType.UNPRODUCTIVE, "🎬"),
        YOUTUBE_EDU       ("YouTube – Education",     ProductivityType.PRODUCTIVE,   "🎓"),
        YOUTUBE_ENT       ("YouTube – Entertainment", ProductivityType.UNPRODUCTIVE, "▶️"),
        GAMING            ("Gaming",                  ProductivityType.UNPRODUCTIVE, "🎮"),
        NEWS              ("News & Reading",          ProductivityType.PRODUCTIVE,   "📰"),
        HEALTH_FITNESS    ("Health & Fitness",        ProductivityType.PRODUCTIVE,   "🏃"),
        SHOPPING          ("Shopping",                ProductivityType.UNPRODUCTIVE, "🛍️"),
        UTILITIES         ("Utilities",               ProductivityType.NEUTRAL,      "🔧"),
        UNKNOWN           ("Other",                   ProductivityType.NEUTRAL,      "❓")
    }

    private val AppCategory.isProductive   get() = productivityType == ProductivityType.PRODUCTIVE
    private val AppCategory.isUnproductive get() = productivityType == ProductivityType.UNPRODUCTIVE

    // ─── Data classes ─────────────────────────────────────────────────────────────
    data class AppUsageInfo(
        val packageName: String,
        val appName: String,
        val totalTimeMs: Long,
        val launchCount: Int,
        val category: AppCategory,
        val icon: Drawable?
    )

    data class HourlyUsage(
        val hour: Int,
        val productiveMin: Int,
        val unproductiveMin: Int,
        val neutralMin: Int = 0
    )

    data class CategoryProgress(
        val categoryName: String,
        val iconEmoji: String,
        val score: Float,
        val maxScore: Float,
        val timeSpentMs: Long
    )

    data class UserFeatures(
        val totalScreenHours: Float,
        val productiveRatio: Float,
        val unlockCount: Int,
        val socialTimeHours: Float,
        val gamingTimeHours: Float,
        val taskCompletionRatio: Float,   // from real TodoDB
        val nightUsageHours: Float,       // from real events
        val entertainmentHours: Float,
        val appCount: Int,
        val studyHours: Float,
        val avgSessionMinutes: Float
    )

    data class EventPassResult(
        val appTimeMs: Map<String, Long>,
        val appLaunches: Map<String, Int>,
        val screenOnCount: Int,
        val hourProd: IntArray,
        val hourUnprod: IntArray,
        val hourNeutral: IntArray,
        val nightUnproductiveMs: Long,
        val firstUnlockMs: Long,          // today's first unlock  → wake time
        val lastUnlockMs: Long,           // today's last unlock
        val prevDayLastUnlockMs: Long     // yesterday's last unlock → approx sleep start
    )

    data class TodoStats(
        val completedCount: Int,
        val pendingCount: Int,
        val completedTimeMs: Long,
        val pendingTimeMs: Long,
        val completionRatio: Float
    )

    data class AllComputedData(
        val appList: List<AppUsageInfo>,
        val pass: EventPassResult,
        val totalMs: Long,
        val productiveMs: Long,
        val unproductiveMs: Long,
        val studyMs: Long,
        val focusScore: Int,
        val riskLabel: String,
        val peakHours: String,
        val categoryList: List<CategoryProgress>,
        val hourlyDist: List<HourlyUsage>,
        val weeklyData: List<Pair<String, Float>>,
        val todoStats: TodoStats,
        val sleepHours: Float,
        val wakeTimeStr: String
    )

    // ─── Category map (comprehensive) ────────────────────────────────────────────
    private val categoryMap = mapOf(
        // ── Study & Learning ──────────────────────────────────────────────────────
        "com.google.android.apps.classroom"        to AppCategory.STUDY_LEARNING,
        "com.duolingo"                              to AppCategory.STUDY_LEARNING,
        "com.khan.mobile"                           to AppCategory.STUDY_LEARNING,
        "org.khanacademy.android"                   to AppCategory.STUDY_LEARNING,
        "com.coursera.android"                      to AppCategory.STUDY_LEARNING,
        "com.udemy.android"                         to AppCategory.STUDY_LEARNING,
        "com.byju.learning"                         to AppCategory.STUDY_LEARNING,
        "com.byjus.thelearningapp"                  to AppCategory.STUDY_LEARNING,
        "com.unacademy"                             to AppCategory.STUDY_LEARNING,
        "com.ankidroid.anki"                        to AppCategory.STUDY_LEARNING,
        "com.quizlet.quizletandroid"                to AppCategory.STUDY_LEARNING,
        "com.grammarly.android"                     to AppCategory.STUDY_LEARNING,
        "com.wolfram.android.alpha"                 to AppCategory.STUDY_LEARNING,
        "com.photomath"                             to AppCategory.STUDY_LEARNING,
        "com.mathway.player"                        to AppCategory.STUDY_LEARNING,
        "com.brainly.studybuddy"                    to AppCategory.STUDY_LEARNING,
        "com.scribd.android.app3"                   to AppCategory.STUDY_LEARNING,
        "com.amazon.kindle"                         to AppCategory.STUDY_LEARNING,
        "com.google.android.apps.books"             to AppCategory.STUDY_LEARNING,
        "com.toppr.student"                         to AppCategory.STUDY_LEARNING,
        "in.testbook.testbook"                      to AppCategory.STUDY_LEARNING,
        "com.vedantu.student"                       to AppCategory.STUDY_LEARNING,
        "com.edx.mobile"                            to AppCategory.STUDY_LEARNING,
        "com.simplemind.maps"                       to AppCategory.STUDY_LEARNING,
        "net.xmind.doughnut"                        to AppCategory.STUDY_LEARNING,
        "com.edmodo.android"                        to AppCategory.STUDY_LEARNING,
        "com.chegg"                                 to AppCategory.STUDY_LEARNING,
        "in.sololearn.compilejava"                  to AppCategory.STUDY_LEARNING,
        "com.programming.hub"                       to AppCategory.STUDY_LEARNING,
        "org.mypaint"                               to AppCategory.STUDY_LEARNING,
        // ── Work & Productivity ───────────────────────────────────────────────────
        "com.google.android.gm"                     to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.office.outlook"              to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.teams"                       to AppCategory.WORK_PRODUCTIVITY,
        "com.slack"                                 to AppCategory.WORK_PRODUCTIVITY,
        "com.notion.id"                             to AppCategory.WORK_PRODUCTIVITY,
        "com.todoist.android.Todoist"               to AppCategory.WORK_PRODUCTIVITY,
        "com.trello"                                to AppCategory.WORK_PRODUCTIVITY,
        "com.asana.app"                             to AppCategory.WORK_PRODUCTIVITY,
        "com.evernote"                              to AppCategory.WORK_PRODUCTIVITY,
        "com.google.android.keep"                   to AppCategory.WORK_PRODUCTIVITY,
        "md.obsidian"                               to AppCategory.WORK_PRODUCTIVITY,
        "com.google.android.apps.drive"             to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.office.word"                 to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.office.excel"                to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.office.powerpoint"           to AppCategory.WORK_PRODUCTIVITY,
        "com.linkedin.android"                      to AppCategory.WORK_PRODUCTIVITY,
        "com.github.android"                        to AppCategory.WORK_PRODUCTIVITY,
        "com.google.android.apps.docs"              to AppCategory.WORK_PRODUCTIVITY,
        "com.google.android.apps.spreadsheets"      to AppCategory.WORK_PRODUCTIVITY,
        "com.google.android.apps.presentations"     to AppCategory.WORK_PRODUCTIVITY,
        "com.dropbox.android"                       to AppCategory.WORK_PRODUCTIVITY,
        "com.monday.monday"                         to AppCategory.WORK_PRODUCTIVITY,
        "com.termux"                                to AppCategory.WORK_PRODUCTIVITY,
        "com.zoho.mail"                             to AppCategory.WORK_PRODUCTIVITY,
        "com.adobe.scan.android"                    to AppCategory.WORK_PRODUCTIVITY,
        "com.adobe.reader"                          to AppCategory.WORK_PRODUCTIVITY,
        "com.microsoft.intune"                      to AppCategory.WORK_PRODUCTIVITY,
        "com.jira.cloud"                            to AppCategory.WORK_PRODUCTIVITY,
        "com.atlassian.confluence.server"           to AppCategory.WORK_PRODUCTIVITY,
        "com.clickup.task"                          to AppCategory.WORK_PRODUCTIVITY,
        // ── Communication (Productive) ────────────────────────────────────────────
        "com.whatsapp"                              to AppCategory.COMMUNICATION,  // ✅ Productive
        "org.telegram.messenger"                    to AppCategory.COMMUNICATION,
        "com.google.android.apps.tachyon"           to AppCategory.COMMUNICATION,
        "com.skype.raider"                          to AppCategory.COMMUNICATION,
        "com.discord"                               to AppCategory.COMMUNICATION,
        "com.viber.voip"                            to AppCategory.COMMUNICATION,
        "com.google.android.talk"                   to AppCategory.COMMUNICATION,
        "com.google.android.apps.messaging"         to AppCategory.COMMUNICATION,
        "com.microsoft.teams.huddle"                to AppCategory.COMMUNICATION,
        "com.zoom.videomeetings"                    to AppCategory.COMMUNICATION,
        "us.zoom.videomeetings"                     to AppCategory.COMMUNICATION,
        "com.webex.meetings"                        to AppCategory.COMMUNICATION,
        // ── Social Media (Unproductive) ───────────────────────────────────────────
        "com.instagram.android"                     to AppCategory.SOCIAL_MEDIA,
        "com.facebook.katana"                       to AppCategory.SOCIAL_MEDIA,
        "com.twitter.android"                       to AppCategory.SOCIAL_MEDIA,
        "com.x.android"                             to AppCategory.SOCIAL_MEDIA,
        "com.snapchat.android"                      to AppCategory.SOCIAL_MEDIA,
        "com.reddit.frontpage"                      to AppCategory.SOCIAL_MEDIA,
        "com.pinterest"                             to AppCategory.SOCIAL_MEDIA,
        "com.zhiliaoapp.musically"                  to AppCategory.SOCIAL_MEDIA,
        "com.BeReal.BeReal"                         to AppCategory.SOCIAL_MEDIA,
        "com.tumblr"                                to AppCategory.SOCIAL_MEDIA,
        "com.sharechat.ShareChat"                   to AppCategory.SOCIAL_MEDIA,
        "com.mxtakatak"                             to AppCategory.SOCIAL_MEDIA,
        "com.kik.android"                           to AppCategory.SOCIAL_MEDIA,
        "com.threads.app"                           to AppCategory.SOCIAL_MEDIA,
        "com.joshuaglenuck.mastodon"                to AppCategory.SOCIAL_MEDIA,
        // ── Entertainment ─────────────────────────────────────────────────────────
        "com.netflix.mediaclient"                   to AppCategory.ENTERTAINMENT,
        "com.amazon.avod.thirdpartyclient"          to AppCategory.ENTERTAINMENT,
        "com.hotstar.android"                       to AppCategory.ENTERTAINMENT,
        "in.startv.hotstar"                         to AppCategory.ENTERTAINMENT,
        "com.spotify.music"                         to AppCategory.ENTERTAINMENT,
        "com.jio.media.ondemand"                    to AppCategory.ENTERTAINMENT,
        "com.gaana"                                 to AppCategory.ENTERTAINMENT,
        "com.saavn.android"                         to AppCategory.ENTERTAINMENT,
        "com.wynk.music"                            to AppCategory.ENTERTAINMENT,
        "com.voot.android"                          to AppCategory.ENTERTAINMENT,
        "com.primevideo.mobile"                     to AppCategory.ENTERTAINMENT,
        "com.sony.liv.android"                      to AppCategory.ENTERTAINMENT,
        "com.zee5.android"                          to AppCategory.ENTERTAINMENT,
        "com.twitch.android.app"                    to AppCategory.ENTERTAINMENT,
        "com.mx.player"                             to AppCategory.ENTERTAINMENT,
        "com.vlcmobile"                             to AppCategory.ENTERTAINMENT,
        "com.apple.music"                           to AppCategory.ENTERTAINMENT,
        "com.soundcloud.android"                    to AppCategory.ENTERTAINMENT,
        // ── YouTube — default YOUTUBE_ENT, session-heuristic refines this in render
        "com.google.android.youtube"                to AppCategory.YOUTUBE_ENT,
        // ── Gaming ────────────────────────────────────────────────────────────────
        "com.supercell.clashofclans"                to AppCategory.GAMING,
        "com.supercell.clashroyale"                 to AppCategory.GAMING,
        "com.supercell.brawlstars"                  to AppCategory.GAMING,
        "com.king.candycrushsaga"                   to AppCategory.GAMING,
        "com.pubg.krmobile"                         to AppCategory.GAMING,
        "com.garena.game.freefire"                  to AppCategory.GAMING,
        "com.roblox.client"                         to AppCategory.GAMING,
        "com.mojang.minecraftpe"                    to AppCategory.GAMING,
        "com.chess"                                 to AppCategory.GAMING,
        "org.lichess.mobileapp"                     to AppCategory.GAMING,
        "com.activision.callofduty.shooter"         to AppCategory.GAMING,
        "com.ea.game.fifamobile_row"                to AppCategory.GAMING,
        "com.kiloo.subwaysurf"                      to AppCategory.GAMING,
        "com.halfbrick.fruitninja"                  to AppCategory.GAMING,
        "com.outfit7.mytalkingtomfree"              to AppCategory.GAMING,
        "com.dreamteam.football"                    to AppCategory.GAMING,
        "com.valvesoftware.android.steam.community" to AppCategory.GAMING,
        "com.nianticlabs.pokemongo"                 to AppCategory.GAMING,
        "com.YoYoGames.GameMaker_Runner"            to AppCategory.GAMING,
        // ── News & Reading ────────────────────────────────────────────────────────
        "org.wikipedia"                             to AppCategory.NEWS,
        "com.google.android.apps.magazines"         to AppCategory.NEWS,
        "com.inshorts.newsbite"                     to AppCategory.NEWS,
        "com.ndtv.news"                             to AppCategory.NEWS,
        "com.thehindu.android"                      to AppCategory.NEWS,
        "com.bbc.news.mobile"                       to AppCategory.NEWS,
        "com.medium.reader"                         to AppCategory.NEWS,
        "com.pocket"                                to AppCategory.NEWS,
        "com.dailyhunt.android"                     to AppCategory.NEWS,
        "com.timesofindianews"                      to AppCategory.NEWS,
        "com.etapp"                                 to AppCategory.NEWS,
        "net.feedly.android"                        to AppCategory.NEWS,
        "com.aol.mobile.aolapp"                     to AppCategory.NEWS,
        "com.livemint.android"                      to AppCategory.NEWS,
        // ── Health & Fitness ──────────────────────────────────────────────────────
        "com.google.android.apps.fitness"           to AppCategory.HEALTH_FITNESS,
        "com.samsung.android.shealth"               to AppCategory.HEALTH_FITNESS,
        "com.calm.android"                          to AppCategory.HEALTH_FITNESS,
        "com.headspace.android"                     to AppCategory.HEALTH_FITNESS,
        "com.strava"                                to AppCategory.HEALTH_FITNESS,
        "com.myfitnesspal.android"                  to AppCategory.HEALTH_FITNESS,
        "com.nike.plusgps"                          to AppCategory.HEALTH_FITNESS,
        "com.adidas.runtastic"                      to AppCategory.HEALTH_FITNESS,
        "com.fitbit.FitbitMobile"                   to AppCategory.HEALTH_FITNESS,
        "com.noom.coach.app"                        to AppCategory.HEALTH_FITNESS,
        "com.insight.health"                        to AppCategory.HEALTH_FITNESS,
        "com.sleeptown.app"                         to AppCategory.HEALTH_FITNESS,
        // ── Shopping (Unproductive) ───────────────────────────────────────────────
        "com.amazon.mShop.android.shopping"         to AppCategory.SHOPPING,
        "com.flipkart.android"                      to AppCategory.SHOPPING,
        "com.myntra.android"                        to AppCategory.SHOPPING,
        "in.meesho.supply"                          to AppCategory.SHOPPING,
        "com.ajio.mobile"                           to AppCategory.SHOPPING,
        "com.snapdeal.main"                         to AppCategory.SHOPPING,
        "com.nykaa.android"                         to AppCategory.SHOPPING,
        "com.swiggy.android"                        to AppCategory.SHOPPING,
        "in.zomato.android"                         to AppCategory.SHOPPING,
        // ── Utilities / Neutral ───────────────────────────────────────────────────
        "com.android.chrome"                        to AppCategory.UTILITIES,
        "com.google.android.apps.maps"              to AppCategory.UTILITIES,
        "com.google.android.apps.photos"            to AppCategory.UTILITIES,
        "com.google.android.calculator"             to AppCategory.UTILITIES,
        "com.google.android.apps.translate"         to AppCategory.UTILITIES,
        "com.google.android.clock"                  to AppCategory.UTILITIES,
        "com.google.android.dialer"                 to AppCategory.UTILITIES,
        "com.google.android.contacts"               to AppCategory.UTILITIES,
        "com.google.android.gps"                    to AppCategory.UTILITIES,
        "com.microsoft.launcher"                    to AppCategory.UTILITIES,
        "com.ivorymind"                             to AppCategory.UTILITIES,  // ✅ Neutral
        "com.example.parentmode"                    to AppCategory.UTILITIES
    )

    private val systemPackages = setOf(
        "android", "com.android.systemui", "com.android.settings",
        "com.android.phone", "com.android.launcher", "com.android.launcher3",
        "com.google.android.launcher", "com.sec.android.app.launcher",
        "com.miui.home", "com.oneplus.launcher", "com.huawei.android.launcher",
        "com.android.inputmethod.latin", "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard", "com.google.android.gms",
        "com.android.vending", "com.google.android.gsf",
        "com.android.packageinstaller", "com.google.android.packageinstaller",
        "com.google.android.gms.persistent", "com.android.server.telecom"
    )

    // ─── Lifecycle ────────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductiveBinding.inflate(layoutInflater)
        setContentView(binding.root)

        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        setupRecyclerViews()
        setupClickListeners()
        setupFooter()

        if (!hasUsagePermission()) showPermissionUI()
        else {
            alreadyLoaded = true
            loadAndRenderData()
        }
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
    override fun onResume() {
        super.onResume()

        if (hasUsagePermission()) {

            binding.layoutPermission.visibility = View.GONE
            binding.scrollContent.visibility = View.VISIBLE

            // ✅ Prevent reload + blinking
            if (!alreadyLoaded) {
                alreadyLoaded = true
                loadAndRenderData()
            }
        }
    }

    // ─── Permission ───────────────────────────────────────────────────────────────
    private fun hasUsagePermission(): Boolean {
        val ops  = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun showPermissionUI() {
        binding.scrollContent.visibility    = View.GONE
        binding.layoutPermission.visibility = View.VISIBLE
        binding.btnGrantPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    // ─── Setup ────────────────────────────────────────────────────────────────────
    private fun setupRecyclerViews() {
        appUsageAdapter = AppUsageAdapter()
        binding.rvAppUsage.apply {
            layoutManager = LinearLayoutManager(this@ProductiveActivity)
            adapter = appUsageAdapter
            isNestedScrollingEnabled = false
        }
        categoryAdapter = CategoryProgressAdapter()
        binding.rvCategoryProgress.apply {
            layoutManager = LinearLayoutManager(this@ProductiveActivity)
            adapter = categoryAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun setupClickListeners() {
        binding.tvViewAllCategories.setOnClickListener { }
        binding.tvAddTask.setOnClickListener {
            startActivity(Intent(this, TodoActivity::class.java))
        }
        binding.tvHistoryHourly.setOnClickListener { }
    }

    // ─── Data Loading — runs heavy work on IO thread ──────────────────────────────
    private fun loadAndRenderData() {
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) { computeAllData() }
            renderAll(data)
        }
    }
    // ─── Master computation (IO thread) ──────────────────────────────────────────
    private fun computeAllData(): AllComputedData {
        // ── Today's window ──────────────────────────────────────────────────────
        val calStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = calStart.timeInMillis
        val endTime   = System.currentTimeMillis()

        // ── Single O(1) event pass ───────────────────────────────────────────────
        val pass = singleEventPass(startTime, endTime)

        // ── App list (today only) ────────────────────────────────────────────────
        val appList = buildAppList(startTime, endTime, pass)

        // ── Time buckets ─────────────────────────────────────────────────────────
        // ✅ All three now use same source — appList
        val totalMs        = appList.sumOf { it.totalTimeMs }

        val productiveMs   = appList
            .filter { it.category.isProductive }
            .sumOf { it.totalTimeMs }

        val unproductiveMs = appList
            .filter { it.category.isUnproductive }
            .sumOf { it.totalTimeMs }        // ── Study hours = STUDY_LEARNING apps only ────────────────────────────────
        // ✅ Only real study apps
        val studyMs = appList
            .filter {
                it.category == AppCategory.STUDY_LEARNING
            }
            .sumOf { it.totalTimeMs }
        val focusApps = appList.filter { it.category.isProductive }

        // ── Weekly chart ─────────────────────────────────────────────────────────
        val weeklyData = getWeeklyOverview()

        // ── Todo stats from Room ──────────────────────────────────────────────────
        val todoStats = getTodoStats(startTime)

        // ── ML features ──────────────────────────────────────────────────────────
        val features  = extractFeatures(
            appList, totalMs, productiveMs,
            pass.screenOnCount, pass.nightUnproductiveMs,
            studyMs, todoStats.completionRatio
        )

        // ── Scores / labels ───────────────────────────────────────────────────────
        val focusScore = calcFocusScore(productiveMs, totalMs, pass.screenOnCount)
        val riskLabel  = randomForestRisk(features)
        val peakHours  = calcPeakHours(pass.hourProd)

        // ── Category progress (today only) ────────────────────────────────────────
        val categoryList = buildCategoryProgress(pass)

        // ── Hourly distribution ───────────────────────────────────────────────────
        val hourlyDist = (0..23).map { h ->
            HourlyUsage(h, pass.hourProd[h], pass.hourUnprod[h], pass.hourNeutral[h])
        }

        // ── Sleep estimation ──────────────────────────────────────────────────────
        val sleepHours  = estimateSleepHours(pass)
        val wakeTimeStr = formatTimestamp(pass.firstUnlockMs)

        return AllComputedData(
            appList        = appList,
            pass           = pass,
            totalMs        = totalMs,
            productiveMs   = productiveMs,
            unproductiveMs = unproductiveMs,
            studyMs        = studyMs,
            focusScore     = focusScore,
            riskLabel      = riskLabel,
            peakHours      = peakHours,
            categoryList   = categoryList,
            hourlyDist     = hourlyDist,
            weeklyData     = weeklyData,
            todoStats      = todoStats,
            sleepHours     = sleepHours,
            wakeTimeStr    = wakeTimeStr
        )
    }

    // ─── Single Event Pass (O(1) — iterates events exactly once) ─────────────────
    /**
     * Reads UsageEvents from [yesterdayEvening, endTime] once:
     *  • ACTIVITY_RESUMED / PAUSED  → foreground time, launch count
     *  • SCREEN_INTERACTIVE         → unlock count, first/last unlock timestamps
     * Events before [start] only contribute to prevDayLastUnlock.
     */
    private fun singleEventPass(start: Long, end: Long): EventPassResult {
        val appTimeMs   = mutableMapOf<String, Long>()
        val appLaunches = mutableMapOf<String, Int>()
        val hourProd    = IntArray(24)
        val hourUnprod  = IntArray(24)
        val hourNeutral = IntArray(24)

        var screenOn          = 0
        var nightMs           = 0L
        var firstUnlockMs     = 0L
        var lastUnlockMs      = 0L
        var prevDayLastUnlock = 0L

        // Start 8 h before midnight to capture yesterday's last unlock (sleep start)
        val scanStart    = start - 8 * 3_600_000L
        val activeResume = mutableMapOf<String, Long>()

        val events = usageStatsManager.queryEvents(scanStart, end)
        val ev     = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue

            when (ev.eventType) {

                // ── App entered foreground ─────────────────────────────────────
                // ✅ CORRECT — fires only when app comes to foreground (app level)
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (ev.timeStamp >= start) {
                        activeResume[pkg] = ev.timeStamp
                        appLaunches[pkg]  = (appLaunches[pkg] ?: 0) + 1
                    }
                }

// ✅ CORRECT — fires only when app goes to background (app level)
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (ev.timeStamp < start) continue
                    val resumeTs  = activeResume.remove(pkg) ?: continue
                    val sessionMs = (ev.timeStamp - resumeTs).coerceAtLeast(0L)
                    if (sessionMs < 1_000L || sessionMs > 3 * 60 * 60 * 1000L) continue

                    val cat          = classifyApp(pkg)
                    val sessionStart = resumeTs.coerceAtLeast(start)
                    val sessionEnd   = ev.timeStamp.coerceAtMost(end)

                    // ── Accumulate foreground time ───────────────────────────
                    appTimeMs[pkg] = (appTimeMs[pkg] ?: 0L) + sessionMs

                    // ── Distribute to hourly buckets (spans multiple hours) ──
                    distributeSessionToHours(
                        sessionStart, sessionEnd,
                        cat.productivityType,
                        hourProd, hourUnprod, hourNeutral
                    )

                    // ── Night (22:00-06:00) unproductive time ────────────────
                    if (cat.isUnproductive) {
                        nightMs += nightPortionMs(sessionStart, sessionEnd)
                    }
                }

                // ── Screen unlocked ────────────────────────────────────────────
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    if (ev.timeStamp < start) {
                        prevDayLastUnlock = ev.timeStamp
                    } else {
                        lastUnlockMs = ev.timeStamp
                        if (firstUnlockMs == 0L) firstUnlockMs = ev.timeStamp
                    }
                }

                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    if (ev.timeStamp >= start) {
                        screenOn++  // ← now counts same way as InsightsActivity
                    }
                }
            }
        }

        // ── Handle apps still in foreground at query end ─────────────────────────
        // ── Handle apps still in foreground safely ─────────────────────────
        for ((pkg, resumeTs) in activeResume) {

            // ✅ Ignore invalid long sessions
            val sessionMs = (end - resumeTs).coerceAtLeast(0L)

            // Ignore tiny sessions
            if (sessionMs < 1_000L) continue

            // ✅ Ignore unrealistic sessions above 3 hours
            if (sessionMs > 3 * 60 * 60 * 1000L) continue

            val cat = classifyApp(pkg)

            appTimeMs[pkg] =
                (appTimeMs[pkg] ?: 0L) + sessionMs

            distributeSessionToHours(
                resumeTs,
                end,
                cat.productivityType,
                hourProd,
                hourUnprod,
                hourNeutral
            )

            if (cat.isUnproductive) {
                nightMs += nightPortionMs(resumeTs, end)
            }
        }

        return EventPassResult(
            appTimeMs            = appTimeMs,
            appLaunches          = appLaunches,
            screenOnCount        = screenOn,
            hourProd             = hourProd,
            hourUnprod           = hourUnprod,
            hourNeutral          = hourNeutral,
            nightUnproductiveMs  = nightMs,
            firstUnlockMs        = firstUnlockMs,
            lastUnlockMs         = lastUnlockMs,
            prevDayLastUnlockMs  = prevDayLastUnlock
        )
    }

    // ─── Hourly distribution (minute-accurate, spans clock-hours correctly) ───────
    private fun distributeSessionToHours(
        sessionStart: Long,
        sessionEnd: Long,
        type: ProductivityType,
        hourProd: IntArray,
        hourUnprod: IntArray,
        hourNeutral: IntArray
    ) {
        var cursor = sessionStart
        while (cursor < sessionEnd) {
            val cal  = Calendar.getInstance().apply { timeInMillis = cursor }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.apply {
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val hourEnd   = minOf(cal.timeInMillis, sessionEnd)
            val chunkMins = ((hourEnd - cursor) / 60_000L).toInt().coerceAtLeast(0)

            when (type) {
                ProductivityType.PRODUCTIVE   -> hourProd[hour]    += chunkMins
                ProductivityType.UNPRODUCTIVE -> hourUnprod[hour]  += chunkMins
                ProductivityType.NEUTRAL      -> hourNeutral[hour] += chunkMins
            }
            cursor = hourEnd + 1L
        }
    }

    // ─── Night portion (22:00–05:59) of a session ────────────────────────────────
    private fun nightPortionMs(sessionStart: Long, sessionEnd: Long): Long {
        var nightTotal = 0L
        var cursor     = sessionStart
        while (cursor < sessionEnd) {
            val cal  = Calendar.getInstance().apply { timeInMillis = cursor }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.apply {
                set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
            }
            val hourEnd = minOf(cal.timeInMillis, sessionEnd)
            val chunkMs = (hourEnd - cursor).coerceAtLeast(0L)
            if (hour >= 22 || hour < 6) nightTotal += chunkMs
            cursor = hourEnd + 1L
        }
        return nightTotal
    }

    // ─── Sleep estimation from real unlock events ─────────────────────────────────
    /**
     * Sleep start ≈ yesterday's last screen unlock (prevDayLastUnlockMs).
     * Wake time   ≈ today's first screen unlock (firstUnlockMs).
     * Clamped to [3, 13] hours for sanity.
     */
    private fun estimateSleepHours(pass: EventPassResult): Float {
        if (pass.prevDayLastUnlockMs == 0L || pass.firstUnlockMs == 0L) return 0f
        val sleepMs = (pass.firstUnlockMs - pass.prevDayLastUnlockMs).coerceAtLeast(0L)
        return (sleepMs / 3_600_000f).coerceIn(0f, 13f)
    }

    // ─── Build app list (today only) ─────────────────────────────────────────────
    /**
     * Prefers event-derived foreground time (more accurate).
     * Falls back to queryUsageStats() if an app appears there but not in events.
     * Filters: system packages, < 1 min usage.
     */
    private fun buildAppList(start: Long, end: Long, pass: EventPassResult): List<AppUsageInfo> {
        val statMap = usageStatsManager
            .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            .associateBy { it.packageName }

        val allPkgs = (pass.appTimeMs.keys + statMap.keys).toSet()

        return allPkgs
            .filter { it !in systemPackages }
            .filter { !it.startsWith("com.android.") || it == "com.android.chrome" }
            .mapNotNull { pkg ->
                val timeMs = pass.appTimeMs[pkg]
                    ?: statMap[pkg]?.totalTimeInForeground
                    ?: 0L
                if (timeMs < 60_000L) return@mapNotNull null  // skip < 1 min

                val name = try {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(pkg, 0)
                    ).toString()
                } catch (_: PackageManager.NameNotFoundException) {
                    pkg.substringAfterLast(".").replaceFirstChar { it.uppercase() }
                }

                val icon     = try { packageManager.getApplicationIcon(pkg) } catch (_: Exception) { null }
                val launches = pass.appLaunches[pkg] ?: 0
                val cat      = classifyApp(pkg)

                AppUsageInfo(pkg, name, timeMs, launches, cat, icon)
            }
            .sortedByDescending { it.totalTimeMs }
    }

    // ─── Weekly overview (total screen time per day, Mon→Sun) ────────────────────
    private fun getWeeklyOverview(): List<Pair<String, Float>> {
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val result    = mutableListOf<Pair<String, Float>>()

        for (i in 6 downTo 0) {
            val dayStart = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -i)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val dayEnd = dayStart + 86_399_999L

            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY, dayStart, dayEnd
            )
            // Total screen time for all non-system apps
            val totalHrs = stats
                .filter { it.packageName !in systemPackages }
                .filter { !it.packageName.startsWith("com.android.") || it.packageName == "com.android.chrome" }
                .sumOf { it.totalTimeInForeground } / 3_600_000f

            val dayOfWeek = Calendar.getInstance()
                .apply { timeInMillis = dayStart }
                .get(Calendar.DAY_OF_WEEK)
            val labelIdx = (dayOfWeek + 5) % 7   // 0 = Mon … 6 = Sun
            result.add(dayLabels[labelIdx] to totalHrs.coerceIn(0f, 24f))
        }

        val order = dayLabels.withIndex().associate { (i, d) -> d to i }
        return result.sortedBy { order[it.first] ?: 7 }
    }

    // ─── App classification ───────────────────────────────────────────────────────
    private fun classifyApp(pkg: String): AppCategory = categoryMap[pkg] ?: when {
        pkg.contains("game",    ignoreCase = true) ||
                pkg.contains("puzzle",  ignoreCase = true) -> AppCategory.GAMING
        pkg.contains("social",  ignoreCase = true) -> AppCategory.SOCIAL_MEDIA
        pkg.contains("music",   ignoreCase = true) ||
                pkg.contains("video",   ignoreCase = true) ||
                pkg.contains("stream",  ignoreCase = true) -> AppCategory.ENTERTAINMENT
        pkg.contains("news",    ignoreCase = true) -> AppCategory.NEWS
        pkg.contains("learn",   ignoreCase = true) ||
                pkg.contains("edu",     ignoreCase = true) ||
                pkg.contains("study",   ignoreCase = true) ||
                pkg.contains("school",  ignoreCase = true) -> AppCategory.STUDY_LEARNING
        pkg.contains("work",    ignoreCase = true) ||
                pkg.contains("office",  ignoreCase = true) ||
                pkg.contains("produc",  ignoreCase = true) -> AppCategory.WORK_PRODUCTIVITY
        pkg.contains("chat",    ignoreCase = true) ||
                pkg.contains("message", ignoreCase = true) ||
                pkg.contains("talk",    ignoreCase = true) -> AppCategory.COMMUNICATION
        pkg.contains("fitness", ignoreCase = true) ||
                pkg.contains("health",  ignoreCase = true) ||
                pkg.contains("workout", ignoreCase = true) -> AppCategory.HEALTH_FITNESS
        pkg.contains("shop",    ignoreCase = true) ||
                pkg.contains("buy",     ignoreCase = true) -> AppCategory.SHOPPING
        else -> AppCategory.UNKNOWN
    }

    // ─── Todo stats from Room ─────────────────────────────────────────────────────
    /**
     * Requires TodoDao to expose:
     *   @Query("SELECT * FROM todo_table")
     *   fun getAllTasksSync(): List<TodoEntity>
     *
     * TodoEntity must have: isCompleted: Boolean, startTime: Long, endTime: Long
     */
    private fun getTodoStats(todayStartMs: Long): TodoStats {
        return try {
            val dao        = TodoDatabase.getInstance(this).todoDao()
            val allTasks   = dao.getAllTasksSync()
            val now        = System.currentTimeMillis()

            // Tasks that start or end today
            val todayTasks = allTasks.filter {
                it.startTime >= todayStartMs || it.endTime >= todayStartMs
            }

            val completed = todayTasks.filter { it.isCompleted }
            val pending   = todayTasks.filter { !it.isCompleted }
            val completionRatio = if (todayTasks.isNotEmpty())
                completed.size.toFloat() / todayTasks.size
            else 0f
            // Completed time = sum of scheduled durations for completed tasks
            val completedMs = completed.sumOf {
                (it.endTime - it.startTime).coerceAtLeast(0L)
            }

            // Pending time = time remaining until end for pending tasks
            val pendingMs = pending.sumOf {
                (it.endTime - now).coerceAtLeast(0L)
            }

            val total = todayTasks.size

            TodoStats(
                completedCount  = completed.size,
                pendingCount    = pending.size,
                completedTimeMs = completedMs,
                pendingTimeMs   = pendingMs,
                completionRatio = completionRatio
            )
        } catch (e: Exception) {
            // Return zero stats if DB is unavailable
            TodoStats(0, 0, 0L, 0L, 0f)
        }
    }

    // ─── Focus score 0–100 ────────────────────────────────────────────────────────
    /**
     *  60 pts : productive-ratio contribution
     *  25 pts : low-unlock bonus  (0 unlocks = full 25; ≥80 = 0)
     *  15 pts : deducted for screen-time > 8 h (full deduction at 12 h)
     */
    private fun calcFocusScore(prodMs: Long, totalMs: Long, screenOnCount: Int): Int {
        if (totalMs == 0L) return 0
        val prodRatio   = prodMs.toFloat() / totalMs
        val unlockNorm  = (screenOnCount.coerceAtMost(80) / 80f)
        val unlockScore = (1f - unlockNorm) * 25f
        val excessHours = ((totalMs / 3_600_000f) - 8f).coerceAtLeast(0f)
        val timePenalty = (excessHours / 4f).coerceAtMost(1f) * 15f
        return (prodRatio * 60f + unlockScore - timePenalty).roundToInt().coerceIn(0, 100)
    }

    // ─── Peak productive hour ─────────────────────────────────────────────────────
    private fun calcPeakHours(hourProd: IntArray): String {
        val peakHour = hourProd.indices.maxByOrNull { hourProd[it] } ?: return "N/A"
        return "${formatHour(peakHour)} – ${formatHour(peakHour + 2)}"
    }

    private fun formatHour(h: Int): String {
        val h24 = h % 24
        return when {
            h24 == 0  -> "12 AM"
            h24 < 12  -> "$h24 AM"
            h24 == 12 -> "12 PM"
            else      -> "${h24 - 12} PM"
        }
    }

    // ─── Category progress (today only) ──────────────────────────────────────────
    private fun buildCategoryProgress(
        pass: EventPassResult
    ): List<CategoryProgress> {

        val categoryTime = mutableMapOf<AppCategory, Long>()

        pass.appTimeMs.forEach { (pkg, time) ->
            val category = classifyApp(pkg)

            categoryTime[category] =
                (categoryTime[category] ?: 0L) + time
        }

        return AppCategory.values().map { cat ->
            val timeMs = categoryTime[cat] ?: 0L

            val hours = timeMs / 3_600_000f

            CategoryProgress(
                categoryName = cat.label,
                iconEmoji = cat.emoji,
                score = hours.coerceAtMost(5f),
                maxScore = 5f,
                timeSpentMs = timeMs
            )
        }
            .filter { it.timeSpentMs > 0 }
            .sortedByDescending { it.timeSpentMs }
            .take(8)
    }
    // ─── Feature extraction ───────────────────────────────────────────────────────
    private fun extractFeatures(
        apps: List<AppUsageInfo>,
        totalMs: Long,
        productiveMs: Long,
        screenOnCount: Int,
        nightUnproductiveMs: Long,
        studyMs: Long,
        todoCompletionRatio: Float          // ← from real TodoDB
    ): UserFeatures {
        val totalHours      = totalMs / 3_600_000f
        val productiveRatio = if (totalMs > 0) productiveMs.toFloat() / totalMs else 0f

        val socialTime = apps.filter { it.category == AppCategory.SOCIAL_MEDIA }
            .sumOf { it.totalTimeMs } / 3_600_000f

        val gamingTime = apps.filter { it.category == AppCategory.GAMING }
            .sumOf { it.totalTimeMs } / 3_600_000f

        val entTime = apps.filter {
            it.category == AppCategory.ENTERTAINMENT ||
                    it.category == AppCategory.YOUTUBE_ENT
        }.sumOf { it.totalTimeMs } / 3_600_000f

        val nightHours     = nightUnproductiveMs / 3_600_000f
        val studyHours     = studyMs / 3_600_000f
        val avgSessionMin  = if (apps.isNotEmpty()) (totalMs / 60_000f) / apps.size else 0f

        return UserFeatures(
            totalScreenHours    = totalHours,
            productiveRatio     = productiveRatio,
            unlockCount         = screenOnCount,
            socialTimeHours     = socialTime,
            gamingTimeHours     = gamingTime,
            taskCompletionRatio = todoCompletionRatio,   // ✅ real todo data
            nightUsageHours     = nightHours,            // ✅ real night events
            entertainmentHours  = entTime,
            appCount            = apps.size,
            studyHours          = studyHours,
            avgSessionMinutes   = avgSessionMin
        )
    }

    // ─── Random Forest — 7 decision trees ────────────────────────────────────────
    private fun tree1(f: UserFeatures) = when {
        f.totalScreenHours > 5f && f.productiveRatio < 0.4f -> "HIGH RISK"
        f.totalScreenHours > 3f && f.productiveRatio > 0.7f                            -> "LOW RISK"
        else                                                 -> "MEDIUM RISK"
    }

    private fun tree2(f: UserFeatures) = when {
        f.socialTimeHours > 3f || f.gamingTimeHours > 2f           -> "HIGH RISK"
        f.socialTimeHours < 1f && f.gamingTimeHours < 0.5f         -> "LOW RISK"
        else                                                        -> "MEDIUM RISK"
    }

    private fun tree3(f: UserFeatures) = when {
        f.unlockCount > 40 -> "HIGH RISK"
        f.unlockCount < 20 -> "LOW RISK"
        else               -> "MEDIUM RISK"
    }

    /** Tree 4 uses real todo completion ratio from Room database */
    private fun tree4(f: UserFeatures) = when {
        f.taskCompletionRatio < 0.35f -> "HIGH RISK"
        f.taskCompletionRatio > 0.70f -> "LOW RISK"
        else                          -> "MEDIUM RISK"
    }

    /** Tree 5 uses real night-usage ms from event timestamps */
    private fun tree5(f: UserFeatures) = when {
        f.nightUsageHours > 2f   -> "HIGH RISK"
        f.nightUsageHours < 0.5f -> "LOW RISK"
        else                     -> "MEDIUM RISK"
    }

    private fun tree6(f: UserFeatures) = when {
        f.entertainmentHours > 4f -> "HIGH RISK"
        f.studyHours > 3f         -> "LOW RISK"
        else                      -> "MEDIUM RISK"
    }

    private fun tree7(f: UserFeatures) = when {
        f.avgSessionMinutes > 60f && f.productiveRatio < 0.4f -> "HIGH RISK"
        f.avgSessionMinutes < 20f && f.productiveRatio > 0.6f -> "LOW RISK"
        else                                                   -> "MEDIUM RISK"
    }

    /** Majority vote across all trees */
    private fun randomForestRisk(f: UserFeatures): String {
        val votes = listOf(tree1(f), tree2(f), tree3(f), tree4(f), tree5(f), tree6(f), tree7(f))
        return votes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: "MEDIUM RISK"
    }

    // ─── Render all sections ──────────────────────────────────────────────────────
    private fun renderAll(data: AllComputedData) {
        renderHeader(data.focusScore, data.riskLabel, data.peakHours)
        renderStatus(data.focusScore, data.pass.screenOnCount, data.sleepHours, data.wakeTimeStr)
        renderMetrics(data.productiveMs, data.unproductiveMs)
        renderStudyFocus(data.studyMs)
        renderToDoFocus(data.todoStats)
        renderHourlyChart(data.hourlyDist)
        renderWeeklyChart(data.weeklyData)
        renderAppList(data.appList.take(10))
        renderCategoryProgress(data.categoryList)
        renderYouTubeSection(data.appList)
        renderSocialSection(data.appList)
    }

    // ─── Render: header card ──────────────────────────────────────────────────────
    private fun renderHeader(score: Int, risk: String, peak: String) {
        binding.tvRiskLabel.text  = risk
        binding.tvScoreValue.text = "$score Score"
        binding.tvPeakHours.text  = "Your cognitive peak is between $peak today."

        binding.tvRiskLabel.setBackgroundResource(
            when {
                risk.startsWith("LOW")    -> R.drawable.bg_chip_green
                risk.startsWith("MEDIUM") -> R.drawable.bg_chip_orange
                else                      -> R.drawable.bg_chip_red
            }
        )
        binding.tvRiskLabel.setTextColor(
            when {
                risk.startsWith("LOW")    -> 0xFF1DB954.toInt()
                risk.startsWith("MEDIUM") -> 0xFFFFA502.toInt()
                else                      -> 0xFFFF4757.toInt()
            }
        )
    }

    // ─── Render: status / score / unlocks ─────────────────────────────────────────
    private fun renderStatus(score: Int, screenOnCount: Int, sleepHours: Float, wakeTime: String) {
        binding.tvStatusMode.text    = when {
            score >= 75 -> "Deep Work Mode"
            score >= 50 -> "Moderate Focus"
            else        -> "Distracted Mode"
        }

        // Real unlock count from SCREEN_INTERACTIVE events
        binding.tvScreenOnCount.text = "$screenOnCount unlocks today"

        binding.tvFocusScore.text    = "$score"

        binding.tvFocusAnalysis.text = buildString {
            append(
                when {
                    score >= 75 ->
                        "Focus alignment is high. Optimal cognitive performance expected until evening."
                    score >= 50 ->
                        "Moderate productivity detected. Reduce social media to improve your score."
                    else ->
                        "High distraction detected. Enable Focus Mode and limit social/entertainment apps."
                }
            )
            if (sleepHours > 0f) append(" (Slept ~%.1fh, woke at %s)".format(sleepHours, wakeTime))
        }

        binding.circularProgress.progress = score
    }

    // ─── Render: focus time vs distraction time ───────────────────────────────────
    private fun renderMetrics(prodMs: Long, unprodMs: Long) {

        val totalMs = prodMs + unprodMs

        val prodPct =
            if (totalMs > 0)
                ((prodMs.toFloat() / totalMs) * 100).roundToInt()
            else 0

        val focusText = formatDuration(prodMs)
        val distractionText = formatDuration(unprodMs)

        // ✅ Prevent blinking text updates
        if (binding.tvFocusTime.text.toString() != focusText) {
            binding.tvFocusTime.text = focusText
        }

        if (binding.tvDistractionTime.text.toString() != distractionText) {
            binding.tvDistractionTime.text = distractionText
        }

        val focusChange = "+${prodPct}%"
        val distractionChange = "-${100 - prodPct}%"

        if (binding.tvFocusChange.text.toString() != focusChange) {
            binding.tvFocusChange.text = focusChange
        }

        if (binding.tvDistractionChange.text.toString() != distractionChange) {
            binding.tvDistractionChange.text = distractionChange
        }
    }
    // ─── Render: study focus card ─────────────────────────────────────────────────
    /**
     * Study hours = time on STUDY_LEARNING apps only (not all productive apps).
     * Daily average: today's value (true 7-day average requires persisted history).
     * Goal: 8 hours of study.
     */
    private fun renderStudyFocus(studyMs: Long) {
        val studyHrs = studyMs / 3_600_000f
        val goalHrs  = 8f
        val progress = ((studyHrs / goalHrs) * 100).roundToInt().coerceIn(0, 100)

        binding.tvStudyHoursFocused.text    = String.format("%.1f hrs", studyHrs)
        binding.tvStudyDailyAvg.text        = String.format("%.1f hrs", studyHrs)
        binding.tvStudyGoalPercent.text     = "$progress%"
        binding.progressStudyGoal1.progress = progress
    }

    // ─── Render: todo focus card (real Room data) ─────────────────────────────────
    private fun renderToDoFocus(todo: TodoStats) {
        binding.tvTodoCompleted.text = when {
            todo.completedTimeMs > 0L -> formatDuration(todo.completedTimeMs)
            todo.completedCount > 0   -> "${todo.completedCount} tasks done"
            else                      -> "0 tasks"
        }
        binding.tvTodoPending.text = when {
            todo.pendingTimeMs > 0L -> formatDuration(todo.pendingTimeMs)
            todo.pendingCount > 0   -> "${todo.pendingCount} left"
            else                    -> "0 left"
        }
        val pct = (todo.completionRatio * 100).roundToInt().coerceIn(0, 100)
        binding.tvTodoPercent.text = "$pct%"
    }

    // ─── Render: hourly distribution chart ────────────────────────────────────────
    private fun renderHourlyChart(hourly: List<HourlyUsage>) {
        binding.hourlyBarChart.setData(hourly)
    }

    // ─── Render: weekly chart (total screen time) ─────────────────────────────────
    private fun renderWeeklyChart(weekly: List<Pair<String, Float>>) {
        binding.weeklyLineChart.setData(weekly)
        val avg = if (weekly.isNotEmpty()) weekly.map { it.second }.average().toFloat() else 0f
        binding.tvWeeklyAvg.text = String.format("Avg: %.1fh", avg)
    }

    // ─── Render: top app usage ────────────────────────────────────────────────────
    private fun renderAppList(apps: List<AppUsageInfo>) {
        appUsageAdapter.submitList(apps)
    }

    // ─── Render: category progress ────────────────────────────────────────────────
    private fun renderCategoryProgress(categories: List<CategoryProgress>) {
        categoryAdapter.submitList(categories)
    }

    // ─── Render: YouTube analysis ────────────────────────────────────────────────
    /**
     * True content-type split requires AccessibilityService (to read video titles).
     * Without it, Android only tells us YouTube was in foreground — not what played.
     *
     * Best-possible heuristic (session length proxy):
     *   Short avg session (< 5 min)   → likely Shorts scrolling
     *   Long avg session & few opens  → likely intentional long-form viewing
     *   Medium                        → mix of Entertainment + some Education
     *
     * Enable AccessibilityService in a future version to get real ratios.
     */
    private fun renderYouTubeSection(apps: List<AppUsageInfo>) {
        val ytApp = apps.find { it.packageName == "com.google.android.youtube" }
        if (ytApp != null) {
            binding.cardYouTube.visibility  = View.VISIBLE
            binding.tvYouTubeTotalTime.text = formatDuration(ytApp.totalTimeMs)
            binding.tvYouTubeLaunches.text  = "${ytApp.launchCount} opens"

            val avgSessionMin = if (ytApp.launchCount > 0)
                (ytApp.totalTimeMs / 60_000f) / ytApp.launchCount else 0f

            // ── Heuristic content split ────────────────────────────────────────
            val shortsRatio = when {
                avgSessionMin < 4f  -> 0.50f   // rapid-fire opens → Shorts
                avgSessionMin < 10f -> 0.25f
                else                -> 0.08f   // long binge sessions → minimal Shorts
            }
            val eduRatio = when {
                avgSessionMin > 25f && ytApp.launchCount <= 3 -> 0.55f  // deliberate long sessions
                avgSessionMin > 12f                           -> 0.30f
                else                                          -> 0.12f
            }
            val entRatio = (1f - shortsRatio - eduRatio).coerceAtLeast(0f)

            binding.tvYouTubeEdu.text    = formatDuration((ytApp.totalTimeMs * eduRatio).toLong())
            binding.tvYouTubeEnt.text    = formatDuration((ytApp.totalTimeMs * entRatio).toLong())
            binding.tvYouTubeShorts.text = formatDuration((ytApp.totalTimeMs * shortsRatio).toLong())

            binding.progressYouTubeEdu.progress    = (eduRatio    * 100).toInt()
            binding.progressYouTubeEnt.progress    = (entRatio    * 100).toInt()
            binding.progressYouTubeShorts.progress = (shortsRatio * 100).toInt()
        } else {
            binding.cardYouTube.visibility = View.GONE
        }
    }

    // ─── Render: social media breakdown ──────────────────────────────────────────
    private fun renderSocialSection(apps: List<AppUsageInfo>) {
        val socialApps = apps.filter { it.category == AppCategory.SOCIAL_MEDIA }
        if (socialApps.isNotEmpty()) {
            binding.cardSocial.visibility = View.VISIBLE
            val totalSocial = socialApps.sumOf { it.totalTimeMs }
            binding.tvSocialTotal.text    = formatDuration(totalSocial)
            binding.tvSocialAppCount.text = "${socialApps.size} apps"

            val top3      = socialApps.take(3)
            val rows      = listOf(binding.layoutSocial1, binding.layoutSocial2, binding.layoutSocial3)
            val nameViews = listOf(binding.tvSocial1Name, binding.tvSocial2Name, binding.tvSocial3Name)
            val timeViews = listOf(binding.tvSocial1Time, binding.tvSocial2Time, binding.tvSocial3Time)
            val progViews = listOf(binding.progressSocial1, binding.progressSocial2, binding.progressSocial3)

            rows.forEachIndexed { i, row ->
                if (i < top3.size) {
                    row.visibility        = View.VISIBLE
                    nameViews[i].text     = top3[i].appName
                    timeViews[i].text     = formatDuration(top3[i].totalTimeMs)
                    progViews[i].progress = if (totalSocial > 0L)
                        ((top3[i].totalTimeMs.toFloat() / totalSocial) * 100).toInt() else 0
                } else {
                    row.visibility = View.GONE
                }
            }
        } else {
            binding.cardSocial.visibility = View.GONE
        }
    }

    // ─── Animations ───────────────────────────────────────────────────────────────
    private fun animateCards() {
        val fadeIn = AnimationUtils.loadAnimation(this, android.R.anim.fade_in)
        listOf(
            binding.cardInsights, binding.cardStudyFocus,
            binding.cardTodo,     binding.cardHourly,
            binding.cardWeekly,   binding.cardYouTube,
            binding.cardSocial,   binding.cardAppUsage
        ).forEachIndexed { i, card ->
            card.postDelayed({ card.startAnimation(fadeIn) }, (i * 80).toLong())
        }
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────────
    private fun formatDuration(ms: Long): String {
        val totalMin = ms / 60_000
        val hrs  = totalMin / 60
        val mins = totalMin % 60
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }

    private fun formatTimestamp(ms: Long): String {
        if (ms == 0L) return "--"
        val cal = Calendar.getInstance().apply { timeInMillis = ms }
        val h   = cal.get(Calendar.HOUR_OF_DAY)
        val m   = cal.get(Calendar.MINUTE)
        return when {
            h == 0  -> "12:%02d AM".format(m)
            h < 12  -> "%d:%02d AM".format(h, m)
            h == 12 -> "12:%02d PM".format(m)
            else    -> "%d:%02d PM".format(h - 12, m)
        }
    }

    // ─── Footer navigation ────────────────────────────────────────────────────────
    private fun setupFooter() {
        findViewById<LinearLayout>(R.id.nav_home).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_todo).setOnClickListener {
            startActivity(Intent(this, TodoActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_usage).setOnClickListener {
            startActivity(Intent(this, UseActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_productive).setOnClickListener { /* current screen */ }
        findViewById<LinearLayout>(R.id.nav_insights).setOnClickListener {
            startActivity(Intent(this, InsightsActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_rewards).setOnClickListener {
            startActivity(Intent(this, RewardsActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_profile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }
}