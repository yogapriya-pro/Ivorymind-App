package com.example.parentmode.firebase

import android.content.Context
import com.example.parentmode.data.AppLimitEntity
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.manager.UsageManager
import com.example.parentmode.repository.ParentRepository
import com.example.parentmode.util.SessionPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class SyncManager(private val context: Context) {

    private val firestore    = FirestoreManager()
    private val usageManager = UsageManager(context)
    private val repository   = ParentRepository(context)
    private val prefs        = SessionPrefs(context)
    private val dateFormat   = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // Called on student device — upload usage to cloud
    suspend fun syncUsageToCloud(studentId: String) =
        withContext(Dispatchers.IO) {
            usageManager.collectAndSaveUsage(studentId)
            val usageList = usageManager.getUsageForToday(studentId)
            firestore.uploadUsageData(studentId, usageList)
        }

    // Called on parent device — download student usage from cloud
    suspend fun fetchStudentUsage(studentId: String): List<AppUsageEntity> =
        withContext(Dispatchers.IO) {
            val today = dateFormat.format(Date())
            val rawList = firestore.getStudentUsageForDate(studentId, today)

            rawList.map { data ->
                AppUsageEntity(
                    studentId       = data["studentId"] as? String ?: studentId,
                    packageName     = data["packageName"] as? String ?: "",
                    appName         = data["appName"] as? String ?: "",
                    usageTimeMillis = data["usageTimeMillis"] as? Long ?: 0L,
                    date            = today
                )
            }.sortedByDescending { it.usageTimeMillis }
        }

    // Called on student device — fetch limits set by parent
    suspend fun fetchAndApplyLimits(studentId: String) =
        withContext(Dispatchers.IO) {
            val rawLimits = firestore.getLimitsForStudent(studentId)
            rawLimits.forEach { data ->
                val pkg     = data["packageName"] as? String ?: return@forEach
                val minutes = (data["dailyLimitMinutes"] as? Long)?.toInt() ?: 60
                val blocked = data["isBlocked"] as? Boolean ?: false

                repository.setLimit(
                    AppLimitEntity(
                        studentId        = studentId,
                        packageName      = pkg,
                        dailyLimitMillis = minutes * 60 * 1000L,
                        isBlocked        = blocked
                    )
                )
            }
        }

    // Called on parent device — push limit to cloud
    suspend fun pushLimitToCloud(
        studentId: String,
        packageName: String,
        minutes: Int,
        isBlocked: Boolean
    ) = withContext(Dispatchers.IO) {
        firestore.setAppLimit(studentId, packageName, minutes, isBlocked)
    }
}