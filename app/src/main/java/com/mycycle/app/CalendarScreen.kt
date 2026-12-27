package com.mycycle.app

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.YearMonth

internal fun MainActivity.buildCalendarScreen(): View {
    val today = Clock.today()
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "calendar_screen"
    }

    // 헤더
    col.addView(
        styledText(getString(R.string.tab_calendar), 24f, col(R.color.text_primary), bold = true).apply {
            tag = "calendar_title"
            setPadding(dp(20f), dp(16f), dp(20f), dp(2f))
        }
    )
    col.addView(
        styledText(getString(R.string.cal_subtitle), 13f, col(R.color.text_secondary)).apply {
            setPadding(dp(20f), dp(2f), dp(20f), dp(4f))
        }
    )

    // 월 이동 행
    val nav = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(20f), dp(8f), dp(16f), dp(8f))
    }
    nav.addView(
        styledText(monthTitle(calMonth), 18f, col(R.color.text_primary), bold = true).apply {
            tag = "cal_month_title"
        },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    val todayBtn = roundedButton(
        text = getString(R.string.today),
        textColor = col(R.color.text_primary),
        bg = col(R.color.card),
        strokeColor = col(R.color.card_stroke),
        tag = "btn_cal_today",
        heightDp = 34f,
        radiusDp = 14f,
        sizeSp = 13f,
    ).apply {
        setOnClickListener {
            val t = Clock.today()
            calSelectedDate = t
            calMonth = YearMonth.from(t)
            render()
        }
    }
    nav.addView(todayBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)).apply { rightMargin = dp(6f) })

    fun arrow(text: String, tag: String, desc: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(col(R.color.text_secondary))
        typeface = boldTypeface()
        includeFontPadding = false
        contentDescription = desc
        this.tag = tag
        isClickable = true
        isFocusable = true
        background = rippleBg(col(R.color.card), 12f)
        setOnClickListener { onClick() }
    }
    nav.addView(
        arrow("‹", "btn_prev_month", getString(R.string.prev_month)) { calMonth = calMonth.minusMonths(1); render() },
        LinearLayout.LayoutParams(dp(34f), dp(34f))
    )
    nav.addView(
        arrow("›", "btn_next_month", getString(R.string.next_month)) { calMonth = calMonth.plusMonths(1); render() },
        LinearLayout.LayoutParams(dp(34f), dp(34f))
    )
    col.addView(nav)

    // 월간 캘린더 카드
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(22f)
        setPadding(dp(10f), dp(12f), dp(10f), dp(12f))
        tag = "cal_grid_card"
    }

    val weekdayRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    for (i in 0..6) {
        val c = when (i) {
            0 -> col(R.color.rose)
            6 -> col(R.color.blue)
            else -> col(R.color.text_muted)
        }
        weekdayRow.addView(
            styledText(weekdayShort(i), 12f, c, bold = true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, dp(28f), 1f)
        )
    }
    card.addView(weekdayRow)

    val firstOfMonth = calMonth.atDay(1)
    val gridStart = firstOfMonth.minusDays(firstOfMonth.koDayIndex().toLong())
    for (w in 0..5) {
        val weekRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for (d in 0..6) {
            val date = gridStart.plusDays((w * 7 + d).toLong())
            weekRow.addView(buildCalendarCell(date, today), LinearLayout.LayoutParams(0, dp(50f), 1f).apply {
                leftMargin = dp(1f)
                rightMargin = dp(1f)
            })
        }
        card.addView(weekRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50f)))
    }
    col.addView(card, matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
    })

    // 미니 범례
    val legend = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dp(8f), 0, dp(2f))
    }
    fun legendDot(fillRes: Int, label: String, strokeRes: Int? = null) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(this).apply {
            if (strokeRes != null) background = circleDrawable(col(R.color.card), 1.4f, col(strokeRes))
            else background = circleDrawable(col(fillRes))
        }
        item.addView(dot, LinearLayout.LayoutParams(dp(8f), dp(8f)))
        item.addView(styledText(label, 11f, col(R.color.text_secondary), medium = true),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(4f)
            })
        legend.addView(item, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(5f)
            rightMargin = dp(5f)
        })
    }
    legendDot(R.color.rose, getString(R.string.legend_period))
    legendDot(R.color.rose_border, getString(R.string.legend_expected), strokeRes = R.color.rose_border)
    legendDot(R.color.mint, getString(R.string.legend_fertile))
    legendDot(R.color.mint_deep, getString(R.string.legend_ovulation))
    legendDot(R.color.rose_deep, getString(R.string.legend_today))
    col.addView(legend)

    // 선택 날짜 상세 카드
    col.addView(buildCalendarDetailCard(today), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(10f)
    })
    col.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12f)))
    return col
}

