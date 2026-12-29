package com.mycycle.app

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat

val Int.dpValue: Int get() = this

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.col(res: Int): Int = ContextCompat.getColor(this, res)

/** 문자열 리소스 읽기 도우미 */
fun Context.str(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) getString(id) else getString(id, *args)

/** "N일" 값(언어별 단·복수형 반영) */
fun Context.daysValue(days: Int): String =
    resources.getQuantityString(R.plurals.days_value, days, days)

fun Context.isNight(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun Context.rounded(
    fill: Int,
    radiusDp: Float,
    strokeWidthDp: Float = 0f,
    strokeColor: Int = 0,
    dashDp: Float? = null,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = dp(radiusDp).toFloat()
    setColor(fill)
    if (strokeWidthDp > 0f) {
        setStroke(dp(strokeWidthDp), strokeColor, dashDp?.let { dp(it).toFloat() } ?: 0f, dashDp?.let { dp(it).toFloat() } ?: 0f)
    }
}

fun Context.circleDrawable(fill: Int, strokeWidthDp: Float = 0f, strokeColor: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (strokeWidthDp > 0f) setStroke(dp(strokeWidthDp), strokeColor)
    }

fun Context.rippleBg(
    fill: Int,
    radiusDp: Float,
    rippleColor: Int = col(R.color.ripple),
    strokeWidthDp: Float = 0f,
    strokeColor: Int = 0,
): RippleDrawable {
    val mask = rounded(0xFFFFFFFF.toInt(), radiusDp)
    return RippleDrawable(ColorStateList.valueOf(rippleColor), rounded(fill, radiusDp, strokeWidthDp, strokeColor), mask)
}

fun Context.boldTypeface(): Typeface = Typeface.create("sans-serif", Typeface.BOLD)

fun Context.mediumTypeface(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun Context.regularTypeface(): Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

fun Context.styledText(
    text: String,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
    medium: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    typeface = when {
        bold -> boldTypeface()
        medium -> mediumTypeface()
        else -> regularTypeface()
    }
    includeFontPadding = false
    letterSpacing = -0.02f
}

fun TextView.style(sizeSp: Float, color: Int, bold: Boolean = false, medium: Boolean = false): TextView {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    typeface = when {
        bold -> context.boldTypeface()
        medium -> context.mediumTypeface()
        else -> context.regularTypeface()
    }
    return this
}

/** 깔끔한 카드형 둥근 흰 카드. */
fun Context.cardBackground(radiusDp: Float = 22f, stroke: Boolean = true): GradientDrawable =
    rounded(
        col(R.color.card),
        radiusDp,
        if (stroke) 1f else 0f,
        if (stroke) col(R.color.card_stroke) else 0,
    )

fun Context.matchWrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

fun View.setMargins(left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) {
    val lp = layoutParams
    if (lp is LinearLayout.LayoutParams) {
        lp.setMargins(left, top, right, bottom)
        layoutParams = lp
    } else if (lp is android.widget.FrameLayout.LayoutParams) {
        lp.setMargins(left, top, right, bottom)
        layoutParams = lp
    }
}

fun Context.roundedButton(
    text: String,
    textColor: Int,
    bg: Int,
    strokeColor: Int = 0,
    tag: String? = null,
    heightDp: Float = 40f,
    radiusDp: Float = 14f,
    sizeSp: Float = 14f,
): TextView = TextView(this).apply {
    this.text = text
    gravity = Gravity.CENTER
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(textColor)
    typeface = boldTypeface()
    includeFontPadding = false
    isClickable = true
    isFocusable = true
    background = rippleBg(bg, radiusDp, strokeWidthDp = if (strokeColor != 0) 1.2f else 0f, strokeColor = strokeColor)
    if (tag != null) this.tag = tag
    minimumHeight = dp(heightDp)
    setPadding(dp(14f), 0, dp(14f), 0)
}
