package com.mycycle.app

import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

/**
 * 10개 언어 지원(v1.0.1) 검증.
 * - 기본(values/)은 영어, 한국어는 values-ko/ 로 분리되어 기기 언어에 따라 화면·날짜 표기가 바뀐다.
 * - 영어(기본)·일본어·한국어 로케일에서 실제 Activity 화면을 띄워 문구와 날짜 포맷을 확인한다.
 * - 나머지 언어 리소스와 locales_config 등록도 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocaleSwitchTest {

    private val today = LocalDate.of(2026, 12, 27)

    @Before
    fun setUp() {
        Clock.todayOverride = today
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(CycleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        CycleStore(ctx).save(
            CycleData(
                records = listOf(
                    PeriodRecord("a", LocalDate.parse("2026-11-20"), LocalDate.parse("2026-11-25")),
                    PeriodRecord("b", LocalDate.parse("2026-12-18"), LocalDate.parse("2026-12-23")),
                )
            )
        )
    }

    @After
    fun tearDown() {
        Clock.todayOverride = null
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(CycleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun idle(rounds: Int = 2) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun launch(): MainActivity {
        ApplicationProvider.getApplicationContext<MyCycleApp>()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    private fun textOf(act: MainActivity, tag: String): String =
        ((findTag(act.window.decorView, tag) ?: error("view not found: $tag")) as TextView).text.toString()

    private fun clickTag(act: MainActivity, tag: String) {
        (findTag(act.window.decorView, tag) ?: error("view not found: $tag")).performClick()
        idle()
    }

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun allTexts(act: MainActivity): List<String> {
        val out = ArrayList<String>()
        collectTexts(act.window.decorView, out)
        return out
    }

    private fun localized(tag: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    // ───────────── 영어(기본 값) ─────────────

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS")
    fun englishLocale_showsEnglishStringsAndDates() {
        val act = launch()
        val texts = allTexts(act)
        assertTrue(texts.contains("Simple Period Tracker"))
        assertEquals("Dec 27 Sun", textOf(act, "today_date"))
        assertTrue(texts.contains("Start period"))
        assertTrue(texts.contains("End period"))
        assertTrue(texts.contains("Today"))
        assertTrue(texts.contains("Calendar"))
        assertTrue(texts.contains("Settings"))
        assertEquals("High fertility", textOf(act, "gauge_badge"))
        assertEquals("D-19", textOf(act, "gauge_dday"))
        assertEquals("Expected Jan 15 (Fri)", textOf(act, "gauge_predicted_date"))
        assertEquals("Dec – Jan", textOf(act, "week_month_label"))
        assertEquals("6 days", textOf(act, "record_duration_0"))
        assertEquals("28-day cycle", textOf(act, "record_gap_0"))
        assertEquals("No previous record", textOf(act, "record_gap_1"))

        clickTag(act, "tab_calendar")
        assertEquals("December 2026", textOf(act, "cal_month_title"))
        assertEquals("Dec 27 (Sun)", textOf(act, "cal_selected_date"))
        assertEquals("High fertility", textOf(act, "cal_status_badge"))

        clickTag(act, "tab_settings")
        assertTrue(allTexts(act).contains("Average cycle length"))
        assertEquals("28 days", textOf(act, "cycle_value"))
        assertEquals("v1.0.5", textOf(act, "app_version"))
        assertTrue(textOf(act, "local_only_notice").contains("stored only on this device"))
    }

    // ───────────── 일본어 ─────────────

    @Test
    @Config(sdk = [35], qualifiers = "ja")
    fun japaneseLocale_showsJapaneseStringsAndDates() {
        val act = launch()
        val texts = allTexts(act)
        assertTrue(texts.contains("シンプル生理カレンダー"))
        assertEquals("12月27日(日)", textOf(act, "today_date"))
        assertTrue(texts.contains("生理開始"))
        assertTrue(texts.contains("生理終了"))
        assertTrue(texts.contains("今日"))
        assertTrue(texts.contains("カレンダー"))
        assertTrue(texts.contains("設定"))
        assertEquals("妊娠しやすい時期", textOf(act, "gauge_badge"))
        assertEquals("予定日 1月15日(金)", textOf(act, "gauge_predicted_date"))
        assertEquals("12月 – 1月", textOf(act, "week_month_label"))
        assertEquals("6日間", textOf(act, "record_duration_0"))
        assertEquals("28日周期", textOf(act, "record_gap_0"))

        clickTag(act, "tab_calendar")
        assertEquals("2026年12月", textOf(act, "cal_month_title"))
        assertEquals("12月27日(日)", textOf(act, "cal_selected_date"))

        clickTag(act, "tab_settings")
        assertTrue(allTexts(act).contains("平均周期の長さ"))
        assertEquals("28日", textOf(act, "cycle_value"))
        assertEquals("v1.0.5", textOf(act, "app_version"))
    }

    // ───────────── 한국어(기존 문구 그대로) ─────────────

    @Test
    @Config(sdk = [35], qualifiers = "ko")
    fun koreanLocale_keepsExistingKoreanStringsAndDates() {
        val act = launch()
        val texts = allTexts(act)
        assertTrue(texts.contains("초간단생리달력"))
        assertEquals("12월 27일 일", textOf(act, "today_date"))
        assertTrue(texts.contains("생리 시작"))
        assertTrue(texts.contains("생리 종료"))
        assertEquals("임신 가능성 높음", textOf(act, "gauge_badge"))
        assertEquals("예정일 1월 15일 (금)", textOf(act, "gauge_predicted_date"))
        assertEquals("12월 – 1월", textOf(act, "week_month_label"))
        assertEquals("6일간", textOf(act, "record_duration_0"))
        assertEquals("28일 주기", textOf(act, "record_gap_0"))
        assertEquals("이전 기록 없음", textOf(act, "record_gap_1"))

        clickTag(act, "tab_calendar")
        assertEquals("2026년 12월", textOf(act, "cal_month_title"))
        assertEquals("12월 27일 (일)", textOf(act, "cal_selected_date"))
        assertEquals("임신 가능성 높음", textOf(act, "cal_status_badge"))

        clickTag(act, "tab_settings")
        assertTrue(allTexts(act).contains("평균 주기 길이"))
        assertEquals("28일", textOf(act, "cycle_value"))
        assertEquals("v1.0.5", textOf(act, "app_version"))
    }

    // ───────────── 10개 언어 리소스·locales_config ─────────────

    @Test
    fun allTenLocales_haveTranslatedAppNameAndTabs() {
        val expectedNames = mapOf(
            "en" to "Simple Period Tracker",
            "ko" to "초간단생리달력",
            "ja" to "シンプル生理カレンダー",
            "zh-TW" to "簡易生理日曆",
            "es" to "Calendario Menstrual Simple",
            "pt-BR" to "Calendário Menstrual Simples",
            "de" to "Einfacher Periodenkalender",
            "fr" to "Calendrier de Règles Simple",
            "id" to "Kalender Haid Sederhana",
            "vi" to "Lịch Kinh Nguyệt Đơn Giản",
        )
        for ((tag, expectedName) in expectedNames) {
            val c = localized(tag)
            val name = c.getString(R.string.app_name)
            assertEquals("app_name for $tag", expectedName, name)
            assertTrue("app_name length <= 30 for $tag", name.length <= 30)
            for (id in listOf(
                R.string.tab_today, R.string.tab_calendar, R.string.tab_settings,
                R.string.period_start, R.string.period_end, R.string.local_only_notice,
                R.string.guide_note, R.string.date_md_e_pattern,
            )) {
                assertTrue("non-blank resource for $tag", c.getString(id).isNotBlank())
            }
            // v1.0.5: 앱 버전 라벨은 10개 언어 모두 같다
            assertEquals("app_version_label for $tag", "v1.0.5", c.getString(R.string.app_version_label))
            // v1.0.2: 복약 알림 전용 문자열이 10개 언어 모두에서 제거되었다
            for (removed in listOf(
                "pill_reminder_title", "pill_disclaimer", "today_pill_title",
                "pill_channel_name", "toast_pill_on", "pill_default_title",
            )) {
                assertEquals(
                    "removed resource $removed for $tag",
                    0,
                    c.resources.getIdentifier(removed, "string", c.packageName),
                )
            }
            // 각 언어 문구가 서로 달라 실제 번역이 들어 있는지 확인(영어 기본값과 중복 아님)
            if (tag != "en") {
                assertTrue("translated tab_today for $tag", c.getString(R.string.tab_today) != "Today")
                assertTrue("translated period_start for $tag", c.getString(R.string.period_start) != "Start period")
            }
        }
        // 기본 리소스(영어)와 일치하는 한국어 문구가 새지 않았는지 확인
        val en = localized("en")
        val ja = localized("ja")
        assertEquals("Simple Period Tracker", en.getString(R.string.app_name))
        assertEquals("生理開始", ja.getString(R.string.period_start))
        assertEquals("生理終了", ja.getString(R.string.period_end))
    }

    @Test
    fun localesConfig_listsAllTenSupportedLanguages() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val parser = ctx.resources.getXml(R.xml.locales_config)
        val tags = ArrayList<String>()
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "locale") {
                parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")?.let { tags.add(it) }
            }
            event = parser.next()
        }
        assertEquals(10, tags.size)
        assertTrue(tags.containsAll(listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")))
    }

    @Test
    fun englishAndKoreanDatePatterns_coverAllLocales() {
        // 10개 로케일 모두 날짜 패턴이 비어 있지 않고, 연도·월이 들어간다
        for (tag in listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")) {
            val c = localized(tag)
            val pattern = c.getString(R.string.month_title_pattern)
            assertTrue("month_title_pattern for $tag", pattern.contains("y") && pattern.contains("M"))
            val md = c.getString(R.string.date_md_e_pattern)
            assertTrue("date_md_e_pattern for $tag", md.contains("d") && md.contains("M"))
        }
    }
}
