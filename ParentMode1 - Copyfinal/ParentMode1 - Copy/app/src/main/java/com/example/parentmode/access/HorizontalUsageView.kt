package com.example.parentmode.access

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Toast

class HorizontalUsageView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var ranges: List<UsageRange> = emptyList()

    // Base timeline
    private val basePaint = Paint().apply {
        color = Color.parseColor("#E0E0E0")
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    // Productive (Green)
    private val productivePaint = Paint().apply {
        color = Color.parseColor("#4CAF50")
        strokeWidth = 18f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    // Neutral (Yellow)
    private val neutralPaint = Paint().apply {
        color = Color.parseColor("#FFC107")
        strokeWidth = 18f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    // Unproductive (Red)
    private val unproductivePaint = Paint().apply {
        color = Color.parseColor("#F44336")
        strokeWidth = 18f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    fun setRanges(data: List<UsageRange>) {
        ranges = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val centerY = height / 2f

        // base line
        canvas.drawLine(0f, centerY, w, centerY, basePaint)

        for (range in ranges) {

            val startX = (range.startMin / 1440f) * w
            val endX = (range.endMin / 1440f) * w

            val paint = when (range.type) {
                "PRODUCTIVE" -> productivePaint
                "NEUTRAL" -> neutralPaint
                "UNPRODUCTIVE" -> unproductivePaint
                else -> basePaint
            }

            canvas.drawLine(startX, centerY, endX, centerY, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {

        if (event.action == MotionEvent.ACTION_DOWN) {

            val x = event.x
            val w = width.toFloat()

            for (range in ranges) {

                val startX = (range.startMin / 1440f) * w
                val endX = (range.endMin / 1440f) * w

                if (x in startX..endX) {

                    Toast.makeText(
                        context,
                        "${formatMin(range.startMin)} → ${formatMin(range.endMin)}",
                        Toast.LENGTH_SHORT
                    ).show()

                    return true
                }
            }
        }

        return true
    }

    private fun formatMin(min: Int): String {
        val hour = min / 60
        val minute = min % 60

        val amPm = if (hour >= 12) "PM" else "AM"
        val displayHour = if (hour % 12 == 0) 12 else hour % 12

        return String.format("%02d:%02d %s", displayHour, minute, amPm)
    }
}