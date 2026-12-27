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
import java.time.temporal.ChronoUnit

private fun LinearLayout.addTop(child: View, topDp: Float, lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(
    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
)) {
    lp.topMargin = context.dp(topDp)
    addView(child, lp)
}

internal fun MainActivity.buildTodayScreen(): View {
    val today = Clock.today()
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "today_screen"
    }

    // ── 상단 헤더: 초간단생리달력 + 오늘 날짜 ──
    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(20f), dp(16f), dp(20f), dp(4f))
    }
    header.addView(
        styledText("초간단생리달력", 24f, col(R.color.text_primary), bold = true).apply { tag = "today_title" },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    header.addView(
        styledText(today.headerDate(), 15f, col(R.color.text_secondary), medium = true).apply { tag = "today_date" }
    )
    col.addView(header)

    // ── 주간 캘린더 스트립 ──
    col.addView(buildWeekStrip(today))

    // ── 생리 시작 / 종료 버튼 ──
    val canStart = CycleCalculator.canStartPeriod(selectedDate, today, data.records)
    val canEnd = CycleCalculator.canEndPeriod(selectedDate, today, data.records)
    val actionRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(16f), dp(8f), dp(16f), 0)
    }
    val startBtn = pillButton(
        text = "생리 시작",
        textColor = col(if (canStart) R.color.rose_deep else R.color.disabled),
        bg = col(R.color.card),
        strokeColor = col(if (canStart) R.color.rose_border else R.color.card_stroke),
        tag = "btn_start",
        heightDp = 54f,
        radiusDp = 27f,
        sizeSp = 16f,
    ).apply {
        isEnabled = canStart
        isClickable = canStart
        setOnClickListener { onStartClicked(selectedDate) }
    }
    val endBtn = pillButton(
        text = "생리 종료",
        textColor = col(if (canEnd) R.color.rose_deep else R.color.disabled),
        bg = col(R.color.card),
        strokeColor = col(if (canEnd) R.color.rose_border else R.color.card_stroke),
        tag = "btn_end",
        heightDp = 54f,
        radiusDp = 27f,
        sizeSp = 16f,
    ).apply {
        isEnabled = canEnd
        isClickable = canEnd
        setOnClickListener { onEndClicked(selectedDate) }
    }
    actionRow.addView(startBtn, LinearLayout.LayoutParams(0, dp(54f), 1f).apply { rightMargin = dp(5f) })
    actionRow.addView(endBtn, LinearLayout.LayoutParams(0, dp(54f), 1f).apply { leftMargin = dp(5f) })
    col.addView(actionRow)

    // ── 선택된 날짜 라벨 ──
    val selectedLabel = if (selectedDate == today) {
        "선택된 날짜: 오늘 (${today.mdE()})"
    } else {
        "선택된 날짜: ${selectedDate.mdE()}"
    }
    col.addView(
        styledText(selectedLabel, 13f, col(R.color.rose), medium = true).apply {
            gravity = Gravity.CENTER
            tag = "selected_date_label"
            setPadding(0, dp(12f), 0, dp(12f))
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    )

    // ── 메인 원형 게이지 카드 ──
    col.addView(buildGaugeCard(today), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
    })

    // ── 복약 알림 (스위치가 켜져 있을 때만 표시): 오늘 복용 완료 체크 ──
    if (data.pill.enabled) {
        col.addView(buildPillTodayCard(today), matchWrap().apply {
            leftMargin = dp(16f)
            rightMargin = dp(16f)
            topMargin = dp(12f)
        })
    }

    // ── 최근 주기 기록 ──
    col.addView(buildRecentRecordsHeader())
    col.addView(buildRecordCardsRow(today))
    col.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12f)))
    return col
}

