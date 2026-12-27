package com.mycycle.app

import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat

internal fun MainActivity.buildSettingsScreen(): View {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "settings_screen"
    }

    col.addView(
        styledText("설정", 24f, col(R.color.text_primary), bold = true).apply {
            tag = "settings_title"
            setPadding(dp(20f), dp(16f), dp(20f), dp(2f))
        }
    )
    col.addView(
        styledText("주기 계산 기준과 백업을 관리해요", 13f, col(R.color.text_secondary)).apply {
            setPadding(dp(20f), dp(2f), dp(20f), dp(4f))
        }
    )

    col.addView(buildCycleSettingsCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(14f)
    })
    col.addView(buildPillReminderCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(12f)
    })
    col.addView(buildGuideCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(12f)
    })
    col.addView(buildBackupCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(12f)
    })
    col.addView(buildInfoCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(12f)
    })
    col.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16f)))
    return col
}

private fun MainActivity.sectionCard(title: String, tag: String): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(22f)
        setPadding(dp(18f), dp(18f), dp(18f), dp(18f))
        this.tag = tag
        addView(
            styledText(title, 16f, col(R.color.text_primary), bold = true).apply {
                setPadding(0, 0, 0, dp(8f))
            }
        )
    }

private fun MainActivity.dividerView(): View = View(this).apply {
    setBackgroundColor(col(R.color.divider))
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)).apply {
        topMargin = dp(12f)
        bottomMargin = dp(12f)
    }
}

private fun MainActivity.buildCycleSettingsCard(): View {
    val card = sectionCard("주기 설정", "settings_cycle_card")
    val settings = data.settings
    val autoAvg = CycleCalculator.autoAverageCycle(data.records)
    val autoApplied = settings.autoAverage && autoAvg != null

    // 평균 주기 길이 스테퍼
    card.addView(
        buildStepperRow(
            title = "평균 주기 길이",
            subtitle = if (autoApplied) "실제 기록 평균 ${autoAvg}일 적용 중" else "20일 ~ 45일",
            subtitleHighlight = autoApplied,
            value = "${settings.cycleLength}일",
            minusTag = "cycle_minus",
            valueTag = "cycle_value",
            plusTag = "cycle_plus",
            canMinus = settings.cycleLength > CycleSettings.MIN_CYCLE,
            canPlus = settings.cycleLength < CycleSettings.MAX_CYCLE,
            onMinus = { changeCycleLength(-1) },
            onPlus = { changeCycleLength(1) },
        )
    )
    card.addView(dividerView())
    card.addView(
        buildStepperRow(
            title = "평균 생리 기간",
            subtitle = "2일 ~ 10일",
            subtitleHighlight = false,
            value = "${settings.periodLength}일",
            minusTag = "period_minus",
            valueTag = "period_value",
            plusTag = "period_plus",
            canMinus = settings.periodLength > CycleSettings.MIN_PERIOD,
            canPlus = settings.periodLength < CycleSettings.MAX_PERIOD,
            onMinus = { changePeriodLength(-1) },
            onPlus = { changePeriodLength(1) },
        )
    )
    card.addView(dividerView())

    // 자동 평균 주기 스위치
    val switchRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val labelCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    labelCol.addView(styledText("실제 평균 주기 자동 반영", 15f, col(R.color.text_primary), bold = true))
    val autoSub = when {
        autoApplied -> "최근 기록 기준 자동 계산 ${autoAvg}일 적용 중"
        data.records.size >= 2 -> "기록 간격을 계산할 수 없어 설정값을 사용해요"
        else -> "기록이 2개 이상이면 실제 시작 간격으로 자동 계산"
    }
    labelCol.addView(
        styledText(autoSub, 12f, col(if (autoApplied) R.color.rose_deep else R.color.text_muted), medium = autoApplied).apply {
            setPadding(0, dp(4f), 0, 0)
        }
    )
    switchRow.addView(labelCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    val sw = SwitchCompat(this).apply {
        isChecked = settings.autoAverage
        tag = "auto_avg_switch"
        contentDescription = "실제 평균 주기 자동 반영"
        buttonTintList = ColorStateList.valueOf(col(R.color.rose))
        thumbTintList = ColorStateList.valueOf(col(R.color.white))
        trackTintList = ColorStateList.valueOf(col(if (settings.autoAverage) R.color.rose else R.color.fill_strong))
        setOnCheckedChangeListener { _, checked -> setAutoAverage(checked) }
    }
    switchRow.addView(sw, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        leftMargin = dp(10f)
    })
    card.addView(switchRow)
    return card
}

