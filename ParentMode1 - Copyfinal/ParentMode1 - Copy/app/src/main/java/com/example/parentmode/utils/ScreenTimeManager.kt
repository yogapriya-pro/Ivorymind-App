package com.example.parentmode.utils

import android.content.Context
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.utils.UsageUtil

object ScreenTimeManager {

    data class ScreenTimeResult(
        val totalMinutes: Int,
        val hours: Int,
        val minutes: Int
    )

    fun getTodayScreenTime(context: Context): ScreenTimeResult {

        val statsMap = UsageUtil(context)
            .Usage()
            .loadGeneralAppEvents(DateTimeHelpers.getMinutesFromBeginningOfDay())

        val totalMs = statsMap.values.sumOf { it.totalTimeSpent }

        val totalMinutes = (totalMs / 60000).toInt()

        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60

        return ScreenTimeResult(
            totalMinutes = totalMinutes,
            hours = hours,
            minutes = minutes
        )
    }
}