package com.example.parentmode.util

/**
 * Shared time-formatting helpers.
 * Both student and parent use this so displayed strings always match.
 */

/** Converts milliseconds to a human-readable "Xh Ym" string. */
fun formatMillis(ms: Long): String {
    val totalMin = (ms / 60_000L).toInt()
    val h = totalMin / 60
    val min = totalMin % 60
    return when {
        h > 0 && min > 0 -> "${h}h ${min}m"
        h > 0 -> "${h}h"
        else -> "${min}m"
    }
}

/** Converts minutes to a human-readable "Xh Ym" string. */
fun formatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        else  -> "${m}m"
    }
}