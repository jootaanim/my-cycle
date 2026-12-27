package com.mycycle.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * 주기 원형 도넛 게이지.
 * - 연한 트랙 위에 생리일(로즈)과 가임기·배란(민트) 구간을 그리고,
 * - 오늘 위치에 흰 바탕 + 로즈 링 마커를 찍는다.
 */
class DonutGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var prediction: CyclePrediction? = null

    private val strokeWidthPx = context.dp(18f).toFloat()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = strokeWidthPx
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dp(3.2f).toFloat()
    }
    private val oval = RectF()

    fun bind(p: CyclePrediction?) {
        prediction = p
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f
        val radius = (minOf(w, h) - strokeWidthPx) / 2f - context.dp(4f)
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // 트랙(전체 원)
        arcPaint.color = context.col(R.color.rose_track)
        canvas.drawArc(oval, -90f, 360f, false, arcPaint)

        val p = prediction ?: return
        val cycle = p.effectiveCycle.coerceAtLeast(1).toFloat()

        // 생리일 구간(12시 방향에서 시계 방향)
        val periodSweep = 360f * (p.effectivePeriod.coerceAtMost(p.effectiveCycle)) / cycle
        arcPaint.color = context.col(R.color.rose)
        canvas.drawArc(oval, -90f, periodSweep, false, arcPaint)

        // 가임기·배란 구간 (생리일과 겹치지 않게, 겹치면 배란일 쪽을 우선)
        val fStart = java.time.temporal.ChronoUnit.DAYS.between(p.anchorStart, p.fertileStart).toInt()
        val fEnd = java.time.temporal.ChronoUnit.DAYS.between(p.anchorStart, p.fertileEnd).toInt()
        val startDay = fStart.coerceAtLeast(p.effectivePeriod)
        if (fEnd >= startDay) {
            val startAngle = -90f + 360f * startDay / cycle
            val sweep = 360f * (fEnd - startDay + 1) / cycle
            arcPaint.color = context.col(R.color.mint)
            canvas.drawArc(oval, startAngle, sweep, false, arcPaint)
        }

        // 오늘 마커
        val dayIndex = p.cycleDayIndex.coerceIn(0, p.effectiveCycle - 1)
        val fraction = (dayIndex + 0.5f) / cycle
        val angle = Math.toRadians((-90f + 360f * fraction).toDouble())
        val mx = cx + radius * cos(angle).toFloat()
        val my = cy + radius * sin(angle).toFloat()
        val markerR = strokeWidthPx * 0.92f
        fillPaint.color = context.col(R.color.card)
        canvas.drawCircle(mx, my, markerR, fillPaint)
        ringPaint.color = context.col(R.color.rose_deep)
        canvas.drawCircle(mx, my, markerR, ringPaint)
    }
}
