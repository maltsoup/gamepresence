package com.gamepresence

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView

/** Small styling helpers so the UI can stay programmatic (no appcompat). */
object Ui {

    const val BG = 0xFF0D0D0F.toInt()
    const val SURFACE = 0xFF161618.toInt()
    const val ELEVATED = 0xFF1E2024.toInt()
    const val BORDER = 0xFF2A2D33.toInt()
    const val TEXT = 0xFFE8E9EA.toInt()
    const val DIM = 0xFF8B8F96.toInt()
    const val MUTED = 0xFF5C6169.toInt()
    const val ACCENT = 0xFF00C2FF.toInt()
    const val GREEN = 0xFF00E676.toInt()
    const val RED = 0xFFF23F42.toInt()
    const val AMBER = 0xFFF0B429.toInt()

    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    fun rounded(context: Context, fill: Int, radiusDp: Float, strokeDp: Float = 0f, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = dp(context, radiusDp).toFloat()
            if (strokeDp > 0f) setStroke(dp(context, strokeDp), stroke)
        }

    fun text(
        context: Context,
        value: CharSequence,
        sizeSp: Float = 14f,
        color: Int = TEXT,
        bold: Boolean = false,
        mono: Boolean = false,
    ): TextView = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        if (mono) typeface = android.graphics.Typeface.MONOSPACE
        setLineSpacing(0f, 1.25f)
        includeFontPadding = false
    }

    fun card(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(context, SURFACE, 10f, 1f, BORDER)
        setPadding(dp(context, 16f), dp(context, 14f), dp(context, 16f), dp(context, 14f))
    }

    fun button(context: Context, label: String, filled: Boolean = true, tint: Int = ACCENT): TextView =
        text(context, label, 14f, if (filled) Color.BLACK else tint, bold = true).apply {
            gravity = android.view.Gravity.CENTER
            background = if (filled) rounded(context, tint, 8f) else rounded(context, ELEVATED, 8f, 1f, BORDER)
            val p = dp(context, 14f)
            setPadding(p, dp(context, 10f), p, dp(context, 10f))
            isClickable = true
            isFocusable = true
        }

    fun spacer(context: Context, heightDp: Float): android.view.View =
        android.view.View(context).apply {
            layoutParams = LinearLayout.LayoutParams(1, dp(context, heightDp))
        }

    fun dot(context: Context, color: Int, sizeDp: Float = 8f): android.view.View =
        android.view.View(context).apply {
            background = rounded(context, color, sizeDp)
            layoutParams = LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp))
        }

    fun lp(
        width: Int = LinearLayout.LayoutParams.MATCH_PARENT,
        height: Int = LinearLayout.LayoutParams.WRAP_CONTENT,
        weight: Float = 0f,
        topMarginDp: Float = 0f,
        context: Context? = null,
    ): LinearLayout.LayoutParams = LinearLayout.LayoutParams(width, height, weight).apply {
        if (context != null && topMarginDp > 0f) topMargin = dp(context, topMarginDp)
    }
}