private fun MainActivity.buildStepperRow(
    title: String,
    subtitle: String,
    subtitleHighlight: Boolean,
    value: String,
    minusTag: String,
    valueTag: String,
    plusTag: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val labelCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    labelCol.addView(styledText(title, 15f, col(R.color.text_primary), bold = true).apply { tag = "${valueTag}_label" })
    labelCol.addView(
        styledText(subtitle, 12f, col(if (subtitleHighlight) R.color.rose_deep else R.color.text_muted), medium = subtitleHighlight).apply {
            setPadding(0, dp(4f), 0, 0)
        }
    )
    row.addView(labelCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

    fun stepButton(text: String, tag: String, enabled: Boolean, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(col(if (enabled) R.color.text_primary else R.color.text_faint))
        typeface = boldTypeface()
        includeFontPadding = false
        background = circleDrawable(col(R.color.fill))
        this.tag = tag
        contentDescription = if (text == "−") "줄이기" else "늘리기"
        isEnabled = enabled
        isClickable = enabled
        setOnClickListener { if (enabled) onClick() }
    }
    row.addView(stepButton("−", minusTag, canMinus, onMinus), LinearLayout.LayoutParams(dp(36f), dp(36f)))
    row.addView(
        styledText(value, 15f, col(R.color.text_primary), bold = true).apply {
            gravity = Gravity.CENTER
            tag = valueTag
        },
        LinearLayout.LayoutParams(dp(54f), ViewGroup.LayoutParams.WRAP_CONTENT)
    )
    row.addView(stepButton("+", plusTag, canPlus, onPlus), LinearLayout.LayoutParams(dp(36f), dp(36f)))
    return row
}

private fun MainActivity.buildGuideCard(): View {
    val card = sectionCard("계산 기준 안내", "settings_guide_card")
    val items = listOf(
        "다음 생리 예정일 = 마지막 생리 시작일 + 평균 주기 길이",
        "배란일 = 다음 생리 예정일 − 14일",
        "가임기 = 배란일 − 5일 ~ 배란일 + 1일",
        "기록이 2개 이상이면 실제 평균 주기를 자동 반영할 수 있어요 (설정에서 켜기·끄기)",
    )
    for (t in items) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4f), 0, dp(4f))
        }
        row.addView(
            View(this).apply { background = circleDrawable(col(R.color.rose)) },
            LinearLayout.LayoutParams(dp(5f), dp(5f)).apply { topMargin = dp(7f) }
        )
        row.addView(
            styledText(t, 13f, col(R.color.text_secondary)).apply { setLineSpacing(0f, 1.35f) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8f) }
        )
        card.addView(row)
    }
    val note = styledText(
        "예측은 참고용이에요. 스트레스·수면·질환 등에 따라 달라질 수 있으며, 의료 진단이나 피임 목적으로 사용하지 마세요.",
        12f, col(R.color.text_muted)
    ).apply { setLineSpacing(0f, 1.35f) }
    card.addView(note, matchWrap().apply {
        topMargin = dp(12f)
    }.also { lp ->
        note.background = rounded(col(R.color.fill), 12f)
        note.setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        lp.topMargin = dp(12f)
    })
    return card
}

private fun MainActivity.buildBackupCard(): View {
    val card = sectionCard("백업 및 초기화", "settings_backup_card")

    fun actionRow(title: String, subtitle: String, tag: String, titleColorRes: Int, showArrow: Boolean, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4f), 0, dp(4f))
            this.tag = tag
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(styledText(title, 15f, col(titleColorRes), bold = true))
        texts.addView(
            styledText(subtitle, 12f, col(R.color.text_muted)).apply { setPadding(0, dp(4f), 0, 0) }
        )
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (showArrow) {
            row.addView(styledText("›", 20f, col(R.color.text_faint), bold = true).apply { gravity = Gravity.CENTER })
        }
        return row
    }

    card.addView(
        actionRow(
            "JSON 백업 내보내기",
            "기록을 파일로 저장해 다른 기기로 옮길 수 있어요",
            "btn_export",
            R.color.text_primary,
            true,
        ) { requestExport() }
    )
    card.addView(dividerView())
    card.addView(
        actionRow(
            "JSON 백업 가져오기",
            "저장해 둔 백업 파일로 기록을 되돌려요",
            "btn_import",
            R.color.text_primary,
            true,
        ) { requestImport() }
    )
    card.addView(dividerView())
    card.addView(
        actionRow(
            "전체 기록 초기화",
            "기기 안의 모든 생리 기록과 설정을 삭제해요",
            "btn_reset",
            R.color.rose_deep,
            false,
        ) { confirmResetAll() }
    )
    return card
}

