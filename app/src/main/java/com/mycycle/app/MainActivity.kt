package com.mycycle.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.DatePicker
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    internal lateinit var store: CycleStore
    internal var data: CycleData = CycleData()
    internal var tab: Int = TAB_TODAY

    /** 오늘 탭에서 선택한 날짜 */
    internal var selectedDate: LocalDate = Clock.today()

    /** 달력 탭에서 보고 있는 달과 선택한 날짜 */
    internal var calMonth: YearMonth = YearMonth.from(Clock.today())
    internal var calSelectedDate: LocalDate = Clock.today()

    internal lateinit var root: LinearLayout
    internal lateinit var pageHost: FrameLayout
    internal lateinit var bannerSlot: FrameLayout
    internal lateinit var bannerAdContainer: FrameLayout
    internal lateinit var tabBar: LinearLayout
    internal var pageScroll: ScrollView? = null
    internal var bannerAdView: AdView? = null
    internal val tabViews = ArrayList<TextView>()

    // 백업 파일 내보내기/가져오기 (기기 문서 선택기 — 인터넷 없이 로컬 파일로만 이동)
    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) writeBackupTo(uri) }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) readBackupFrom(uri) }

    // Android 13+ 복약 알림 권한 — 사용자가 복약 알림 스위치를 켤 때 자연스럽게 요청한다.
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (data.pill.enabled) PillReminderScheduler.schedule(this, data.pill)
            toast(getString(R.string.toast_perm_granted))
        } else {
            toast(getString(R.string.toast_perm_denied))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 이 Activity 의 언어 리소스(기기 언어/앱별 언어 설정)를 순수 로직 쪽에도 연결한다.
        AppLocale.attach(resources)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        store = CycleStore(this)
        data = store.load()

        val today = Clock.today()
        selectedDate = today
        calSelectedDate = today
        calMonth = YearMonth.from(today)

        // 복약 알림을 눌러 들어온 경우 오늘 탭으로 연다.
        if (intent?.getBooleanExtra(PillReminderScheduler.EXTRA_OPEN_PILL, false) == true) {
            tab = TAB_TODAY
            selectedDate = today
            calSelectedDate = today
            calMonth = YearMonth.from(today)
        }

        savedInstanceState?.let { st ->
            tab = st.getInt("tab", TAB_TODAY)
            st.getString("selectedDate")?.let { runCatching { LocalDate.parse(it) }.getOrNull()?.let { d -> selectedDate = d } }
            st.getString("calSelectedDate")?.let { runCatching { LocalDate.parse(it) }.getOrNull()?.let { d -> calSelectedDate = d } }
            st.getString("calMonth")?.let { runCatching { YearMonth.parse(it) }.getOrNull()?.let { m -> calMonth = m } }
        }

        setContentView(buildRoot())
        // 엣지투엣지: 상태바·내비게이션바 영역은 루트의 세로 패딩으로 비워 두고 본문·배너·탭바는
        // 그 안쪽에만 놓는다(루트 배경색이 시스템 바 뒤까지 그대로 칠해진다).
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isNight()
            isAppearanceLightNavigationBars = !isNight()
        }

        render()
        showCrashLogIfAny()
        setupBanner()
        PillReminderScheduler.ensureChannel(this)
        if (data.pill.enabled) PillReminderScheduler.schedule(this, data.pill)
    }

    public override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) setIntent(intent)
        if (intent?.getBooleanExtra(PillReminderScheduler.EXTRA_OPEN_PILL, false) == true) {
            val t = Clock.today()
            tab = TAB_TODAY
            selectedDate = t
            calSelectedDate = t
            calMonth = YearMonth.from(t)
            render()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
        outState.putString("selectedDate", selectedDate.toString())
        outState.putString("calSelectedDate", calSelectedDate.toString())
        outState.putString("calMonth", calMonth.toString())
    }

    // ───────────────────────── 상태 저장·화면 갱신 ─────────────────────────

    internal fun saveData(newData: CycleData) {
        data = newData
        store.save(data)
    }

    internal fun selectTab(index: Int) {
        if (tab == index) return
        tab = index
        render()
    }

    internal fun render() {
        if (!::pageHost.isInitialized) return
        pageHost.removeAllViews()
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            tag = "page_scroll"
            // 본문 영역은 배너·탭바 위에서 끝나므로 겹침 보정이 필요 없다. 마지막 카드 아래 여백만 둔다.
            setPadding(0, 0, 0, dp(16f))
        }
        val content: View = when (tab) {
            TAB_TODAY -> buildTodayScreen()
            TAB_CALENDAR -> buildCalendarScreen()
            else -> buildSettingsScreen()
        }
        scroll.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        pageHost.addView(scroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        pageScroll = scroll
        updateTabBar()
    }

    private fun updateTabBar() {
        for ((i, v) in tabViews.withIndex()) {
            val selected = i == tab
            v.setTextColor(col(if (selected) R.color.rose_deep else R.color.text_secondary))
            v.background = rounded(col(if (selected) R.color.rose_soft else R.color.card), 15f)
        }
    }

    // ───────────────────────── 기록 동작 ─────────────────────────

    internal fun onStartClicked(date: LocalDate) {
        val today = Clock.today()
        if (CycleCalculator.canStartPeriod(date, today, data.records)) {
            saveData(data.copy(records = CycleCalculator.startPeriod(data.records, date, today)))
            selectedDate = date
            calSelectedDate = date
            toast(getString(R.string.toast_period_started))
            render()
        } else {
            toast(
                if (date.isAfter(today)) getString(R.string.toast_future_date)
                else getString(R.string.toast_cant_start_here)
            )
        }
    }

    internal fun onEndClicked(date: LocalDate) {
        val today = Clock.today()
        if (CycleCalculator.canEndPeriod(date, today, data.records)) {
            saveData(data.copy(records = CycleCalculator.endPeriod(data.records, date, today)))
            selectedDate = date
            calSelectedDate = date
            toast(getString(R.string.toast_period_ended))
            render()
        } else {
            toast(getString(R.string.toast_cant_end))
        }
    }

    /** 기록 추가/수정 다이얼로그. record != null이면 수정 모드. */
    internal fun showRecordDialog(
        record: PeriodRecord? = null,
        prefillStart: LocalDate? = null,
        prefillEnd: LocalDate? = null,
        prefillOngoing: Boolean? = null,
    ) {
        val today = Clock.today()
        var startDate: LocalDate = record?.start ?: prefillStart ?: selectedDate.let {
            if (!it.isAfter(today) && data.recordCovering(it, today) == null) it else today
        }
        if (startDate.isAfter(today)) startDate = today
        // 새 기록이 오늘 시작이면 '진행 중'을 기본값으로 둔다(과거 날짜면 종료일까지 채운다).
        var ongoing: Boolean = record?.ongoing ?: prefillOngoing ?: (record == null && startDate == today)
        var endDate: LocalDate? = record?.end ?: if (ongoing) null else (prefillEnd ?: startDate.plusDays((data.settings.periodLength - 1).toLong()))
        if (endDate != null && endDate!!.isAfter(today)) endDate = today
        if (endDate != null && endDate!!.isBefore(startDate)) endDate = startDate

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22f), dp(8f), dp(22f), dp(4f))
        }

        box.addView(styledText(getString(R.string.label_start_date), 13f, col(R.color.text_secondary), bold = true).apply {
            setPadding(dp(2f), dp(6f), 0, dp(6f))
        })
        val startLabel = dateRowButton(startDate.fullDate() + "  ▾").apply { tag = "dialog_start_date" }
        box.addView(startLabel, matchWrap().apply { bottomMargin = dp(12f) })

        box.addView(styledText(getString(R.string.label_end_date), 13f, col(R.color.text_secondary), bold = true).apply {
            setPadding(dp(2f), 0, 0, dp(6f))
        })
        val endLabel = dateRowButton("").apply { tag = "dialog_end_date" }
        box.addView(endLabel, matchWrap().apply { bottomMargin = dp(8f) })

        val ongoingCheck = CheckBox(this).apply {
            text = getString(R.string.checkbox_ongoing)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(col(R.color.text_secondary))
            buttonTintList = android.content.res.ColorStateList.valueOf(col(R.color.rose))
            isChecked = ongoing
            tag = "dialog_ongoing_check"
        }
        box.addView(ongoingCheck, matchWrap().apply { bottomMargin = dp(4f) })

        box.addView(styledText(getString(R.string.dialog_date_hint), 12f, col(R.color.text_muted)).apply {
            setPadding(dp(2f), dp(2f), 0, dp(6f))
            setLineSpacing(0f, 1.25f)
        })

        fun refreshLabels() {
            startLabel.text = startDate.fullDate() + "  ▾"
            if (ongoing) {
                endLabel.text = getString(R.string.ongoing_no_end)
                endLabel.alpha = 0.45f
                endLabel.isEnabled = false
            } else {
                val e = endDate ?: startDate
                endLabel.text = e.fullDate() + "  ▾"
                endLabel.alpha = 1f
                endLabel.isEnabled = true
            }
        }
        refreshLabels()

        fun pickDate(initial: LocalDate, onPicked: (LocalDate) -> Unit) {
            val picker = DatePickerDialogCompat(this, initial, today) { picked ->
                onPicked(picked)
                refreshLabels()
            }
            picker.show()
        }

        startLabel.setOnClickListener {
            pickDate(startDate) { picked ->
                startDate = picked
                if (endDate == null || endDate!!.isBefore(startDate)) {
                    if (!ongoing) endDate = startDate
                }
            }
        }
        endLabel.setOnClickListener {
            val cur = endDate ?: startDate
            pickDate(if (cur.isBefore(startDate)) startDate else cur) { picked ->
                endDate = if (picked.isBefore(startDate)) startDate else picked
            }
        }
        ongoingCheck.setOnCheckedChangeListener { _, checked ->
            ongoing = checked
            if (!checked && endDate == null) {
                endDate = startDate.plusDays((data.settings.periodLength - 1).toLong())
                    .let { if (it.isAfter(today)) today else it }
                    .let { if (it.isBefore(startDate)) startDate else it }
            }
            refreshLabels()
        }

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(getString(if (record == null) R.string.dialog_title_add_record else R.string.dialog_title_edit_record))
            .setView(box)
            .setPositiveButton(getString(R.string.btn_save), null)
            .setNegativeButton(getString(R.string.btn_cancel), null)
        if (record != null) builder.setNeutralButton(getString(R.string.btn_delete), null)

        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val endValue = if (ongoing) null else endDate
                val result = if (record == null) {
                    CycleCalculator.saveRecord(data.records, startDate, endValue, today)
                } else {
                    CycleCalculator.updateRecord(data.records, record.id, startDate, endValue, today)
                }
                if (result.ok) {
                    saveData(data.copy(records = result.records))
                    dialog.dismiss()
                    render()
                    toast(getString(if (record == null) R.string.toast_record_added else R.string.toast_record_updated))
                } else {
                    toast(result.error ?: getString(R.string.err_record_save_failed))
                }
            }
            if (record != null) {
                dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    dialog.dismiss()
                    confirmDeleteRecord(record)
                }
            }
        }
        dialog.show()
    }

    private fun dateRowButton(text: String): TextView = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER_VERTICAL
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(col(R.color.text_primary))
        typeface = boldTypeface()
        includeFontPadding = false
        setPadding(dp(16f), 0, dp(16f), 0)
        minHeight = dp(50f)
        isClickable = true
        background = rippleBg(col(R.color.fill), 14f)
    }

    internal fun addPreviousRecordPrefill(slotIndex: Int) {
        val today = Clock.today()
        val desc = data.sortedRecords.sortedByDescending { it.start }
        val prev = desc.getOrNull(slotIndex - 1)
        if (prev == null) {
            showRecordDialog(record = null, prefillStart = selectedDate.takeIf { !it.isAfter(today) } ?: today)
            return
        }
        val cycle = CycleCalculator.effectiveCycle(data.records, data.settings)
        val period = data.settings.periodLength
        var s = prev.start.minusDays(cycle.toLong())
        var e = s.plusDays((period - 1).toLong())
        val latestAllowedEnd = prev.start.minusDays(1)
        if (e.isAfter(latestAllowedEnd)) e = latestAllowedEnd
        if (e.isAfter(today)) e = today
        if (s.isAfter(e)) s = e
        // 기존 기록과 겹치면 그 앞 날짜로 한 주기 더 물러난다.
        var guard = 0
        while (guard < 12 && data.records.any { o ->
                val oe = o.coveredEnd(today)
                !e.isBefore(o.start) && !oe.isBefore(s)
            }
        ) {
            s = s.minusDays(cycle.toLong())
            e = e.minusDays(cycle.toLong())
            if (e.isAfter(today)) e = today
            guard++
        }
        showRecordDialog(record = null, prefillStart = s, prefillEnd = e, prefillOngoing = false)
    }

    internal fun confirmDeleteRecord(record: PeriodRecord) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_title_delete_record))
            .setMessage(getString(R.string.dialog_delete_record_msg, record.start.mdE()))
            .setPositiveButton(getString(R.string.btn_delete)) { _, _ ->
                saveData(data.copy(records = CycleCalculator.deleteRecord(data.records, record.id)))
                render()
                toast(getString(R.string.toast_record_deleted))
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    // ───────────────────────── 복약 알림 동작 ─────────────────────────

    internal fun isNotificationPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun updatePill(newPill: PillSettings, reschedule: Boolean = false) {
        saveData(data.copy(pill = newPill))
        if (reschedule && newPill.enabled) PillReminderScheduler.schedule(this, newPill)
        render()
    }

    /** 복약 알림 스위치 ON/OFF. 켤 때 Android 13+ 알림 권한을 요청하고 알람을 예약한다. */
    internal fun setPillEnabled(enabled: Boolean) {
        val today = Clock.today()
        val newPill = data.pill.copy(
            enabled = enabled,
            packStartDate = data.pill.packStartDate ?: if (enabled) today else null,
        )
        saveData(data.copy(pill = newPill))
        if (enabled) {
            PillReminderScheduler.schedule(this, newPill)
            if (!isNotificationPermissionGranted() && Build.VERSION.SDK_INT >= 33) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Throwable) {
                    toast(getString(R.string.toast_perm_hint_settings))
                }
            }
            toast(getString(R.string.toast_pill_on, PillCalculator.timeText(newPill)))
        } else {
            PillReminderScheduler.cancel(this)
            toast(getString(R.string.toast_pill_off))
        }
        render()
    }

    internal fun setPillTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        updatePill(data.pill.copy(hour = h, minute = m), reschedule = true)
        toast(getString(R.string.toast_pill_time_changed, PillCalculator.formatTime(h, m)))
    }

    internal fun setPillTitle(text: String) {
        val t = text.trim().take(PillSettings.MAX_TITLE_LEN).ifBlank { PillSettings.DEFAULT_TITLE }
        updatePill(data.pill.copy(title = t), reschedule = true)
    }

    internal fun setPillBody(text: String) {
        val t = text.trim().take(PillSettings.MAX_BODY_LEN).ifBlank { PillSettings.DEFAULT_BODY }
        updatePill(data.pill.copy(body = t), reschedule = true)
    }

    internal fun setPillPrivacy(enabled: Boolean) {
        updatePill(data.pill.copy(privacyMode = enabled), reschedule = true)
    }

    internal fun setPillPackEnabled(enabled: Boolean) {
        val today = Clock.today()
        val newPill = data.pill.copy(
            packEnabled = enabled,
            packStartDate = if (enabled) (data.pill.packStartDate ?: today) else data.pill.packStartDate,
        )
        updatePill(newPill)
    }

    internal fun changePillDays(delta: Int) {
        val cur = data.pill.pillDays
        val next = (cur + delta).coerceIn(PillSettings.MIN_PILL_DAYS, PillSettings.MAX_PILL_DAYS)
        if (next == cur) return
        updatePill(data.pill.copy(pillDays = next))
    }

    internal fun changeRestDays(delta: Int) {
        val cur = data.pill.restDays
        val next = (cur + delta).coerceIn(PillSettings.MIN_REST_DAYS, PillSettings.MAX_REST_DAYS)
        if (next == cur) return
        updatePill(data.pill.copy(restDays = next))
    }

    /** 오늘(또는 지정한 날)의 복용 완료 체크를 켜고 끈다. */
    internal fun togglePillTaken(date: LocalDate) {
        val key = date.toString()
        val next = data.pillTakenDates.toMutableSet()
        val taken: Boolean
        if (key in next) {
            next.remove(key)
            taken = false
        } else {
            next.add(key)
            taken = true
        }
        saveData(data.copy(pillTakenDates = next.toSet()))
        render()
        toast(getString(if (taken) R.string.toast_pill_taken else R.string.toast_pill_untaken))
    }

    internal fun showPillTimePicker() {
        android.app.TimePickerDialog(
            this,
            { _, h, m -> setPillTime(h, m) },
            data.pill.hour,
            data.pill.minute,
            true,
        ).show()
    }

    internal fun showPillTitleEditDialog() {
        editPillText(
            dialogTitle = getString(R.string.dialog_title_pill_title),
            initial = PillCalculator.displayTitle(data.pill),
            hint = PillSettings.defaultTitle(),
            maxLen = PillSettings.MAX_TITLE_LEN,
        ) { setPillTitle(it) }
    }

    internal fun showPillBodyEditDialog() {
        editPillText(
            dialogTitle = getString(R.string.dialog_title_pill_body),
            initial = PillCalculator.displayBody(data.pill),
            hint = PillSettings.defaultBody(),
            maxLen = PillSettings.MAX_BODY_LEN,
        ) { setPillBody(it) }
    }

    private fun editPillText(
        dialogTitle: String,
        initial: String,
        hint: String,
        maxLen: Int,
        onSave: (String) -> Unit,
    ) {
        val input = android.widget.EditText(this).apply {
            setText(initial)
            this.hint = hint
            isSingleLine = true
            setSelection(text.length)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(col(R.color.text_primary))
            setHintTextColor(col(R.color.text_muted))
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
            background = rounded(col(R.color.fill), 14f)
            tag = "pill_text_input"
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(22f), dp(8f), dp(22f), dp(4f))
        }
        box.addView(input, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(dialogTitle)
            .setView(box)
            .setPositiveButton(getString(R.string.btn_save), null)
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = input.text.toString().trim()
                if (text.isEmpty()) {
                    toast(getString(R.string.toast_enter_content))
                } else {
                    dialog.dismiss()
                    onSave(text.take(maxLen))
                    toast(getString(R.string.toast_pill_changed, dialogTitle))
                }
            }
        }
        dialog.show()
    }

    // ───────────────────────── 설정 동작 ─────────────────────────

    internal fun changeCycleLength(delta: Int) {
        val cur = data.settings.cycleLength
        val next = (cur + delta).coerceIn(CycleSettings.MIN_CYCLE, CycleSettings.MAX_CYCLE)
        if (next == cur) return
        saveData(data.copy(settings = data.settings.copy(cycleLength = next)))
        render()
    }

    internal fun changePeriodLength(delta: Int) {
        val cur = data.settings.periodLength
        val next = (cur + delta).coerceIn(CycleSettings.MIN_PERIOD, CycleSettings.MAX_PERIOD)
        if (next == cur) return
        saveData(data.copy(settings = data.settings.copy(periodLength = next)))
        render()
    }

    internal fun setAutoAverage(enabled: Boolean) {
        if (data.settings.autoAverage == enabled) return
        saveData(data.copy(settings = data.settings.copy(autoAverage = enabled)))
        render()
    }

    internal fun confirmResetAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_title_reset_all))
            .setMessage(getString(R.string.dialog_reset_all_msg))
            .setPositiveButton(getString(R.string.btn_reset)) { _, _ ->
                store.clear()
                PillReminderScheduler.cancel(this)
                data = CycleData()
                val t = Clock.today()
                selectedDate = t
                calSelectedDate = t
                calMonth = YearMonth.from(t)
                render()
                toast(getString(R.string.toast_reset_done))
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    // ───────────────────────── 백업 (JSON) ─────────────────────────

    internal fun requestExport() {
        val name = "my-cycle-backup-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".json"
        try {
            exportLauncher.launch(name)
        } catch (_: Throwable) {
            toast(getString(R.string.toast_cant_open_save_location))
        }
    }

    internal fun requestImport() {
        try {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        } catch (_: Throwable) {
            toast(getString(R.string.toast_cant_open_import))
        }
    }

    private fun writeBackupTo(uri: Uri) {
        try {
            val json = BackupCodec.encode(data)
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("no stream")
            toast(getString(R.string.toast_backup_saved))
        } catch (_: Throwable) {
            toast(getString(R.string.toast_backup_save_failed))
        }
    }

    private fun readBackupFrom(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            if (text.isNullOrBlank()) {
                toast(getString(R.string.toast_cant_read_file))
                return
            }
            val result = BackupCodec.decode(text)
            if (result.data == null) {
                toast(result.error ?: getString(R.string.toast_cant_read_backup))
                return
            }
            val incoming = result.data
            MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.dialog_title_import_backup))
                .setMessage(getString(R.string.dialog_import_msg, data.records.size, incoming.records.size))
                .setPositiveButton(getString(R.string.btn_import)) { _, _ ->
                    saveData(incoming)
                    PillReminderScheduler.schedule(this, incoming.pill)
                    calMonth = YearMonth.from(calSelectedDate)
                    render()
                    toast(getString(R.string.toast_backup_imported))
                }
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .show()
        } catch (_: Throwable) {
            toast(getString(R.string.toast_cant_read_backup))
        }
    }

    /** 테스트·복원용: JSON 문자열을 바로 반영한다. */
    internal fun applyImportedData(json: String): Boolean {
        val result = BackupCodec.decode(json)
        val incoming = result.data ?: return false
        saveData(incoming)
        PillReminderScheduler.schedule(this, incoming.pill)
        render()
        return true
    }

    internal fun openPrivacyPolicy() {
        val uri = Uri.parse(getString(R.string.privacy_policy_url))
        try {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: Throwable) {
                toast(getString(R.string.toast_cant_open_browser))
            }
        }
    }

    // ───────────────────────── 하단 광고 (Google AdMob) ─────────────────────────

    private fun setupBanner() {
        if (isTestEnvironment()) return
        try {
            MobileAds.initialize(this) {}
            val widthDp = resources.configuration.screenWidthDp
            val adView = AdView(this).apply {
                adUnitId = getString(R.string.admob_banner_unit_id)
                setAdSize(
                    if (widthDp > 0) AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this@MainActivity, widthDp)
                    else AdSize.BANNER
                )
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        // 배너 슬롯은 본문 아래 전용 줄을 차지한다 — 본문을 가리지 않고 그만큼 본문이 줄어든다.
                        bannerSlot.visibility = View.VISIBLE
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        // 로드 실패·광고 없음 상태에서는 슬롯을 접어(높이 0) 빈 공간을 남기지 않는다.
                        bannerSlot.visibility = View.GONE
                    }
                }
            }
            bannerAdContainer.addView(
                adView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { gravity = Gravity.CENTER }
            )
            bannerAdView = adView
            adView.loadAd(AdRequest.Builder().build())
        } catch (_: Throwable) {
            bannerSlot.visibility = View.GONE
        }
    }

    /** Robolectric 같은 테스트 환경인지 — 테스트에서는 광고 SDK를 초기화하지 않는다. */
    private fun isTestEnvironment(): Boolean =
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.MODEL.contains("robolectric", ignoreCase = true)

    override fun onResume() {
        super.onResume()
        bannerAdView?.resume()
    }

    override fun onPause() {
        bannerAdView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        bannerAdView?.destroy()
        bannerAdView = null
        super.onDestroy()
    }

    // ───────────────────────── 기본 레이아웃 ─────────────────────────

    private fun buildRoot(): View {
        // 세로 3단 구조 — [본문(weight 1)] / [배너 슬롯] / [하단 탭바]
        // 예전에는 FrameLayout 위에 하단 영역을 overlay(gravity BOTTOM)로 얹어서 배너·탭바가
        // 본문을 가릴 수 있었다. 이제는 각자 전용 줄을 차지하므로 어떤 배너 상태에서도 본문을 가리지 않는다.
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(col(R.color.ground))
            tag = "root_column"
        }

        // 1) 본문 — 남는 높이 전부. 배너가 뜨면 그 높이만큼 줄어든다.
        pageHost = FrameLayout(this).apply { tag = "page_host" }
        root.addView(pageHost, LinearLayout.LayoutParams(MATCH, 0).apply { weight = 1f })

        // 2) AdMob 적응형 배너 슬롯 — 로드 전·실패 시 GONE(높이 0). 위쪽에 얇은 1dp 구분선.
        bannerSlot = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(col(R.color.card))
            tag = "banner_slot"
        }
        root.addView(bannerSlot, LinearLayout.LayoutParams(MATCH, WRAP))

        val topLine = View(this).apply {
            setBackgroundColor(col(R.color.divider))
            tag = "banner_top_line"
        }
        bannerSlot.addView(topLine, FrameLayout.LayoutParams(MATCH, dp(1f)).apply { gravity = Gravity.TOP })

        bannerAdContainer = FrameLayout(this).apply {
            setPadding(0, dp(4f), 0, dp(2f))
            tag = "banner_ad_container"
        }
        bannerSlot.addView(
            bannerAdContainer,
            FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(1f) }
        )

        // 3) 하단 탭 내비게이션 — 본문·배너 아래 전용 줄. 시스템 내비게이션 바 여백은 루트 패딩이 처리한다.
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(col(R.color.card), 21f)
            elevation = dp(10f).toFloat()
            clipToOutline = true
            setPadding(dp(6f), 0, dp(6f), 0)
            tag = "tab_bar"
        }
        root.addView(
            tabBar,
            LinearLayout.LayoutParams(MATCH, dp(60f)).apply {
                setMargins(dp(16f), dp(6f), dp(16f), dp(12f))
            }
        )

        val titles = listOf(
            R.string.tab_today to "tab_today",
            R.string.tab_calendar to "tab_calendar",
            R.string.tab_settings to "tab_settings",
        )
        for ((i, def) in titles.withIndex()) {
            val tv = TextView(this).apply {
                text = getString(def.first)
                gravity = Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = boldTypeface()
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                tag = def.second
                layoutParams = LinearLayout.LayoutParams(0, dp(48f), 1f).apply {
                    topMargin = dp(6f)
                    bottomMargin = dp(6f)
                }
                setOnClickListener { selectTab(i) }
            }
            tabViews.add(tv)
            tabBar.addView(tv)
        }
        return root
    }

    // ───────────────────────── 공통 다이얼로그 ─────────────────────────

    private fun showCrashLogIfAny() {
        try {
            val log = CrashLog.take(this) ?: return
            val summary = log.lineSequence().take(16).joinToString("\n").take(1200)
            MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.crash_title))
                .setMessage(getString(R.string.crash_message, summary))
                .setPositiveButton(getString(R.string.crash_copy)) { _, _ ->
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.crash_clip_label), log))
                    toast(getString(R.string.toast_crash_copied))
                }
                .setNegativeButton(getString(R.string.btn_close), null)
                .show()
        } catch (_: Throwable) {
            // 안전망 자체가 앱 시작을 막지 않게 한다.
        }
    }

    internal fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val TAB_TODAY = 0
        const val TAB_CALENDAR = 1
        const val TAB_SETTINGS = 2
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}

/** Android DatePicker 를 감싼 간단한 날짜 선택 다이얼로그(최대 = 오늘). */
class DatePickerDialogCompat(
    private val activity: AppCompatActivity,
    private val initial: LocalDate,
    private val maxDate: LocalDate,
    private val onPicked: (LocalDate) -> Unit,
) {
    fun show() {
        val dp = android.app.DatePickerDialog(
            activity,
            { _: DatePicker, y: Int, m: Int, d: Int -> onPicked(LocalDate.of(y, m + 1, d)) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        )
        val endOfToday = java.util.Calendar.getInstance().apply {
            set(maxDate.year, maxDate.monthValue - 1, maxDate.dayOfMonth, 23, 59, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }
        dp.datePicker.maxDate = endOfToday.timeInMillis
        dp.show()
    }
}
