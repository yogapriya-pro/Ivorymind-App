package com.example.parentmode.repository

import android.content.Context
import com.example.parentmode.data.AppDatabase
import com.example.parentmode.data.AppLimitEntity
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.data.DailyReportEntity
import com.example.parentmode.data.ParentChildEntity

class ParentRepository(context: Context) {

    private val db         = AppDatabase.getInstance(context)
    private val pairingDao = db.parentChildDao()
    private val usageDao   = db.appUsageDao()
    private val limitDao   = db.appLimitDao()
    private val reportDao  = db.dailyReportDao()

    // ── Pairing ──────────────────────────────────────────────
    suspend fun insertPair(entity: ParentChildEntity) =
        pairingDao.insertPair(entity)

    suspend fun getPairByCode(code: String): ParentChildEntity? =
        pairingDao.getPairByCode(code)

    suspend fun getChildren(parentId: String): List<ParentChildEntity> =
        pairingDao.getChildren(parentId)

    // ── Usage ────────────────────────────────────────────────
    suspend fun saveUsage(entity: AppUsageEntity) =
        usageDao.insertOrUpdate(entity)

    suspend fun clearUsageForDate(studentId: String, date: String) =
        usageDao.clearUsageForDate(studentId, date)

    suspend fun getUsageForDate(studentId: String, date: String): List<AppUsageEntity> =
        usageDao.getUsageForDate(studentId, date)

    suspend fun getUsageRange(studentId: String, from: String, to: String): List<AppUsageEntity> =
        usageDao.getUsageRange(studentId, from, to)

    suspend fun getTotalUsageForDate(studentId: String, date: String): Long =
        usageDao.getTotalUsageForDate(studentId, date) ?: 0L

    suspend fun purgeOldRecords(cutoffDate: String) =
        usageDao.deleteOlderThan(cutoffDate)

    // ── Limits ───────────────────────────────────────────────
    suspend fun setLimit(entity: AppLimitEntity) =
        limitDao.setLimit(entity)

    suspend fun getLimitsForStudent(studentId: String): List<AppLimitEntity> =
        limitDao.getLimitsForStudent(studentId)

    suspend fun getLimitForApp(studentId: String, pkg: String): AppLimitEntity? =
        limitDao.getLimitForApp(studentId, pkg)

    suspend fun removeLimit(studentId: String, pkg: String) =
        limitDao.removeLimit(studentId, pkg)

    // ── Daily Reports ────────────────────────────────────────
    suspend fun insertDailyReport(report: DailyReportEntity) =
        reportDao.insertReport(report)

    suspend fun getReportsForParent(parentId: String): List<DailyReportEntity> =
        reportDao.getReportsForParent(parentId)

    suspend fun getReportForDate(studentId: String, date: String): DailyReportEntity? =
        reportDao.getReportForDate(studentId, date)
}