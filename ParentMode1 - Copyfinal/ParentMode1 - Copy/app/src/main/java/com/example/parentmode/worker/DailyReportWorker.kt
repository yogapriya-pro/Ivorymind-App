package com.example.parentmode.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.parentmode.manager.DailyReportManager
import com.example.parentmode.util.SessionPrefs

class DailyReportWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val prefs     = SessionPrefs(context)
        val studentId = prefs.getStudentId() ?: return Result.failure()
        val parentId  = prefs.getParentId()  ?: return Result.failure()

        return try {
            val manager = DailyReportManager(context)
            manager.generateAndSendReport(studentId, parentId)
            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }
}