private fun MainActivity.buildInfoCard(): View {
    val card = sectionCard("정보", "settings_info_card")

    val privacy = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4f), 0, dp(4f))
        tag = "btn_privacy"
        isClickable = true
        isFocusable = true
        setOnClickListener { openPrivacyPolicy() }
    }
    privacy.addView(
        styledText("개인정보처리방침", 15f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    privacy.addView(styledText("›", 20f, col(R.color.text_faint), bold = true))
    card.addView(privacy)
    card.addView(dividerView())

    val versionRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4f), 0, dp(4f))
    }
    versionRow.addView(
        styledText("앱 버전", 15f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    versionRow.addView(
        styledText("v1.0.0", 14f, col(R.color.text_secondary), medium = true).apply { tag = "app_version" }
    )
    card.addView(versionRow)

    val notice = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(col(R.color.fill), 14f)
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
    }
    notice.addView(
        styledText("모든 주기 기록은 기기 내부에만 저장되며 외부 서버로 전송되지 않습니다.", 13f, col(R.color.text_primary), bold = true).apply {
            setLineSpacing(0f, 1.35f)
            tag = "local_only_notice"
        }
    )
    notice.addView(
        styledText("하단 광고는 Google AdMob이 게재하며, 광고 맞춤설정에 광고 ID가 사용될 수 있습니다.", 12f, col(R.color.text_muted)).apply {
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp(6f), 0, 0)
            tag = "admob_notice"
        }
    )
    card.addView(notice, matchWrap().apply { topMargin = dp(12f) })
    return card
}

private fun MainActivity.pillSwitch(tag: String, checked: Boolean, onChange: (Boolean) -> Unit): SwitchCompat =
    SwitchCompat(this).apply {
        isChecked = checked
        this.tag = tag
        buttonTintList = ColorStateList.valueOf(col(R.color.rose))
        thumbTintList = ColorStateList.valueOf(col(R.color.white))
        trackTintList = ColorStateList.valueOf(col(if (checked) R.color.rose else R.color.fill_strong))
        setOnCheckedChangeListener { _, value -> onChange(value) }
    }