private fun MainActivity.buildWeekStrip(today: LocalDate): View {
    val weekStart = selectedDate.minusDays(selectedDate.koDayIndex().toLong())
    val strip = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12f), dp(8f), dp(12f), 0)
    }

    val top = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8f), 0, dp(4f), dp(6f))
    }
    top.addView(
        styledText(weekMonthLabel(weekStart), 14f, col(R.color.text_primary), bold = true).apply { tag = "week_month_label" },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    val todayBtn = pillButton(
        text = "오늘",
        textColor = col(R.color.text_primary),
        bg = col(R.color.card),
        strokeColor = col(R.color.card_stroke),
        tag = "btn_week_today",
        heightDp = 34f,
        radiusDp = 14f,
        sizeSp = 13f,
    ).apply {
        setOnClickListener {
            val t = Clock.today()
            selectedDate = t
            render()
        }
    }
    top.addView(todayBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)).apply { rightMargin = dp(6f) })

    fun arrow(text: String, tag: String, desc: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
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

    top.addView(
        arrow("‹", "btn_prev_week", "이전 주") { selectedDate = selectedDate.minusDays(7); render() },
        LinearLayout.LayoutParams(dp(34f), dp(34f))
    )
    top.addView(
        arrow("›", "btn_next_week", "다음 주") { selectedDate = selectedDate.plusDays(7); render() },
        LinearLayout.LayoutParams(dp(34f), dp(34f))
    )
    strip.addView(top)

    val tiles = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    for (i in 0..6) {
        val date = weekStart.plusDays(i.toLong())
        val selected = date == selectedDate
        val isSunday = i == 0
        val isSaturday = i == 6
        val type = CycleCalculator.dayType(date, today, data.records, data.settings)
        val baseColor = when {
            isSunday -> col(R.color.rose)
            isSaturday -> col(R.color.blue)
            else -> col(R.color.text_secondary)
        }
        val dayColor = if (selected) col(R.color.on_rose) else baseColor
        val numColor = if (selected) col(R.color.on_rose) else col(R.color.text_primary)

        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = if (selected) rounded(col(R.color.rose), 16f) else rounded(0x00000000, 16f)
            isClickable = true
            isFocusable = true
            tag = "week_day_$date"
            contentDescription = "${date.mdE()}${if (selected) " 선택됨" else ""}"
            setOnClickListener {
                selectedDate = date
                render()
            }
        }
        tile.addView(styledText(KO_DAYS[i], 12f, dayColor, bold = true).apply {
            gravity = Gravity.CENTER
            if (selected) alpha = 0.92f
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12f)
        })
        tile.addView(styledText(date.dayOfMonth.toString(), 19f, numColor, bold = true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(3f)
        })

        val dotColor = when (type) {
            DayType.PERIOD -> if (selected) col(R.color.on_rose) else col(R.color.rose)
            DayType.FERTILE, DayType.OVULATION -> col(R.color.mint)
            DayType.PREDICTED_PERIOD -> if (selected) col(R.color.on_rose) else col(R.color.rose_border)
            DayType.NORMAL -> 0x00000000
        }
        val dot = View(this).apply {
            if (dotColor != 0x00000000) background = circleDrawable(dotColor)
            tag = "week_dot_$date"
        }
        tile.addView(dot, LinearLayout.LayoutParams(dp(5f), dp(5f)).apply { topMargin = dp(6f) })

        tiles.addView(tile, LinearLayout.LayoutParams(0, dp(72f), 1f).apply {
            leftMargin = dp(2f)
            rightMargin = dp(2f)
        })
    }
    strip.addView(tiles)
    return strip
}

