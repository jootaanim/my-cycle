package com.mycycle.app

import android.content.Context
import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityTest {

    private val today = LocalDate.of(2026, 12, 27)

    @Before
    fun setUp() {
        Clock.todayOverride = today
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(CycleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        Clock.todayOverride = null
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(CycleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    // ───────────── 도우미 ─────────────

    private fun idle(rounds: Int = 2) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun launch(): MainActivity {
        ApplicationProvider.getApplicationContext<MyCycleApp>()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun seed(records: List<PeriodRecord>, settings: CycleSettings = CycleSettings()) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        CycleStore(ctx).save(CycleData(records, settings))
    }

    private fun rec(id: String, s: String, e: String?) =
        PeriodRecord(id, LocalDate.parse(s), e?.let { LocalDate.parse(it) })

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    private fun requireTag(act: MainActivity, tag: String): View =
        findTag(act.window.decorView, tag) ?: error("뷰를 찾을 수 없음: $tag")

    private fun clickTag(act: MainActivity, tag: String) {
        val v = requireTag(act, tag)
        assertTrue("clickable: $tag", v.isClickable)
        v.performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun allTexts(act: MainActivity): List<String> {
        val out = ArrayList<String>()
        collectTexts(act.window.decorView, out)
        return out
    }

    private fun clickDialogButton(buttonId: Int, expectedText: String) {
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val btn = dialog.getButton(buttonId)
        assertNotNull("dialog button $buttonId", btn)
        assertEquals(expectedText, btn.text.toString())
        btn.performClick()
        idle()
    }

    private fun store(act: MainActivity): CycleStore = CycleStore(act.applicationContext)

    // ───────────── 테스트 ─────────────

    @Test
    fun launchEmpty_tabsAndWeekNavigation() {
        val act = launch()
        val texts = allTexts(act)
        assertTrue(texts.contains("초간단생리달력"))
        assertTrue(texts.contains("12월 27일 일"))
        assertTrue(texts.any { it.contains("첫 생리 시작일을") })
        assertNull("기록 없을 땐 배지 없음", findTag(act.window.decorView, "gauge_badge"))
        assertTrue("생리 시작 버튼 활성", requireTag(act, "btn_start").isEnabled)
        assertFalse("생리 종료 버튼 비활성", requireTag(act, "btn_end").isEnabled)
        assertNotNull(findTag(act.window.decorView, "donut_gauge"))

        // 주 이동 (12/27 일요일 주는 12/27~1/2라 '12월 – 1월')
        assertEquals("12월 – 1월", textOf(act, "week_month_label"))
        clickTag(act, "btn_prev_week")
        assertEquals("12월", textOf(act, "week_month_label"))
        assertTrue(textOf(act, "selected_date_label").contains("12월 20일 (일)"))
        clickTag(act, "btn_next_week")
        clickTag(act, "btn_next_week")
        assertEquals("1월", textOf(act, "week_month_label"))
        assertTrue(textOf(act, "selected_date_label").contains("1월 3일 (일)"))
        clickTag(act, "btn_week_today")
        assertTrue(textOf(act, "selected_date_label").contains("오늘 (12월 27일 (일))"))

        // 탭 전환: 오늘 → 달력 → 설정 → 오늘
        clickTag(act, "tab_calendar")
        assertNotNull(findTag(act.window.decorView, "calendar_screen"))
        assertEquals("2026년 12월", textOf(act, "cal_month_title"))
        assertTrue(allTexts(act).contains("달력"))

        clickTag(act, "tab_settings")
        assertNotNull(findTag(act.window.decorView, "settings_screen"))
        assertTrue(allTexts(act).contains("평균 주기 길이"))
        assertEquals("v1.0.0", textOf(act, "app_version"))
        assertTrue(textOf(act, "local_only_notice").contains("기기 내부에만 저장"))
        assertTrue(textOf(act, "admob_notice").contains("AdMob"))

        clickTag(act, "tab_today")
        assertNotNull(findTag(act.window.decorView, "today_screen"))
    }

    @Test
    fun startAndEndPeriod_actualBehaviorOnToday() {
        val act = launch()
        // 생리 시작
        clickTag(act, "btn_start")
        var saved = store(act).load().records
        assertEquals(1, saved.size)
        assertEquals(today, saved[0].start)
        assertTrue(saved[0].ongoing)
        assertEquals("생리 중", textOf(act, "gauge_badge"))
        assertEquals("D-28", textOf(act, "gauge_dday"))
        assertEquals("예정일 1월 24일 (일)", textOf(act, "gauge_predicted_date"))
        assertFalse("진행 중엔 생리 시작 비활성", requireTag(act, "btn_start").isEnabled)
        assertTrue("진행 중엔 생리 종료 활성", requireTag(act, "btn_end").isEnabled)
        assertEquals("1일째", textOf(act, "record_duration_0"))
        assertEquals("12.27–진행 중", textOf(act, "record_range_0"))

        // 생리 종료
        clickTag(act, "btn_end")
        saved = store(act).load().records
        assertEquals(1, saved.size)
        assertEquals(today, saved[0].end)
        assertFalse(saved[0].ongoing)
        assertEquals("생리일", textOf(act, "gauge_badge"))
        assertEquals("D-28", textOf(act, "gauge_dday"))
        // 오늘은 종료된 기록의 마지막 날이라 생리 시작·종료 모두 비활성
        assertFalse(requireTag(act, "btn_start").isEnabled)
        assertFalse(requireTag(act, "btn_end").isEnabled)
        assertEquals("1일간", textOf(act, "record_duration_0"))
        assertEquals("12.27–12.27", textOf(act, "record_range_0"))
    }

    @Test
    fun seededRecords_predictionsSummaryCardsAndDialogOpen() {
        seed(listOf(rec("a", "2026-11-20", "2026-11-25"), rec("b", "2026-12-18", "2026-12-23")))
        val act = launch()

        assertEquals("D-19", textOf(act, "gauge_dday"))
        assertEquals("예정일 1월 15일 (금)", textOf(act, "gauge_predicted_date"))
        assertEquals("임신 가능성 높음", textOf(act, "gauge_badge"))
        assertEquals("12월 – 1월", textOf(act, "week_month_label"))

        assertEquals("6일간", textOf(act, "record_duration_0"))
        assertEquals("12.18–12.23", textOf(act, "record_range_0"))
        assertEquals("28일 주기", textOf(act, "record_gap_0"))
        assertEquals("11.20–11.25", textOf(act, "record_range_1"))
        assertEquals("이전 기록 없음", textOf(act, "record_gap_1"))
        assertNotNull(findTag(act.window.decorView, "empty_record_2"))

        // 기록 카드 → 수정 다이얼로그 → 그대로 저장해도 정상(기록 2개 유지)
        clickTag(act, "record_card_0")
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
        clickDialogButton(DialogInterface.BUTTON_POSITIVE, "저장")
        assertFalse(ShadowDialog.getLatestDialog().isShowing)
        assertEquals(2, store(act).load().records.size)

        // 빈 카드(이전 기록 추가) → 제안된 이전 주기(10/23~10/27)가 실제로 추가된다
        clickTag(act, "empty_record_2")
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
        clickDialogButton(DialogInterface.BUTTON_POSITIVE, "저장")
        var saved = store(act).load().records
        assertEquals(3, saved.size)
        val added = saved.first { it.start == LocalDate.parse("2026-10-23") }
        assertEquals(LocalDate.parse("2026-10-27"), added.end)
        assertEquals("10.23–10.27", textOf(act, "record_range_2"))

        // + 기록 추가 버튼 → 다이얼로그 열기/닫기
        clickTag(act, "btn_add_record")
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
        ShadowDialog.getLatestDialog().dismiss()
        idle()

        // 다른 날짜(12/26) 선택 후 생리 시작 → 종료 (12/20~12/26 주로 이동)
        clickTag(act, "btn_prev_week")
        clickTag(act, "week_day_2026-12-26")
        assertTrue(textOf(act, "selected_date_label").contains("12월 26일 (토)"))
        assertTrue(requireTag(act, "btn_start").isEnabled)
        clickTag(act, "btn_start")
        saved = store(act).load().records
        assertEquals(4, saved.size)
        assertTrue(saved.any { it.start == LocalDate.parse("2026-12-26") && it.ongoing })
        assertEquals("생리 중", textOf(act, "gauge_badge"))
        assertTrue(requireTag(act, "btn_end").isEnabled)
        clickTag(act, "btn_end")
        saved = store(act).load().records
        assertEquals(4, saved.size)
        assertEquals(LocalDate.parse("2026-12-26"), saved.first { it.start == LocalDate.parse("2026-12-26") }.end)
        assertEquals("보통", textOf(act, "gauge_badge"))
    }

    @Test
    fun calendarTab_monthNavigationMarkersAndActions() {
        seed(listOf(rec("a", "2026-11-20", "2026-11-25"), rec("b", "2026-12-18", "2026-12-23")))
        val act = launch()
        clickTag(act, "tab_calendar")

        assertEquals("2026년 12월", textOf(act, "cal_month_title"))
        assertTrue(requireTag(act, "cal_day_2026-12-18").contentDescription.contains("생리일"))
        assertTrue(requireTag(act, "cal_day_2026-12-23").contentDescription.contains("생리일"))
        assertTrue(requireTag(act, "cal_day_2026-12-27").contentDescription.contains("가임기"))
        assertTrue(requireTag(act, "cal_day_2026-12-27").contentDescription.contains("오늘"))
        assertNotNull(findTag(act.window.decorView, "cal_today_marker_2026-12-27"))
        assertTrue(requireTag(act, "cal_day_2026-12-28").contentDescription.contains("가임기"))

        // 다음 달: 배란일·가임기·예정일
        clickTag(act, "btn_next_month")
        assertEquals("2027년 1월", textOf(act, "cal_month_title"))
        assertTrue(requireTag(act, "cal_day_2027-01-01").contentDescription.contains("배란 예정일"))
        assertTrue(requireTag(act, "cal_day_2027-01-02").contentDescription.contains("가임기"))
        assertTrue(requireTag(act, "cal_day_2027-01-15").contentDescription.contains("생리 예정일"))
        clickTag(act, "btn_cal_today")
        assertEquals("2026년 12월", textOf(act, "cal_month_title"))

        // 선택 날짜 상세
        assertEquals("12월 27일 (일)", textOf(act, "cal_selected_date"))
        assertEquals("임신 가능성 높음", textOf(act, "cal_status_badge"))

        clickTag(act, "cal_day_2026-12-18")
        assertEquals("12월 18일 (금)", textOf(act, "cal_selected_date"))
        assertEquals("생리일", textOf(act, "cal_status_badge"))
        assertTrue(textOf(act, "cal_record_line").contains("12월 18일 (금) ~ 12월 23일 (수)"))
        assertTrue(textOf(act, "cal_record_line").contains("6일간"))
        assertNotNull(findTag(act.window.decorView, "cal_btn_edit"))
        assertNotNull(findTag(act.window.decorView, "cal_btn_delete"))

        // 기록 삭제 (확인 다이얼로그)
        clickTag(act, "cal_btn_delete")
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
        clickDialogButton(DialogInterface.BUTTON_POSITIVE, "삭제")
        var saved = store(act).load().records
        assertEquals(1, saved.size)
        assertEquals("a", saved[0].id)
        assertNull(findTag(act.window.decorView, "cal_record_line"))
        assertEquals("생리 예정일", textOf(act, "cal_status_badge"))
        // 삭제 후 12/27은 예정일이 지난 상태
        clickTag(act, "cal_day_2026-12-27")
        assertEquals("예정일 지남", textOf(act, "cal_status_badge"))
        assertTrue(textOf(act, "cal_status_detail").contains("지났어요"))

        // 달력에서 생리 시작 → 종료
        assertTrue(requireTag(act, "cal_btn_start").isEnabled)
        clickTag(act, "cal_btn_start")
        saved = store(act).load().records
        assertEquals(2, saved.size)
        assertTrue(saved.any { it.start == today && it.ongoing })
        assertEquals("생리 중", textOf(act, "cal_status_badge"))
        assertTrue(requireTag(act, "cal_btn_end").isEnabled)
        clickTag(act, "cal_btn_end")
        saved = store(act).load().records
        assertEquals(today, saved.first { it.start == today }.end)
        assertEquals("생리일", textOf(act, "cal_status_badge"))
        assertFalse(requireTag(act, "cal_btn_start").isEnabled)
        assertFalse(requireTag(act, "cal_btn_end").isEnabled)
    }

    @Test
    fun settings_steppersAutoAverageResetAndImport() {
        seed(listOf(rec("a", "2026-10-01", "2026-10-05"), rec("b", "2026-10-30", "2026-11-03")))
        val act = launch()
        clickTag(act, "tab_settings")

        assertEquals("28일", textOf(act, "cycle_value"))
        assertEquals("5일", textOf(act, "period_value"))
        assertTrue(allTexts(act).any { it.contains("실제 기록 평균 29일 적용 중") })
        assertTrue((requireTag(act, "auto_avg_switch") as androidx.appcompat.widget.SwitchCompat).isChecked)

        clickTag(act, "cycle_plus")
        assertEquals("29일", textOf(act, "cycle_value"))
        assertEquals(29, store(act).load().settings.cycleLength)
        clickTag(act, "cycle_minus")
        clickTag(act, "cycle_minus")
        assertEquals("27일", textOf(act, "cycle_value"))
        assertEquals(27, store(act).load().settings.cycleLength)

        clickTag(act, "period_plus")
        assertEquals("6일", textOf(act, "period_value"))
        clickTag(act, "period_minus")
        clickTag(act, "period_minus")
        assertEquals("4일", textOf(act, "period_value"))
        assertEquals(4, store(act).load().settings.periodLength)

        // 자동 평균 반영 끄기
        clickTag(act, "auto_avg_switch")
        assertFalse(store(act).load().settings.autoAverage)
        assertFalse((requireTag(act, "auto_avg_switch") as androidx.appcompat.widget.SwitchCompat).isChecked)

        // JSON 가져오기(내부 반영 경로)
        val backup = BackupCodec.encode(
            CycleData(
                records = listOf(rec("x", "2026-12-18", "2026-12-23")),
                settings = CycleSettings(28, 5, true),
            )
        )
        assertTrue(act.applyImportedData(backup))
        idle()
        assertEquals(1, store(act).load().records.size)
        assertTrue(store(act).load().settings.autoAverage)
        assertFalse("잘못된 JSON은 거부", act.applyImportedData("{broken"))
        assertEquals(1, store(act).load().records.size)
        clickTag(act, "tab_today")
        assertEquals("D-19", textOf(act, "gauge_dday"))
        assertEquals("임신 가능성 높음", textOf(act, "gauge_badge"))

        // 전체 기록 초기화 (확인 다이얼로그)
        clickTag(act, "tab_settings")
        clickTag(act, "btn_reset")
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
        clickDialogButton(DialogInterface.BUTTON_POSITIVE, "초기화")
        assertTrue(store(act).load().records.isEmpty())
        assertEquals(CycleSettings(), store(act).load().settings)
        clickTag(act, "tab_today")
        assertTrue(allTexts(act).any { it.contains("첫 생리 시작일을") })
        assertNull(findTag(act.window.decorView, "gauge_badge"))
    }

    @Test
    fun bannerSlot_startsGone_sitsAboveTabBar_andAdjustsBottomInset() {
        val act = launch()
        val slot = requireTag(act, "banner_slot")
        assertEquals(View.GONE, slot.visibility)
        val bottom = requireTag(act, "tab_bar").parent as LinearLayout
        assertEquals(2, bottom.childCount)
        assertEquals("banner_slot", bottom.getChildAt(0).tag)
        assertEquals("tab_bar", bottom.getChildAt(1).tag)
        assertEquals(LinearLayout.VERTICAL, bottom.orientation)

        val scroll = requireTag(act, "page_scroll") as ScrollView
        val base = act.dp(108f)
        assertEquals(base, scroll.paddingBottom)
        act.applyAdBottomInset(act.dp(56f))
        assertEquals(base + act.dp(56f), scroll.paddingBottom)
        act.applyAdBottomInset(0)
        assertEquals(base, scroll.paddingBottom)
        // 탭 전환 뒤에도 배너 여백이 유지된다
        act.applyAdBottomInset(act.dp(50f))
        clickTag(act, "tab_calendar")
        val calScroll = requireTag(act, "page_scroll") as ScrollView
        assertEquals(base + act.dp(50f), calScroll.paddingBottom)
    }

    @Test
    fun admobIds_matchBuildVariant() {
        val act = launch()
        val appId = act.packageManager.getApplicationInfo(act.packageName, android.content.pm.PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.gms.ads.APPLICATION_ID")
        val bannerId = act.getString(R.string.admob_banner_unit_id)
        if (BuildConfig.DEBUG) {
            assertEquals("ca-app-pub-3940256099942544~3347511713", appId)
            assertEquals("ca-app-pub-3940256099942544/6300978111", bannerId)
        } else {
            assertEquals("ca-app-pub-4656291081553950~2978997339", appId)
            assertEquals("ca-app-pub-4656291081553950/1374629444", bannerId)
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "night")
    fun nightMode_launchAndActions_noCrash() {
        seed(listOf(rec("a", "2026-12-18", "2026-12-23")))
        val act = launch()
        assertEquals("D-19", textOf(act, "gauge_dday"))
        clickTag(act, "tab_calendar")
        assertEquals("2026년 12월", textOf(act, "cal_month_title"))
        clickTag(act, "tab_settings")
        assertEquals("v1.0.0", textOf(act, "app_version"))
        clickTag(act, "tab_today")
        clickTag(act, "btn_start")
        assertEquals("생리 중", textOf(act, "gauge_badge"))
        clickTag(act, "btn_end")
        assertEquals("생리일", textOf(act, "gauge_badge"))
    }
}
