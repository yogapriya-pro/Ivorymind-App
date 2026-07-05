package com.example.parentmode.productive

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.example.parentmode.ProductiveActivity.HourlyUsage

class HourlyBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var data: List<HourlyUsage> = emptyList()

    private val prodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A6BFF")
    }

    private val unprodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#03A9F4")
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A0ABBE")
        textSize = 20f
        textAlign = Paint.Align.CENTER
    }

    private val currentHourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A6BFF")
        alpha = 40
    }

    private val cornerRadius = 6f

    fun setData(hourlyUsage: List<HourlyUsage>) {
        data = hourlyUsage
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return

        val paddingBottom = 28f
        val chartHeight = height - paddingBottom
        val barWidth = width.toFloat() / data.size
        val maxMinutes = data.maxOf { it.productiveMin + it.unproductiveMin }.coerceAtLeast(1)
        val currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

        data.forEachIndexed { i, usage ->
            val x = i * barWidth
            val totalMin = usage.productiveMin + usage.unproductiveMin

            // Highlight current hour column
            if (usage.hour == currentHour) {
                canvas.drawRect(x, 0f, x + barWidth, chartHeight, currentHourPaint)
            }

            if (totalMin > 0) {
                val totalBarH = (totalMin.toFloat() / maxMinutes) * chartHeight * 0.9f
                val prodH = if (totalMin > 0) (usage.productiveMin.toFloat() / totalMin) * totalBarH else 0f
                val unprodH = totalBarH - prodH

                val barL = x + barWidth * 0.15f
                val barR = x + barWidth * 0.85f
                val bottom = chartHeight

                // Unproductive (bottom)
                if (unprodH > 0) {
                    val rect = RectF(barL, bottom - unprodH, barR, bottom)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, unprodPaint)
                }
                // Productive (top)
                if (prodH > 0) {
                    val rect = RectF(barL, bottom - unprodH - prodH, barR, bottom - unprodH)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, prodPaint)
                }
            }

            // Hour label every 4 hours
            if (usage.hour % 4 == 0) {
                val label = when (usage.hour) {
                    0 -> "12a"
                    12 -> "12p"
                    else -> if (usage.hour < 12) "${usage.hour}a" else "${usage.hour - 12}p"
                }
                canvas.drawText(label, x + barWidth / 2f, height.toFloat(), labelPaint)
            }
        }
    }
}