package com.mycycle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 순수 계산 로직 검증 — 기기 언어 리소스(한국어)를 읽도록 Robolectric ko 환경에서 실행한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class CycleCalculatorTest {

    private val today = LocalDate.of(2026, 12, 27)
    private val settings = CycleSettings()

    private fun rec(id: String, s: String, e: String?) = PeriodRecord(id, LocalDate.parse(s), e?.let { LocalDate.parse(it) })

    @Test
    fun predictionFromSingleRecord_dDayOvulationFertile() {
        val records = listOf(rec("a", "2026-12-18", "2026-12-23"))
        val p = CycleCalculator.predict(records, settings, today)!!
        assertEquals(28, p.effectiveCycle)
        assertEquals(5, p.effectivePeriod)
        assertEquals(LocalDate.of(2027, 1, 15), p.nextPeriodStart)
        assertEquals(LocalDate.of(2027, 1, 19), p.predictedPeriodEnd)
        assertEquals(LocalDate.of(2027, 1, 1), p.ovulation)
        assertEquals(LocalDate.of(2026, 12, 27), p.fertileStart)
        assertEquals(LocalDate.of(2027, 1, 2), p.fertileEnd)
        assertEquals(19L, p.daysUntilNext)
        assertEquals("D-19", ddayText(p.daysUntilNext))
        assertFalse(p.autoApplied)
        assertNull(p.autoAverageCycle)

        val st = CycleCalculator.status(today, today, records, settings)
        assertEquals(DayType.FERTILE, st.type)
        assertEquals("임신 가능성 높음", st.badge)
    }

    @Test
    fun dayTypesAcrossCycle() {
        val records = listOf(rec("a", "2026-12-18", "2026-12-23"))
        assertEquals(DayType.PERIOD, CycleCalculator.dayType(LocalDate.parse("2026-12-20"), today, records, settings))
        assertEquals(DayType.FERTILE, CycleCalculator.dayType(LocalDate.parse("2026-12-27"), today, records, settings))
        assertEquals(DayType.OVULATION, CycleCalculator.dayType(LocalDate.parse("2027-01-01"), today, records, settings))
        assertEquals(DayType.FERTILE, CycleCalculator.dayType(LocalDate.parse("2027-01-02"), today, records, settings))
        assertEquals(DayType.NORMAL, CycleCalculator.dayType(LocalDate.parse("2027-01-03"), today, records, settings))
        assertEquals(DayType.PREDICTED_PERIOD, CycleCalculator.dayType(LocalDate.parse("2027-01-15"), today, records, settings))
        assertEquals(DayType.PREDICTED_PERIOD, CycleCalculator.dayType(LocalDate.parse("2027-01-19"), today, records, settings))
        assertEquals(DayType.NORMAL, CycleCalculator.dayType(LocalDate.parse("2027-01-20"), today, records, settings))
        assertEquals("배란 예정일", CycleCalculator.status(LocalDate.parse("2027-01-01"), today, records, settings).badge)
        assertEquals("생리 예정일", CycleCalculator.status(LocalDate.parse("2027-01-15"), today, records, settings).badge)
    }

    @Test
    fun emptyRecords_hasNoPrediction() {
        assertNull(CycleCalculator.predict(emptyList(), settings, today))
        val st = CycleCalculator.status(today, today, emptyList(), settings)
        assertEquals("기록 없음", st.badge)
        assertEquals(DayType.NORMAL, CycleCalculator.dayType(today, today, emptyList(), settings))
    }

    @Test
    fun autoAverageCycle_computedFromIntervalsAndApplied() {
        val records = listOf(
            rec("a", "2026-10-01", "2026-10-05"),
            rec("b", "2026-10-30", "2026-11-03"), // 29일 간격
            rec("c", "2026-11-28", "2026-12-02"), // 29일 간격
        )
        assertEquals(29, CycleCalculator.autoAverageCycle(records))
        val autoOn = CycleCalculator.predict(records, settings.copy(autoAverage = true), today)!!
        assertEquals(29, autoOn.effectiveCycle)
        assertTrue(autoOn.autoApplied)
        assertEquals(LocalDate.of(2026, 12, 27), autoOn.nextPeriodStart) // 11/28 + 29
        assertEquals(0L, autoOn.daysUntilNext)
        assertEquals("D-DAY", ddayText(autoOn.daysUntilNext))

        val autoOff = CycleCalculator.predict(records, settings.copy(autoAverage = false, cycleLength = 30), today)!!
        assertEquals(30, autoOff.effectiveCycle)
        assertFalse(autoOff.autoApplied)
        assertEquals(LocalDate.of(2026, 12, 28), autoOff.nextPeriodStart)
    }

    @Test
    fun autoAverageCycle_singleRecordOrOddIntervals() {
        assertNull(CycleCalculator.autoAverageCycle(listOf(rec("a", "2026-12-18", "2026-12-23"))))
        // 간격 8일은 비정상 범위라 무시
        val odd = listOf(rec("a", "2026-12-18", "2026-12-23"), rec("b", "2026-12-26", "2026-12-27"))
        assertNull(CycleCalculator.autoAverageCycle(odd))
        assertEquals(28, CycleCalculator.effectiveCycle(odd, settings.copy(autoAverage = true)))
    }

    @Test
    fun overdue_showsLateBadge() {
        val records = listOf(rec("a", "2026-11-18", "2026-11-23"))
        val p = CycleCalculator.predict(records, settings, today)!!
        assertEquals(LocalDate.of(2026, 12, 16), p.nextPeriodStart)
        assertEquals(-11L, p.daysUntilNext)
        assertEquals("D+11", ddayText(p.daysUntilNext))
        val st = CycleCalculator.status(today, today, records, settings)
        assertEquals("예정일 지남", st.badge)
        assertEquals(DayType.NORMAL, st.type)
    }

    @Test
    fun ongoingPeriod_marksDaysThroughTodayAndShowsPeriodBadge() {
        val records = listOf(rec("a", "2026-12-25", null))
        assertTrue(records[0].covers(LocalDate.parse("2026-12-27"), today))
        assertEquals(3, records[0].durationDays(today))
        val st = CycleCalculator.status(today, today, records, settings)
        assertEquals(DayType.PERIOD, st.type)
        assertEquals("생리 중", st.badge)
        val p = CycleCalculator.predict(records, settings, today)!!
        assertEquals(LocalDate.of(2027, 1, 22), p.nextPeriodStart) // 12/25 + 28
        assertEquals(26L, p.daysUntilNext)
    }

    @Test
    fun startAndEndPeriod_validityAndStateChanges() {
        var records = emptyList<PeriodRecord>()
        assertTrue(CycleCalculator.canStartPeriod(today, today, records))
        assertFalse(CycleCalculator.canEndPeriod(today, today, records))
        assertFalse(CycleCalculator.canStartPeriod(today.plusDays(1), today, records)) // 미래 불가

        records = CycleCalculator.startPeriod(records, today.minusDays(1), today)
        assertEquals(1, records.size)
        assertTrue(records[0].ongoing)
        assertEquals(today.minusDays(1), records[0].start)
        // 진행 중에는 새로 시작 불가, 종료는 시작일~오늘만 가능
        assertFalse(CycleCalculator.canStartPeriod(today, today, records))
        assertFalse(CycleCalculator.canEndPeriod(today.minusDays(2), today, records))
        assertTrue(CycleCalculator.canEndPeriod(today, today, records))
        assertTrue(CycleCalculator.canEndPeriod(today.minusDays(1), today, records))

        records = CycleCalculator.endPeriod(records, today.minusDays(1), today)
        assertEquals(today.minusDays(1), records[0].end)
        assertFalse(records[0].ongoing)
        assertFalse(CycleCalculator.canEndPeriod(today, today, records))
        assertTrue(CycleCalculator.canStartPeriod(today, today, records)) // 오늘은 아직 기록 없음
        // 기록이 있는 날은 시작 불가
        assertFalse(CycleCalculator.canStartPeriod(today.minusDays(1), today, records))
    }

    @Test
    fun saveRecord_addUpdateDeleteAndValidation() {
        var records = listOf(rec("a", "2026-12-18", "2026-12-23"))
        // 겹치는 기록 거부
        var res = CycleCalculator.saveRecord(records, LocalDate.parse("2026-12-22"), LocalDate.parse("2026-12-25"), today)
        assertFalse(res.ok)
        assertNotNull(res.error)
        // 종료일 < 시작일 거부
        res = CycleCalculator.saveRecord(records, LocalDate.parse("2026-12-25"), LocalDate.parse("2026-12-24"), today)
        assertFalse(res.ok)
        // 미래 시작일 거부
        res = CycleCalculator.saveRecord(records, today.plusDays(1), null, today)
        assertFalse(res.ok)
        // 정상 추가
        res = CycleCalculator.saveRecord(records, LocalDate.parse("2026-12-25"), null, today)
        assertTrue(res.ok)
        records = res.records
        assertEquals(2, records.size)
        assertTrue(records.any { it.ongoing && it.start == LocalDate.parse("2026-12-25") })
        // 진행 중이 있을 때 또 다른 진행 중 추가 거부
        val res2 = CycleCalculator.saveRecord(records, LocalDate.parse("2026-12-01"), null, today)
        assertFalse(res2.ok)

        // 수정(같은 기록) — 시작일/종료일 바꾸기
        val ongoing = records.first { it.ongoing }
        val upd = CycleCalculator.updateRecord(records, ongoing.id, LocalDate.parse("2026-12-25"), today, today)
        assertTrue(upd.ok)
        records = upd.records
        assertEquals(2, records.size)
        assertEquals(today, records.first { it.id == ongoing.id }.end)

        // 삭제
        records = CycleCalculator.deleteRecord(records, ongoing.id)
        assertEquals(1, records.size)
        assertEquals("a", records[0].id)
    }
}