private fun MainActivity.buildGaugeCard(today: LocalDate): View {
    val prediction = CycleCalculator.predict(data.records, data.settings, today)
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = cardBackground(22f)
        setPadding(dp(16f), dp(20f), dp(16f), dp(16f))
        tag = "gauge_card"
    }

    val frame = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(248f))
    }
    val gauge = DonutGaugeView(this).apply {
        tag = "donut_gauge"
    }
    gauge.bind(prediction)
    frame.addView(gauge, FrameLayout.LayoutParams(dp(248f), dp(248f)).apply { gravity = Gravity.CENTER })

    val center = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }
    if (prediction == null) {
        center.addView(
            styledText("첫 생리 시작일을\n기록해 주세요", 17f, col(R.color.text_primary), bold = true).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.25f)
                tag = "gauge_empty"
            }
        )
        center.addView(
            styledText("생리 시작 버튼을 누르면\n다음 예정일을 알려드려요", 13f, col(R.color.text_secondary)).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.3f)
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10f)
            }
        )
    } else {
        val status = CycleCalculator.status(today, today, data.records, data.settings)
        center.addView(styledText("다음 생리까지", 14f, col(R.color.text_secondary), medium = true))
        center.addView(
            styledText(ddayText(prediction.daysUntilNext), 42f, col(R.color.text_primary), bold = true).apply {
                letterSpacing = -0.04f
                tag = "gauge_dday"
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(2f)
            }
        )
        center.addView(
            styledText("예정일 ${prediction.nextPeriodStart.mdE()}", 14f, col(R.color.text_secondary), medium = true).apply {
                tag = "gauge_predicted_date"
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4f)
            }
        )
        val (badgeBgRes, badgeTextRes) = badgeColors(status)
        center.addView(
            styledText(status.badge, 13f, col(badgeTextRes), bold = true).apply {
                gravity = Gravity.CENTER
                background = rounded(col(badgeBgRes), 14f)
                setPadding(dp(14f), dp(7f), dp(14f), dp(7f))
                tag = "gauge_badge"
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10f)
            }
        )
    }
    frame.addView(center, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        gravity = Gravity.CENTER
    })
    card.addView(frame)

    // 범례
    val legend = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8f), 0, 0)
    }
    fun legendItem(colorRes: Int, label: String) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        item.addView(View(this).apply { background = circleDrawable(col(colorRes)) }, LinearLayout.LayoutParams(dp(8f), dp(8f)))
        item.addView(styledText(label, 12f, col(R.color.text_secondary), medium = true).apply { tag = "legend_$label" },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(6f)
            })
        legend.addView(item, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(7f)
            rightMargin = dp(7f)
        })
    }
    legendItem(R.color.rose, "생리일")
    legendItem(R.color.mint, "가임기·배란")
    legendItem(R.color.rose_deep, "오늘")
    card.addView(legend)
    return card
}

internal fun MainActivity.badgeColors(status: DayStatus): Pair<Int, Int> = when (status.badge) {
    "임신 가능성 높음", "배란 예정일" -> R.color.mint_soft to R.color.mint_deep
    "생리 중", "생리 예정일", "생리일" -> R.color.rose_soft to R.color.rose_deep
    "예정일 지남" -> R.color.amber_soft to R.color.amber
    else -> R.color.fill to R.color.text_secondary
}

private fun MainActivity.buildRecentRecordsHeader(): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(20f), dp(22f), dp(20f), dp(10f))
    }
    row.addView(
        styledText("최근 주기 기록", 18f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    val addBtn = pillButton(
        text = "+ 기록 추가",
        textColor = col(R.color.rose_deep),
        bg = col(R.color.card),
        strokeColor = col(R.color.rose_border),
        tag = "btn_add_record",
        heightDp = 38f,
        radiusDp = 19f,
        sizeSp = 13f,
    ).apply {
        setOnClickListener { showRecordDialog() }
    }
    row.addView(addBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38f)))
    return row
}

private fun MainActivity.buildRecordCardsRow(today: LocalDate): View {
    val desc = data.sortedRecords.sortedByDescending { it.start }
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(16f), 0, dp(16f), 0)
        tag = "record_cards_row"
    }
    for (i in 0..2) {
        val rec = desc.getOrNull(i)
        val card: View = if (rec != null) buildRecordCard(rec, desc.getOrNull(i + 1), i, today)
        else buildEmptyRecordCard(i, desc.isEmpty())
        row.addView(card, LinearLayout.LayoutParams(0, dp(160f), 1f).apply {
            leftMargin = dp(4f)
            rightMargin = dp(4f)
        })
    }
    return row
}