private fun MainActivity.buildCalendarCell(date: LocalDate, today: LocalDate): View {
    val inMonth = YearMonth.from(date) == calMonth
    val selected = date == calSelectedDate
    val isToday = date == today
    val record = data.recordCovering(date, today)
    val type = if (inMonth) CycleCalculator.dayType(date, today, data.records, data.settings) else DayType.NORMAL

    val cell = FrameLayout(this).apply {
        tag = "cal_day_$date"
        contentDescription = "${date.mdE()}${
            when (type) {
                DayType.PERIOD -> " " + getString(R.string.day_desc_period)
                DayType.PREDICTED_PERIOD -> " " + getString(R.string.day_desc_predicted)
                DayType.OVULATION -> " " + getString(R.string.day_desc_ovulation)
                DayType.FERTILE -> " " + getString(R.string.day_desc_fertile)
                DayType.NORMAL -> ""
            }
        }${if (isToday) " " + getString(R.string.legend_today) else ""}${if (selected) " " + getString(R.string.day_selected) else ""}"
        isClickable = true
        isFocusable = true
        setOnClickListener {
            calSelectedDate = date
            if (!inMonth) calMonth = YearMonth.from(date)
            render()
        }
    }

    val bg: android.graphics.drawable.GradientDrawable? = when {
        !inMonth -> null
        type == DayType.PERIOD -> rounded(
            col(R.color.rose_soft), 14f,
            if (selected) 2f else 0f,
            if (selected) col(R.color.rose_deep) else 0
        )
        type == DayType.PREDICTED_PERIOD -> rounded(
            col(R.color.card), 14f,
            if (selected) 2f else 1.2f,
            col(if (selected) R.color.rose_deep else R.color.rose_border),
            3.5f
        )
        (type == DayType.OVULATION || type == DayType.FERTILE) -> rounded(
            col(R.color.mint_soft), 14f,
            if (selected) 2f else 0f,
            if (selected) col(R.color.rose_deep) else 0
        )
        selected -> rounded(col(R.color.card), 14f, 2f, col(R.color.rose_deep))
        else -> null
    }
    if (bg != null) cell.background = bg

    val inner = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }
    val numColor = when {
        !inMonth -> col(R.color.text_faint)
        type == DayType.PERIOD -> col(R.color.rose_deep)
        type == DayType.PREDICTED_PERIOD -> col(R.color.rose)
        type == DayType.OVULATION || type == DayType.FERTILE -> col(R.color.mint_deep)
        date.koDayIndex() == 0 -> col(R.color.rose)
        date.koDayIndex() == 6 -> col(R.color.blue)
        else -> col(R.color.text_primary)
    }
    inner.addView(
        styledText(date.dayOfMonth.toString(), 14.5f, numColor, bold = true).apply {
            gravity = Gravity.CENTER
            // 글자 폭·높이를 그대로 잡아 두 자리 날짜(10~31)가 잘리지 않게 한다.
            includeFontPadding = false
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    )
    val markColor: Int = when {
        !inMonth -> 0x00000000
        isToday -> col(R.color.rose_deep)
        type == DayType.OVULATION -> col(R.color.mint_deep)
        type == DayType.FERTILE -> col(R.color.mint)
        type == DayType.PERIOD -> col(R.color.rose)
        type == DayType.PREDICTED_PERIOD -> col(R.color.rose_border)
        else -> 0x00000000
    }
    val mark = View(this).apply {
        if (markColor != 0x00000000) background = circleDrawable(markColor)
        if (isToday) tag = "cal_today_marker_$date"
    }
    inner.addView(mark, LinearLayout.LayoutParams(dp(5f), dp(5f)).apply { topMargin = dp(2f) })
    if (record != null && inMonth) {
        // 기록이 있는 날은 위쪽에 작은 점 표시(다른 표시가 있어도 구분되게)
        mark.alpha = 1f
    }
    cell.addView(inner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        gravity = Gravity.CENTER
    })
    return cell
}

