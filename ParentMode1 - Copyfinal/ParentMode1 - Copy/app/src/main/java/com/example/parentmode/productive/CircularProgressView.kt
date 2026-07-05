package com.example.parentmode.productive

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class CircularProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var progress: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.parseColor("#E8EEF7")
        strokeCap = Paint.Cap.ROUND
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F1B2D")
        textSize = 28f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val oval = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - trackPaint.strokeWidth

        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // Track
        canvas.drawCircle(cx, cy, radius, trackPaint)

        // Progress arc with gradient
        val colors = when {
            progress >= 70 -> intArrayOf(Color.parseColor("#1DB954"), Color.parseColor("#1A6BFF"))
            progress >= 40 -> intArrayOf(Color.parseColor("#FFA502"), Color.parseColor("#FF6B35"))
            else           -> intArrayOf(Color.parseColor("#FF4757"), Color.parseColor("#FF6B81"))
        }
        val shader = SweepGradient(cx, cy, colors, null)
        progressPaint.shader = shader

        val sweepAngle = (progress / 100f) * 360f
        canvas.drawArc(oval, -90f, sweepAngle, false, progressPaint)
    }
}