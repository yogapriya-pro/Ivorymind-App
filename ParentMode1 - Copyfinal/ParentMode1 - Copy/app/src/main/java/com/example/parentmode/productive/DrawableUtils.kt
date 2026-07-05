package com.example.parentmode.productive

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape

/**
 * Programmatic replacements for all custom drawable XML files.
 *
 *  ┌─────────────────────────────────────────────────────────┐
 *  │  Replaces:                                              │
 *  │   res/drawable/bg_chip_green.xml   → chipDrawable(…)   │
 *  │   res/drawable/bg_chip_orange.xml  → chipDrawable(…)   │
 *  │   res/drawable/bg_chip_red.xml     → chipDrawable(…)   │
 *  │   res/drawable/ic_dot_green.xml    → dotDrawable(…)    │
 *  │   res/drawable/ic_dot_red.xml      → dotDrawable(…)    │
 *  └─────────────────────────────────────────────────────────┘
 *
 * Usage:
 *   view.background = DrawableUtils.chipGreen()
 *   imageView.setImageDrawable(DrawableUtils.dotGreen())
 */
object DrawableUtils {

    // ── Chip backgrounds (rounded rectangle + border) ────────────────────────

    /** bg_chip_green  – #E8FBF0 fill, #1DB954 border */
    fun chipGreen(): GradientDrawable = chip(
        fillColor   = Color.parseColor("#E8FBF0"),
        strokeColor = Color.parseColor("#1DB954")
    )

    /** bg_chip_orange – #FFF4E5 fill, #FFA502 border */
    fun chipOrange(): GradientDrawable = chip(
        fillColor   = Color.parseColor("#FFF4E5"),
        strokeColor = Color.parseColor("#FFA502")
    )

    /** bg_chip_red    – #FFF0F2 fill, #FF4757 border */
    fun chipRed(): GradientDrawable = chip(
        fillColor   = Color.parseColor("#FFF0F2"),
        strokeColor = Color.parseColor("#FF4757")
    )

    /**
     * Returns a chip drawable that matches the risk level string directly.
     * Convenience wrapper used in renderHeader().
     */
    fun chipForRisk(risk: String): GradientDrawable = when {
        risk.startsWith("LOW")    -> chipGreen()
        risk.startsWith("MEDIUM") -> chipOrange()
        else                      -> chipRed()
    }

    private fun chip(fillColor: Int, strokeColor: Int, radiusDp: Float = 20f): GradientDrawable =
        GradientDrawable().apply {
            shape        = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadius = radiusDp * 2   // px — assumes ~2 dp/px; fine for drawables used on text views
            setStroke(2, strokeColor)
        }

    // ── Dot indicators (filled oval) ─────────────────────────────────────────

    /** ic_dot_green – solid #1DB954 circle */
    fun dotGreen(): ShapeDrawable = dot(Color.parseColor("#1DB954"))

    /** ic_dot_red   – solid #FF4757 circle */
    fun dotRed(): ShapeDrawable = dot(Color.parseColor("#FF4757"))

    /** Returns the correct dot for a productive / unproductive flag. */
    fun dotForCategory(isProductive: Boolean): ShapeDrawable =
        if (isProductive) dotGreen() else dotRed()

    private fun dot(color: Int): ShapeDrawable =
        ShapeDrawable(OvalShape()).apply { paint.color = color }
}