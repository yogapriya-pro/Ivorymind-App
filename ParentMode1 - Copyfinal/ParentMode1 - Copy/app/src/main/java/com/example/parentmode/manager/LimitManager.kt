package com.example.parentmode.manager

import android.content.Context
import com.example.parentmode.data.AppLimitEntity
import com.example.parentmode.repository.ParentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LimitManager(context: Context) {

    private val repository = ParentRepository(context)

    companion object {
        const val TOTAL_SCREEN_TIME_KEY = "*"
    }

    suspend fun setAppLimit(
        studentId: String,
        packageName: String,
        dailyLimitMinutes: Int
    ) = withContext(Dispatchers.IO) {
        repository.setLimit(
            AppLimitEntity(
                studentId = studentId,
                packageName = packageName,
                dailyLimitMillis = dailyLimitMinutes * 60 * 1000L,
                isBlocked = dailyLimitMinutes == 0
            )
        )
    }

    suspend fun blockApp(
        studentId: String,
        packageName: String
    ) = withContext(Dispatchers.IO) {
        repository.setLimit(
            AppLimitEntity(
                studentId = studentId,
                packageName = packageName,
                dailyLimitMillis = 0L,
                isBlocked = true
            )
        )
    }

    suspend fun removeLimit(
        studentId: String,
        packageName: String
    ) = withContext(Dispatchers.IO) {
        repository.removeLimit(studentId, packageName)
    }

    suspend fun isAppBlocked(
        studentId: String,
        packageName: String
    ): Boolean = withContext(Dispatchers.IO) {
        repository.getLimitForApp(studentId, packageName)?.isBlocked ?: false
    }

    suspend fun hasExceededLimit(
        studentId: String,
        packageName: String,
        usedMillis: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val limit = repository.getLimitForApp(studentId, packageName)
            ?: return@withContext false
        if (limit.isBlocked) return@withContext true
        usedMillis >= limit.dailyLimitMillis
    }

    suspend fun getAllLimits(studentId: String): List<AppLimitEntity> =
        withContext(Dispatchers.IO) {
            repository.getLimitsForStudent(studentId)
        }
}
