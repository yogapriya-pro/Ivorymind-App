package com.example.parentmode

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * NightCircleView
 * Draws a circular arc progress ring (like the night usage card in the Insights screen).
 * Call setProgress(0-100) to update.
 */
class NightCircleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private var progress: Int = 28   // default 28%

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.parseColor("#DBEAFE")  // light blue track
        strokeCap = Paint.Cap.ROUND
    }

    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        shader = null  // set in onDraw after size is known
        strokeCap = Paint.Cap.ROUND
    }

    private val oval = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx     = width  / 2f
        val cy     = height / 2f
        val radius = (minOf(width, height) / 2f) - 10f

        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // gradient for the arc
        fgPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#60A5FA")),
            floatArrayOf(0f, 1f)
        )

        // Background full circle
        canvas.drawArc(oval, -90f, 360f, false, bgPaint)

        // Progress arc
        val sweep = (progress / 100f) * 360f
        canvas.drawArc(oval, -90f, sweep, false, fgPaint)
    }

    fun setProgress(value: Int) {
        progress = value.coerceIn(0, 100)
        invalidate()
    }
}