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
        styledText(getString(R.string.tab_settings), 24f, col(R.color.text_primary), bold = true).apply {
            tag = "settings_title"
            setPadding(dp(20f), dp(16f), dp(20f), dp(2f))
        }
    )
    col.addView(
        styledText(getString(R.string.settings_subtitle), 13f, col(R.color.text_secondary)).apply {
            setPadding(dp(20f), dp(2f), dp(20f), dp(4f))
        }
    )

    col.addView(buildCycleSettingsCard(), matchWrap().apply {
        leftMargin = dp(16f)
        rightMargin = dp(16f)
        topMargin = dp(14f)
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
    // 광고 제거(인앱 결제) 카드 — 개인용 무광고 빌드(billing_enabled=false)에는 나오지 않는다.
    if (billingEnabled()) {
        col.addView(buildRemoveAdsCard(), matchWrap().apply {
            leftMargin = dp(16f)
            rightMargin = dp(16f)
            topMargin = dp(12f)
        })
    }
    col.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16f)))
    return col
}

private fun MainActivity.buildRemoveAdsCard(): View {
    val card = sectionCard(getString(R.string.remove_ads_title), "remove_ads_card")
    removeAdsCard = card

    val badge = styledText(getString(R.string.remove_ads_done_badge), 12.5f, col(R.color.blue), bold = true).apply {
        gravity = Gravity.CENTER
        includeFontPadding = false
        setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
        background = rounded(col(R.color.blue_soft), 14f)
        visibility = View.GONE
        tag = "remove_ads_badge"
    }
    card.addView(badge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10f) })
    removeAdsBadge = badge

    val sub = styledText(getString(R.string.remove_ads_sub), 13f, col(R.color.text_secondary)).apply {
        setLineSpacing(0f, 1.35f)
        tag = "remove_ads_sub"
    }
    card.addView(sub, matchWrap().apply { bottomMargin = dp(14f) })
    removeAdsSub = sub

    val priceBtn = TextView(this).apply {
        text = getString(R.string.remove_ads_button, AdFreeStore.DEFAULT_PRICE)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(col(R.color.white))
        typeface = boldTypeface()
        gravity = Gravity.CENTER
        includeFontPadding = false
        background = rippleBg(col(R.color.blue), 16f)
        isClickable = true
        isFocusable = true
        tag = "remove_ads_price_btn"
        setOnClickListener { onRemoveAdsBuyClick() }
    }
    card.addView(priceBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50f)))
    removeAdsPriceBtn = priceBtn

    val restoreBtn = TextView(this).apply {
        text = getString(R.string.remove_ads_restore)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(col(R.color.text_primary))
        typeface = boldTypeface()
        gravity = Gravity.CENTER
        includeFontPadding = false
        background = rippleBg(col(R.color.fill), 14f)
        isClickable = true
        isFocusable = true
        tag = "remove_ads_restore_btn"
        setOnClickListener { onRemoveAdsRestoreClick() }
    }
    card.addView(restoreBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)).apply { topMargin = dp(8f) })
    removeAdsRestoreBtn = restoreBtn

    val note = styledText(getString(R.string.remove_ads_play_note), 11.5f, col(R.color.text_muted)).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(0, dp(10f), 0, 0)
        tag = "remove_ads_play_note"
    }
    card.addView(note)
    removeAdsPlayNote = note

    val status = styledText("", 12.5f, col(R.color.blue), bold = true).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(0, dp(8f), 0, 0)
        visibility = View.GONE
        tag = "remove_ads_status"
    }
    card.addView(status)
    removeAdsStatus = status

    renderRemoveAdsCard()
    return card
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
    val card = sectionCard(getString(R.string.settings_cycle_title), "settings_cycle_card")
    val settings = data.settings
    val autoAvg = CycleCalculator.autoAverageCycle(data.records)
    val autoApplied = settings.autoAverage && autoAvg != null

    // 평균 주기 길이 스테퍼
    card.addView(
        buildStepperRow(
            title = getString(R.string.avg_cycle_length),
            subtitle = if (autoApplied) getString(R.string.auto_avg_applied, autoAvg ?: 0) else getString(R.string.cycle_range),
            subtitleHighlight = autoApplied,
            value = daysValue(settings.cycleLength),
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
            title = getString(R.string.avg_period_length),
            subtitle = getString(R.string.period_range),
            subtitleHighlight = false,
            value = daysValue(settings.periodLength),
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
    labelCol.addView(styledText(getString(R.string.auto_avg_title), 15f, col(R.color.text_primary), bold = true))
    val autoSub = when {
        autoApplied -> getString(R.string.auto_avg_on, autoAvg ?: 0)
        data.records.size >= 2 -> getString(R.string.auto_avg_uncomputable)
        else -> getString(R.string.auto_avg_off_hint)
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
        contentDescription = getString(R.string.auto_avg_title)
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
        contentDescription = getString(if (text == "−") R.string.step_decrease else R.string.step_increase)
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
    val card = sectionCard(getString(R.string.guide_title), "settings_guide_card")
    val items = listOf(
        getString(R.string.guide_1),
        getString(R.string.guide_2),
        getString(R.string.guide_3),
        getString(R.string.guide_4),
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
        getString(R.string.guide_note),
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
    val card = sectionCard(getString(R.string.backup_title), "settings_backup_card")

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
            getString(R.string.backup_export_title),
            getString(R.string.backup_export_sub),
            "btn_export",
            R.color.text_primary,
            true,
        ) { requestExport() }
    )
    card.addView(dividerView())
    card.addView(
        actionRow(
            getString(R.string.backup_import_title),
            getString(R.string.backup_import_sub),
            "btn_import",
            R.color.text_primary,
            true,
        ) { requestImport() }
    )
    card.addView(dividerView())
    card.addView(
        actionRow(
            getString(R.string.reset_all_title),
            getString(R.string.reset_all_sub),
            "btn_reset",
            R.color.rose_deep,
            false,
        ) { confirmResetAll() }
    )
    return card
}

private fun MainActivity.buildInfoCard(): View {
    val card = sectionCard(getString(R.string.info_title), "settings_info_card")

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
        styledText(getString(R.string.privacy_policy), 15f, col(R.color.text_primary), bold = true),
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
        styledText(getString(R.string.app_version), 15f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    versionRow.addView(
        styledText("v" + BuildConfig.VERSION_NAME, 14f, col(R.color.text_secondary), medium = true).apply { tag = "app_version" }
    )
    card.addView(versionRow)

    val notice = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(col(R.color.fill), 14f)
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
    }
    notice.addView(
        styledText(getString(R.string.local_only_notice), 13f, col(R.color.text_primary), bold = true).apply {
            setLineSpacing(0f, 1.35f)
            tag = "local_only_notice"
        }
    )
    notice.addView(
        styledText(getString(R.string.admob_notice), 12f, col(R.color.text_muted)).apply {
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp(6f), 0, 0)
            tag = "admob_notice"
        }
    )
    card.addView(notice, matchWrap().apply { topMargin = dp(12f) })
    return card
}