private fun MainActivity.buildPillReminderCard(): View {
    val pill = data.pill
    val today = Clock.today()
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(22f)
        setPadding(dp(18f), dp(18f), dp(18f), dp(18f))
        tag = "settings_pill_card"
    }

    // 헤더 행: 복약 알림 + ON/OFF 스위치
    val head = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    head.addView(
        styledText("복약 알림", 16f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    val mainSwitch = pillSwitch("pill_switch", pill.enabled) { setPillEnabled(it) }
    head.addView(mainSwitch, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        leftMargin = dp(10f)
    })
    card.addView(head)
    card.addView(
        styledText(
            if (pill.enabled) "매일 ${PillCalculator.timeText(pill)}에 약 먹을 시간을 알려드려요"
            else "켜면 매일 정한 시각에 약 먹을 시간을 알려드려요",
            12f,
            col(if (pill.enabled) R.color.rose_deep else R.color.text_muted),
            medium = pill.enabled,
        ).apply {
            setPadding(0, dp(6f), 0, 0)
            tag = "pill_status_text"
        }
    )
    card.addView(dividerView())

    fun settingRow(
        title: String,
        value: String,
        valueTag: String,
        rowTag: String,
        valueColorRes: Int = R.color.text_primary,
        onClick: () -> Unit,
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4f), 0, dp(4f))
            this.tag = rowTag
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(
            styledText(title, 15f, col(R.color.text_primary), bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(
            styledText(value, 14f, col(valueColorRes), bold = true).apply {
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                tag = valueTag
                maxWidth = dp(170f)
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(8f)
            }
        )
        row.addView(styledText("›", 20f, col(R.color.text_faint), bold = true).apply {
            setPadding(dp(6f), 0, 0, 0)
        })
        return row
    }

    // 알림 시각
    card.addView(
        settingRow(
            title = "알림 시각",
            value = PillCalculator.timeText(pill),
            valueTag = "pill_time_value",
            rowTag = "pill_time_row",
            valueColorRes = R.color.rose_deep,
        ) { showPillTimePicker() }
    )
    card.addView(dividerView())

    // 알림 제목·문구
    card.addView(
        settingRow(
            title = "알림 제목",
            value = pill.title,
            valueTag = "pill_title_value",
            rowTag = "pill_title_row",
        ) { showPillTitleEditDialog() }
    )
    card.addView(dividerView())
    card.addView(
        settingRow(
            title = "알림 문구",
            value = pill.body,
            valueTag = "pill_body_value",
            rowTag = "pill_body_row",
        ) { showPillBodyEditDialog() }
    )
    card.addView(dividerView())

    // 개인정보 보호 옵션(잠금화면·알림 단순 문구)
    val privacyRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val privacyTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    privacyTexts.addView(styledText("잠금화면·알림에 단순 문구 표시", 15f, col(R.color.text_primary), bold = true))
    privacyTexts.addView(
        styledText(
            "켜면 알림에 '${PillSettings.PRIVACY_TITLE}'만 표시돼요",
            12f,
            col(R.color.text_muted),
        ).apply { setPadding(0, dp(4f), 0, 0) }
    )
    privacyRow.addView(privacyTexts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    privacyRow.addView(
        pillSwitch("pill_privacy_switch", pill.privacyMode) { setPillPrivacy(it) },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(10f)
        }
    )
    card.addView(privacyRow)

    // 알림 미리보기
    val preview = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(col(R.color.fill), 14f)
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        tag = "pill_preview_box"
    }
    preview.addView(styledText("알림 미리보기", 11f, col(R.color.text_muted), bold = true))
    preview.addView(
        styledText(PillCalculator.effectiveTitle(pill), 14f, col(R.color.text_primary), bold = true).apply {
            setPadding(0, dp(6f), 0, 0)
            tag = "pill_preview_title"
        }
    )
    preview.addView(
        styledText(PillCalculator.effectiveBody(pill), 12f, col(R.color.text_secondary)).apply {
            setPadding(0, dp(3f), 0, 0)
            tag = "pill_preview_body"
        }
    )
    card.addView(preview, matchWrap().apply { topMargin = dp(14f) })
    card.addView(dividerView())

    // 복용·휴약 주기(선택)
    val packRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val packTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    packTexts.addView(styledText("복용·휴약 주기 표시", 15f, col(R.color.text_primary), bold = true))
    packTexts.addView(
        styledText("복용 N일·휴약 M일을 오늘 탭에 표시", 12f, col(R.color.text_muted)).apply {
            setPadding(0, dp(4f), 0, 0)
        }
    )
    packRow.addView(packTexts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    packRow.addView(
        pillSwitch("pill_pack_switch", pill.packEnabled) { setPillPackEnabled(it) },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(10f)
        }
    )
    card.addView(packRow)

    if (pill.packEnabled) {
        val pack = PillCalculator.packStatus(today, pill)
        card.addView(
            styledText(
                if (pack != null) "오늘: ${pack.label}" else "오늘부터 복용 1일차로 시작해요",
                13f,
                col(if (pack == null || pack.isPillDay) R.color.mint_deep else R.color.amber),
                bold = true,
            ).apply {
                tag = "pill_pack_status"
                setPadding(0, dp(12f), 0, dp(4f))
            }
        )
        card.addView(dividerView())
        card.addView(
            buildStepperRow(
                title = "복용 일수",
                subtitle = "1일 ~ 90일",
                subtitleHighlight = false,
                value = "${pill.pillDays}일",
                minusTag = "pill_days_minus",
                valueTag = "pill_days_value",
                plusTag = "pill_days_plus",
                canMinus = pill.pillDays > PillSettings.MIN_PILL_DAYS,
                canPlus = pill.pillDays < PillSettings.MAX_PILL_DAYS,
                onMinus = { changePillDays(-1) },
                onPlus = { changePillDays(1) },
            )
        )
        card.addView(dividerView())
        card.addView(
            buildStepperRow(
                title = "휴약 일수",
                subtitle = "0일 ~ 30일",
                subtitleHighlight = false,
                value = "${pill.restDays}일",
                minusTag = "rest_days_minus",
                valueTag = "rest_days_value",
                plusTag = "rest_days_plus",
                canMinus = pill.restDays > PillSettings.MIN_REST_DAYS,
                canPlus = pill.restDays < PillSettings.MAX_REST_DAYS,
                onMinus = { changeRestDays(-1) },
                onPlus = { changeRestDays(1) },
            )
        )
    }

    // 안내 문구(계산 기준 안내 카드의 참고용 문구와 같은 톤)
    val disclaimer = styledText(
        "복약 알림은 시각 안내용이에요. 정확한 복용 방법·변경은 의사나 약사와 상담하세요.",
        12f, col(R.color.text_muted)
    ).apply {
        setLineSpacing(0f, 1.35f)
        tag = "pill_disclaimer"
    }
    card.addView(disclaimer, matchWrap().apply {
        topMargin = dp(14f)
    }.also { lp ->
        disclaimer.background = rounded(col(R.color.fill), 12f)
        disclaimer.setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        lp.topMargin = dp(14f)
    })
    return card
}
