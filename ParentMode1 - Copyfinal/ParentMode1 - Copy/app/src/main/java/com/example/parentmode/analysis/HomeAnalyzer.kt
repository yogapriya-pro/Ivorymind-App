package com.example.parentmode.analysis

import android.content.Context
import kotlin.math.roundToInt

object HomeAnalyzer {

    fun formatTime(ms: Long): String {

        val h = ms / (1000 * 60 * 60)
        val m = (ms / (1000 * 60)) % 60

        return "${h}h ${m}m"

    }

    fun calculateScore(time: Long): Int {

        val hours = time / (1000 * 60 * 60).toFloat()

        val score = (hours / 24f) * 100

        return score.roundToInt()

    }

    fun compareUsage(today: Long, yesterday: Long): Int {

        if (yesterday == 0L) return 0

        val diff = ((today - yesterday) / yesterday.toFloat()) * 100

        return diff.roundToInt()

    }

    fun calculateFocusStreak(context: Context): Int {

        return 5

    }

}