private fun MainActivity.buildCalendarDetailCard(today: LocalDate): View {
    val date = calSelectedDate
    val status = CycleCalculator.status(date, today, data.records, data.settings)
    val record = data.recordCovering(date, today)
    val canStart = CycleCalculator.canStartPeriod(date, today, data.records)
    val canEnd = CycleCalculator.canEndPeriod(date, today, data.records)

    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(22f)
        setPadding(dp(18f), dp(18f), dp(18f), dp(18f))
        tag = "cal_detail_card"
    }

    val titleRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    titleRow.addView(
        styledText(date.mdE(), 18f, col(R.color.text_primary), bold = true).apply { tag = "cal_selected_date" },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    val (badgeBg, badgeText) = badgeColors(status)
    titleRow.addView(
        styledText(status.badge, 12f, col(badgeText), bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(col(badgeBg), 12f)
            setPadding(dp(11f), dp(6f), dp(11f), dp(6f))
            tag = "cal_status_badge"
        }
    )
    card.addView(titleRow)

    card.addView(
        styledText(status.detail, 13f, col(R.color.text_secondary)).apply {
            tag = "cal_status_detail"
            setPadding(0, dp(8f), 0, 0)
        }
    )
    if (record != null) {
        val dur = record.durationDays(today)
        val durText = if (record.ongoing) getString(R.string.record_day_count_ongoing, dur)
        else resources.getQuantityString(R.plurals.record_duration_days, dur, dur)
        val line = getString(
            R.string.cal_record_line,
            record.start.mdE(),
            if (record.end != null) record.end.mdE() else getString(R.string.record_ongoing),
            durText,
        )
        card.addView(
            styledText(line, 13f, col(R.color.rose_deep), bold = true).apply {
                tag = "cal_record_line"
                setPadding(0, dp(8f), 0, 0)
            }
        )
    }

    // 생리 시작 / 종료
    val actionRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(14f), 0, 0)
    }
    val startBtn = roundedButton(
        getString(R.string.period_start),
        col(if (canStart) R.color.rose_deep else R.color.disabled),
        col(R.color.card),
        col(if (canStart) R.color.rose_border else R.color.card_stroke),
        tag = "cal_btn_start",
        heightDp = 48f,
        radiusDp = 24f,
        sizeSp = 15f,
    ).apply {
        isEnabled = canStart
        isClickable = canStart
        setOnClickListener { onStartClicked(date) }
    }
    val endBtn = roundedButton(
        getString(R.string.period_end),
        col(if (canEnd) R.color.rose_deep else R.color.disabled),
        col(R.color.card),
        col(if (canEnd) R.color.rose_border else R.color.card_stroke),
        tag = "cal_btn_end",
        heightDp = 48f,
        radiusDp = 24f,
        sizeSp = 15f,
    ).apply {
        isEnabled = canEnd
        isClickable = canEnd
        setOnClickListener { onEndClicked(date) }
    }
    actionRow.addView(startBtn, LinearLayout.LayoutParams(0, dp(48f), 1f).apply { rightMargin = dp(5f) })
    actionRow.addView(endBtn, LinearLayout.LayoutParams(0, dp(48f), 1f).apply { leftMargin = dp(5f) })
    card.addView(actionRow)

    if (record != null) {
        val editRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10f), 0, 0)
        }
        val editBtn = roundedButton(
            getString(R.string.cal_btn_edit),
            col(R.color.text_primary),
            col(R.color.fill),
            tag = "cal_btn_edit",
            heightDp = 44f,
            radiusDp = 14f,
            sizeSp = 14f,
        ).apply { setOnClickListener { showRecordDialog(record = record) } }
        val deleteBtn = roundedButton(
            getString(R.string.cal_btn_delete),
            col(R.color.rose_deep),
            col(R.color.fill),
            tag = "cal_btn_delete",
            heightDp = 44f,
            radiusDp = 14f,
            sizeSp = 14f,
        ).apply { setOnClickListener { confirmDeleteRecord(record) } }
        editRow.addView(editBtn, LinearLayout.LayoutParams(0, dp(44f), 1f).apply { rightMargin = dp(5f) })
        editRow.addView(deleteBtn, LinearLayout.LayoutParams(0, dp(44f), 1f).apply { leftMargin = dp(5f) })
        card.addView(editRow)
    } else {
        val addBtn = roundedButton(
            getString(R.string.cal_btn_add),
            col(R.color.text_primary),
            col(R.color.fill),
            tag = "cal_btn_add",
            heightDp = 44f,
            radiusDp = 14f,
            sizeSp = 14f,
        ).apply {
            setOnClickListener {
                val ongoing = date == today
                val end = if (ongoing) null else date.plusDays((data.settings.periodLength - 1).toLong()).let { if (it.isAfter(today)) today else it }
                showRecordDialog(record = null, prefillStart = date, prefillEnd = end, prefillOngoing = ongoing)
            }
        }
        card.addView(addBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)).apply { topMargin = dp(10f) })
    }
    return card
}
