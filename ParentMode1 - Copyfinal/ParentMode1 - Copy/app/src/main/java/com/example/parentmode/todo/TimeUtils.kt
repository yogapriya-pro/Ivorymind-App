package com.example.parentmode.todo

import java.text.SimpleDateFormat
import java.util.*

object TimeUtils {

    fun format(time: Long?): String {
        if (time == null) return "Running"
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(time))
    }

    fun duration(start: Long, end: Long?): String {
        if (end == null) return "Ongoing"
        val diff = end - start
        val mins = diff / (1000 * 60)
        return "$mins mins"
    }
}