private fun MainActivity.buildRecordCard(rec: PeriodRecord, older: PeriodRecord?, index: Int, today: LocalDate): View {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(18f)
        setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        isClickable = true
        isFocusable = true
        tag = "record_card_$index"
        contentDescription = "${rec.start.monthValue}월 생리 기록 수정"
        setOnClickListener { showRecordDialog(record = rec) }
    }

    val top = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    top.addView(
        styledText("${rec.start.monthValue}월", 14f, col(R.color.rose), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    top.addView(
        styledText(if (rec.ongoing) "진행 중" else "기간", 11f, col(if (rec.ongoing) R.color.rose_deep else R.color.text_muted), medium = true)
    )
    card.addView(top)

    val days = rec.durationDays(today)
    card.addView(
        styledText(if (rec.ongoing) "${days}일째" else "${days}일간", 20f, col(R.color.text_primary), bold = true).apply {
            tag = "record_duration_$index"
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6f)
        }
    )

    // 프로그레스 바(생리 기간 / 평균 생리 기간)
    val maxPeriod = data.settings.periodLength.coerceAtLeast(1)
    val ratio = (days.toFloat() / maxPeriod.toFloat()).coerceIn(0.08f, 1f)
    val bar = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        background = rounded(col(R.color.rose_soft), 3f)
    }
    bar.addView(View(this).apply { background = rounded(col(R.color.rose), 3f) },
        LinearLayout.LayoutParams(0, dp(6f), ratio))
    bar.addView(View(this), LinearLayout.LayoutParams(0, dp(6f), 1f - ratio))
    card.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6f)).apply { topMargin = dp(8f) })

    val gapText = if (older == null) "이전 기록 없음"
    else "${ChronoUnit.DAYS.between(older.start, rec.start)}일 주기"
    card.addView(
        styledText(gapText, 11f, col(R.color.text_muted), medium = true).apply { tag = "record_gap_$index" },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6f)
        }
    )
    card.addView(
        styledText(rangeText(rec.start, rec.end), 13f, col(R.color.text_primary), bold = true).apply {
            tag = "record_range_$index"
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4f)
        }
    )
    return card
}

private fun MainActivity.buildEmptyRecordCard(index: Int, noRecordsAtAll: Boolean): View {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(col(R.color.card), 18f, 1.2f, col(R.color.card_stroke), 4f)
        isClickable = true
        isFocusable = true
        tag = "empty_record_$index"
        contentDescription = "생리 기록 추가"
        setOnClickListener { addPreviousRecordPrefill(index) }
    }
    card.addView(
        styledText("+", 22f, col(R.color.text_muted), bold = true).apply { gravity = Gravity.CENTER }
    )
    val label = if (noRecordsAtAll) {
        if (index == 0) "첫 기록\n추가" else "기록\n추가"
    } else "이전 기록\n추가"
    card.addView(
        styledText(label, 12f, col(R.color.text_muted), medium = true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4f)
        }
    )
    return card
}

private fun MainActivity.buildPillTodayCard(today: LocalDate): View {
    val pill = data.pill
    val taken = data.isPillTaken(today)
    val pack = PillCalculator.packStatus(today, pill)

    val card = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = cardBackground(20f)
        setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        tag = "pill_today_card"
    }

    val left = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    val titleRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    titleRow.addView(styledText("오늘의 약", 15f, col(R.color.text_primary), bold = true))
    titleRow.addView(
        styledText("매일 ${PillCalculator.timeText(pill)}", 11f, col(R.color.rose_deep), bold = true).apply {
            background = rounded(col(R.color.rose_soft), 10f)
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            tag = "pill_today_time"
            contentDescription = "복약 알림 시각 매일 ${PillCalculator.timeText(pill)}"
        },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(8f)
        }
    )
    left.addView(titleRow)

    if (pack != null) {
        left.addView(
            styledText(
                pack.label,
                12f,
                col(if (pack.isPillDay) R.color.mint_deep else R.color.amber),
                bold = true,
            ).apply {
                tag = "pill_today_pack"
                setPadding(0, dp(6f), 0, 0)
            }
        )
    }
    left.addView(
        styledText(
            if (taken) "오늘 복용을 완료했어요" else "오늘 복용했으면 여기서 체크하세요",
            12f,
            col(R.color.text_muted),
        ).apply {
            setPadding(0, dp(4f), 0, 0)
        }
    )
    card.addView(left)

    val btn = pillButton(
        text = if (taken) "✓ 복용 완료" else "복용 완료 체크",
        textColor = col(if (taken) R.color.mint_deep else R.color.rose_deep),
        bg = col(if (taken) R.color.mint_soft else R.color.card),
        strokeColor = if (taken) 0 else col(R.color.rose_border),
        tag = "btn_taken_today",
        heightDp = 42f,
        radiusDp = 21f,
        sizeSp = 13f,
    ).apply {
        contentDescription = if (taken) "복용 완료 해제" else "오늘 복용 완료로 표시"
        setOnClickListener { togglePillTaken(today) }
    }
    card.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42f)).apply {
        leftMargin = dp(10f)
    })
    return card
}
