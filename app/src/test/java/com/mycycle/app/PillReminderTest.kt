package com.mycycle.app

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class PillReminderTest {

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

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun launch(): MainActivity {
        ApplicationProvider.getApplicationContext<MyCycleApp>()
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        return act
    }

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    private fun seed(data: CycleData) {
        CycleStore(ctx()).save(data)
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findTag(root.getChildAt(i), tag)?.let { return it }
        }
        return null
    }

    private fun requireTag(act: MainActivity, tag: String): View =
        findTag(act.window.decorView, tag) ?: error("뷰를 찾을 수 없음: $tag")

    private fun clickTag(act: MainActivity, tag: String) {
        requireTag(act, tag).performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun alarmManager(): AlarmManager = ctx().getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun notificationManager(): NotificationManager =
        ctx().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Test
    fun settingsTab_pillCardToggleSchedulesAlarmAndCreatesChannel() {
        val act = launch()
        clickTag(act, "tab_settings")
        assertNotNull(findTag(act.window.decorView, "settings_pill_card"))
        assertFalse((requireTag(act, "pill_switch") as androidx.appcompat.widget.SwitchCompat).isChecked)
        assertEquals("21:00", textOf(act, "pill_time_value"))
        assertEquals("약 먹을 시간입니다", textOf(act, "pill_title_value"))
        assertEquals("오늘의 기록도 함께 챙겨 보세요", textOf(act, "pill_body_value"))
        assertEquals("약 먹을 시간입니다", textOf(act, "pill_preview_title"))
        assertEquals("오늘의 기록도 함께 챙겨 보세요", textOf(act, "pill_preview_body"))
        assertTrue(shadowOf(alarmManager()).scheduledAlarms.isEmpty())

        // 스위치 ON → 저장·채널 생성·알람 예약
        clickTag(act, "pill_switch")
        assertTrue(CycleStore(ctx()).load().pill.enabled)
        assertTrue((requireTag(act, "pill_switch") as androidx.appcompat.widget.SwitchCompat).isChecked)
        assertTrue(textOf(act, "pill_status_text").contains("매일 21:00"))
        val channel = notificationManager().getNotificationChannel(PillReminderScheduler.CHANNEL_ID)
        assertNotNull("pill_reminder 채널 생성", channel)
        assertEquals("복약 알림", channel!!.name.toString())
        assertTrue("알람 예약됨", shadowOf(alarmManager()).scheduledAlarms.isNotEmpty())

        // 스위치 OFF → 예약 취소
        clickTag(act, "pill_switch")
        assertFalse(CycleStore(ctx()).load().pill.enabled)
        assertTrue("알람 취소됨", shadowOf(alarmManager()).scheduledAlarms.isEmpty())
    }

    @Test
    fun settingsTab_timeTitleBodyPrivacyAndPackSettingsPersist() {
        val act = launch()
        clickTag(act, "tab_settings")

        // 시각 변경
        act.setPillTime(7, 30)
        idle()
        assertEquals(7, CycleStore(ctx()).load().pill.hour)
        assertEquals(30, CycleStore(ctx()).load().pill.minute)
        assertEquals("07:30", textOf(act, "pill_time_value"))

        // 스위치 ON → 07:30 안내·알람 예약, 이후 시각 변경 시 알람 재예약
        clickTag(act, "pill_switch")
        assertTrue(textOf(act, "pill_status_text").contains("매일 07:30"))
        assertTrue(shadowOf(alarmManager()).scheduledAlarms.isNotEmpty())
        act.setPillTime(8, 5)
        idle()
        assertEquals("08:05", textOf(act, "pill_time_value"))
        assertTrue(shadowOf(alarmManager()).scheduledAlarms.isNotEmpty())

        // 제목·문구 커스터마이즈
        act.setPillTitle("잊지마세요! 여자 몸을 지켜주는 약")
        act.setPillBody("오늘도 잊지 말고 챙겨 드세요")
        idle()
        assertEquals("잊지마세요! 여자 몸을 지켜주는 약", CycleStore(ctx()).load().pill.title)
        assertEquals("잊지마세요! 여자 몸을 지켜주는 약", textOf(act, "pill_title_value"))
        assertEquals("잊지마세요! 여자 몸을 지켜주는 약", textOf(act, "pill_preview_title"))
        assertEquals("오늘도 잊지 말고 챙겨 드세요", textOf(act, "pill_preview_body"))

        // 개인정보 보호 옵션: 단순 문구
        clickTag(act, "pill_privacy_switch")
        assertTrue(CycleStore(ctx()).load().pill.privacyMode)
        assertEquals("오늘의 일정 알림", textOf(act, "pill_preview_title"))
        assertEquals("알림을 눌러 자세히 확인하세요", textOf(act, "pill_preview_body"))
        // 다시 끄면 원래 제목·문구
        clickTag(act, "pill_privacy_switch")
        assertFalse(CycleStore(ctx()).load().pill.privacyMode)
        assertEquals("잊지마세요! 여자 몸을 지켜주는 약", textOf(act, "pill_preview_title"))

        // 복용·휴약 주기(선택)
        clickTag(act, "pill_pack_switch")
        val pill = CycleStore(ctx()).load().pill
        assertTrue(pill.packEnabled)
        assertEquals(today, pill.packStartDate)
        assertEquals("오늘: 복용 1일차 / 21일", textOf(act, "pill_pack_status"))
        clickTag(act, "pill_days_plus")
        assertEquals("22일", textOf(act, "pill_days_value"))
        assertEquals(22, CycleStore(ctx()).load().pill.pillDays)
        clickTag(act, "pill_days_minus")
        assertEquals("21일", textOf(act, "pill_days_value"))
        clickTag(act, "rest_days_minus")
        assertEquals("6일", textOf(act, "rest_days_value"))
        assertEquals(6, CycleStore(ctx()).load().pill.restDays)
        clickTag(act, "rest_days_plus")
        assertEquals("7일", textOf(act, "rest_days_value"))

        // 시작일을 21일 전으로 옮기면 오늘은 휴약 1일차
        act.data = act.data.copy(pill = act.data.pill.copy(packStartDate = today.minusDays(21)))
        act.render()
        idle()
        assertEquals("오늘: 휴약 1일차 / 7일", textOf(act, "pill_pack_status"))
    }

    @Test
    fun todayTab_takenToggleAndPackStatus_visibleOnlyWhenEnabled() {
        // 꺼져 있으면 오늘 탭 카드 없음
        var act = launch()
        assertNull(findTag(act.window.decorView, "pill_today_card"))

        // 켜져 있으면 카드·복용 완료 체크 표시
        seed(
            CycleData(
                pill = PillSettings(
                    enabled = true, hour = 21, minute = 0,
                    packEnabled = true, pillDays = 21, restDays = 7,
                    packStartDate = LocalDate.parse("2026-12-20"),
                )
            )
        )
        act = launch()
        assertNotNull(findTag(act.window.decorView, "pill_today_card"))
        assertEquals("매일 21:00", textOf(act, "pill_today_time"))
        assertEquals("복용 8일차 / 21일", textOf(act, "pill_today_pack"))
        assertEquals("복용 완료 체크", textOf(act, "btn_taken_today"))
        assertFalse(act.data.isPillTaken(today))

        clickTag(act, "btn_taken_today")
        assertTrue(CycleStore(ctx()).load().isPillTaken(today))
        assertTrue(CycleStore(ctx()).load().pillTakenDates.contains("2026-12-27"))
        assertEquals("✓ 복용 완료", textOf(act, "btn_taken_today"))

        clickTag(act, "btn_taken_today")
        assertFalse(CycleStore(ctx()).load().isPillTaken(today))
        assertEquals("복용 완료 체크", textOf(act, "btn_taken_today"))
    }

    @Test
    fun reminderReceiver_postsNotificationAndSchedulesNext() {
        val app = ctx() as Application
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        seed(
            CycleData(
                pill = PillSettings(
                    enabled = true, hour = 21, minute = 0,
                    title = "약 먹을 시간입니다", body = "오늘의 기록도 함께 챙겨 보세요", privacyMode = false,
                )
            )
        )
        PillReminderReceiver().onReceive(ctx(), Intent(PillReminderScheduler.ACTION_PILL_REMINDER))
        idle()

        val nm = notificationManager()
        val shadowNm = shadowOf(nm)
        assertEquals(1, shadowNm.allNotifications.size)
        val n = shadowNm.allNotifications[0]
        assertEquals(PillReminderScheduler.CHANNEL_ID, n.channelId)
        assertEquals("약 먹을 시간입니다", n.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("오늘의 기록도 함께 챙겨 보세요", n.extras.getString(Notification.EXTRA_TEXT))
        assertNotNull("알림 탭 시 MainActivity 실행 PendingIntent", n.contentIntent)
        val tapIntent = shadowOf(n.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, tapIntent.component?.className)
        assertTrue(tapIntent.getBooleanExtra(PillReminderScheduler.EXTRA_OPEN_PILL, false))
        assertTrue("다음 날 알람 재예약", shadowOf(alarmManager()).scheduledAlarms.isNotEmpty())

        // 개인정보 보호 옵션이 켜지면 단순 문구로 표시
        seed(
            CycleData(
                pill = PillSettings(
                    enabled = true, hour = 21, minute = 0,
                    title = "잊지마세요! 여자 몸을 지켜주는 약", body = "오늘도 챙겨 드세요", privacyMode = true,
                )
            )
        )
        PillReminderScheduler.showNotification(ctx(), CycleStore(ctx()).load().pill)
        idle()
        val privacy = shadowOf(nm).allNotifications.last()
        assertEquals("오늘의 일정 알림", privacy.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("알림을 눌러 자세히 확인하세요", privacy.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun bootReceiver_reschedulesWhenEnabled() {
        seed(CycleData(pill = PillSettings(enabled = true, hour = 21, minute = 0)))
        PillBootReceiver().onReceive(ctx(), Intent(Intent.ACTION_BOOT_COMPLETED))
        idle()
        assertTrue("재부팅 뒤 알람 재등록", shadowOf(alarmManager()).scheduledAlarms.isNotEmpty())

        // 꺼져 있으면 예약하지 않는다(기존 예약 취소 후 확인)
        PillReminderScheduler.cancel(ctx())
        idle()
        assertTrue(shadowOf(alarmManager()).scheduledAlarms.isEmpty())
        seed(CycleData(pill = PillSettings(enabled = false)))
        PillBootReceiver().onReceive(ctx(), Intent(Intent.ACTION_BOOT_COMPLETED))
        idle()
        assertTrue(shadowOf(alarmManager()).scheduledAlarms.isEmpty())
    }

    @Test
    fun settingsTab_pillCardShowsGuidanceDisclaimer() {
        val act = launch()
        clickTag(act, "tab_settings")
        val pillCard = requireTag(act, "settings_pill_card")
        val disclaimer = findTag(pillCard, "pill_disclaimer")
        assertNotNull("복약 알림 카드 안에 안내 문구가 있어야 한다", disclaimer)
        assertEquals(
            "복약 알림은 시각 안내용이에요. 정확한 복용 방법·변경은 의사나 약사와 상담하세요.",
            (disclaimer as TextView).text.toString()
        )
        // 복용·휴약 주기 설정을 켜도 안내 문구는 카드 안에 그대로 남는다
        clickTag(act, "pill_pack_switch")
        assertNotNull(findTag(requireTag(act, "settings_pill_card"), "pill_disclaimer"))
    }

    @Test
    fun notificationTap_opensTodayTab() {
        seed(CycleData(pill = PillSettings(enabled = true)))
        val act = launch()
        clickTag(act, "tab_calendar")
        assertNotNull(findTag(act.window.decorView, "calendar_screen"))
        act.onNewIntent(Intent(ctx(), MainActivity::class.java).putExtra(PillReminderScheduler.EXTRA_OPEN_PILL, true))
        idle()
        assertNotNull(findTag(act.window.decorView, "today_screen"))
    }
}
