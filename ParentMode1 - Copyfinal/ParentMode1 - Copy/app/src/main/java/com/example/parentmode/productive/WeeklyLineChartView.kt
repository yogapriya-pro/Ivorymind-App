package com.example.parentmode.productive

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class WeeklyLineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var data: List<Pair<String, Float>> = emptyList()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A6BFF")
        strokeWidth = 5f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A6BFF")
        style = Paint.Style.FILL
    }

    private val dotOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A0ABBE")
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F1B2D")
        textSize = 20f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F0F2F5")
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    fun setData(weeklyData: List<Pair<String, Float>>) {
        data = weeklyData
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.size < 2) return

        val paddingBottom = 32f
        val paddingTop = 16f
        val paddingH = 32f
        val chartH = height - paddingBottom - paddingTop
        val chartW = width - paddingH * 2
        val maxVal = data.maxOf { it.second }.coerceAtLeast(1f)
        val step = chartW / (data.size - 1)

        // Grid lines
        for (i in 0..3) {
            val y = paddingTop + chartH * (i / 3f)
            canvas.drawLine(paddingH, y, width - paddingH, y, gridPaint)
        }

        // Compute points
        val points = data.mapIndexed { i, (_, v) ->
            val x = paddingH + i * step
            val y = paddingTop + chartH * (1f - v / maxVal)
            PointF(x, y)
        }

        // Fill gradient
        val path = Path()
        path.moveTo(points.first().x, paddingTop + chartH)
        points.forEach { path.lineTo(it.x, it.y) }
        path.lineTo(points.last().x, paddingTop + chartH)
        path.close()

        val gradient = LinearGradient(
            0f, paddingTop, 0f, paddingTop + chartH,
            Color.parseColor("#331A6BFF"), Color.parseColor("#001A6BFF"),
            Shader.TileMode.CLAMP
        )
        fillPaint.shader = gradient
        canvas.drawPath(path, fillPaint)

        // Line
        val linePath = Path()
        linePath.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val cp1x = (points[i - 1].x + points[i].x) / 2f
            linePath.cubicTo(cp1x, points[i - 1].y, cp1x, points[i].y, points[i].x, points[i].y)
        }
        canvas.drawPath(linePath, linePaint)

        // Dots and labels
        points.forEachIndexed { i, pt ->
            canvas.drawCircle(pt.x, pt.y, 9f, dotOutlinePaint)
            canvas.drawCircle(pt.x, pt.y, 6f, dotPaint)
            canvas.drawText(data[i].first, pt.x, height.toFloat(), labelPaint)
            if (data[i].second > 0f) {
                canvas.drawText(
                    String.format("%.1f", data[i].second),
                    pt.x, pt.y - 14f, valuePaint
                )
            }
        }
    }
}