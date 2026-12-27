package com.mycycle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/** 복약 알림 계산 로직 검증 — 기기 언어 리소스(한국어)를 읽도록 Robolectric ko 환경에서 실행한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class PillCalculatorTest {

    private val kst = TimeZone.getTimeZone("Asia/Seoul")
    private val zone = ZoneId.of("Asia/Seoul")

    private fun epoch(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun timeAndEffectiveText_defaultAndPrivacy() {
        val s = PillSettings()
        assertEquals("21:00", PillCalculator.timeText(s))
        assertEquals("약 먹을 시간입니다", PillCalculator.effectiveTitle(s))
        assertEquals("오늘의 기록도 함께 챙겨 보세요", PillCalculator.effectiveBody(s))

        val custom = s.copy(title = "잊지마세요! 여자 몸을 지켜주는 약", body = "오늘도 챙겨 드세요")
        assertEquals("잊지마세요! 여자 몸을 지켜주는 약", PillCalculator.effectiveTitle(custom))
        assertEquals("오늘도 챙겨 드세요", PillCalculator.effectiveBody(custom))

        val privacy = custom.copy(privacyMode = true)
        assertEquals("오늘의 일정 알림", PillCalculator.effectiveTitle(privacy))
        assertEquals("알림을 눌러 자세히 확인하세요", PillCalculator.effectiveBody(privacy))

        // 빈 문자열은 기본값으로 대체
        val blank = s.copy(title = "  ", body = "")
        assertEquals("약 먹을 시간입니다", PillCalculator.effectiveTitle(blank))
        assertEquals("오늘의 기록도 함께 챙겨 보세요", PillCalculator.effectiveBody(blank))
    }

    @Test
    fun nextTriggerMillis_sameDayOrNextDay() {
        val s = PillSettings(hour = 21, minute = 0)
        val morning = epoch(2026, 12, 27, 14, 0)
        assertEquals(epoch(2026, 12, 27, 21, 0), PillCalculator.nextTriggerMillis(s, morning, kst))

        // 정확히 21:00이면 다음 날 21:00
        val exact = epoch(2026, 12, 27, 21, 0)
        assertEquals(epoch(2026, 12, 28, 21, 0), PillCalculator.nextTriggerMillis(s, exact, kst))

        // 21:00이 지났으면 내일
        val later = epoch(2026, 12, 27, 22, 30)
        assertEquals(epoch(2026, 12, 28, 21, 0), PillCalculator.nextTriggerMillis(s, later, kst))

        // 자정 직전 알림
        val s2 = PillSettings(hour = 0, minute = 5)
        assertEquals(epoch(2026, 12, 28, 0, 5), PillCalculator.nextTriggerMillis(s2, later, kst))

        // 연말 경계
        val dec31 = epoch(2026, 12, 31, 23, 0)
        assertEquals(epoch(2027, 1, 1, 21, 0), PillCalculator.nextTriggerMillis(s, dec31, kst))
    }

    @Test
    fun packStatus_pillAndRestDays() {
        val base = PillSettings(packEnabled = true, pillDays = 21, restDays = 7, packStartDate = LocalDate.parse("2026-12-20"))
        // 시작일 = 복용 1일차
        assertEquals(PillPackStatus(true, 1, 21), PillCalculator.packStatus(LocalDate.parse("2026-12-20"), base))
        // 8일차
        val d8 = PillCalculator.packStatus(LocalDate.parse("2026-12-27"), base)!!
        assertEquals(true, d8.isPillDay)
        assertEquals(8, d8.day)
        assertEquals("복용 8일차 / 21일", d8.label)
        // 복용 21일차
        assertEquals("복용 21일차 / 21일", PillCalculator.packStatus(LocalDate.parse("2027-01-09"), base)!!.label)
        // 휴약 1일차
        val r1 = PillCalculator.packStatus(LocalDate.parse("2027-01-10"), base)!!
        assertEquals(false, r1.isPillDay)
        assertEquals("휴약 1일차 / 7일", r1.label)
        // 주기 다음 복용 1일차
        assertEquals("복용 1일차 / 21일", PillCalculator.packStatus(LocalDate.parse("2027-01-17"), base)!!.label)

        // 꺼져 있으면 null
        assertNull(PillCalculator.packStatus(LocalDate.parse("2026-12-27"), base.copy(packEnabled = false)))
        // 휴약 0일이면 항상 복용일
        val noRest = base.copy(restDays = 0)
        assertEquals("복용 1일차 / 21일", PillCalculator.packStatus(LocalDate.parse("2027-01-10"), noRest)!!.label)
        assertTrue(PillCalculator.packStatus(LocalDate.parse("2027-01-10"), noRest)!!.isPillDay)
    }
}
