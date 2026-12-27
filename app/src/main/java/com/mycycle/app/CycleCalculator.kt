package com.mycycle.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * 생리 주기 계산 로직(순수 함수 모음 — Android 의존성 없음).
 *
 * 계산 기준
 * - 다음 생리 예정일 = 마지막 생리 시작일 + 평균 주기 길이
 * - 배란일 = 다음 생리 예정일 − 14일
 * - 가임기 = 배란일 − 5일 ~ 배란일 + 1일
 * - 기록이 2개 이상이고 자동 반영이 켜져 있으면 실제 시작 간격의 평균을 주기 길이로 쓴다.
 */
object CycleCalculator {

    private const val LUTEAL_DAYS = 14L
    private const val FERTILE_BEFORE = 5L
    private const val FERTILE_AFTER = 1L
    private const val MIN_PLAUSIBLE_INTERVAL = 15L
    private const val MAX_PLAUSIBLE_INTERVAL = 60L

    /** 기록이 2개 이상일 때 실제 시작 간격의 평균(반올림). 기록이 부족하거나 간격이 비정상이면 null. */
    fun autoAverageCycle(records: List<PeriodRecord>): Int? {
        val starts = records.map { it.start }.distinct().sorted()
        if (starts.size < 2) return null
        val intervals = starts.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }
            .filter { it in MIN_PLAUSIBLE_INTERVAL..MAX_PLAUSIBLE_INTERVAL }
        if (intervals.isEmpty()) return null
        return intervals.average().roundToInt().coerceIn(CycleSettings.MIN_CYCLE, CycleSettings.MAX_CYCLE)
    }

    /** 실제로 계산에 쓰는 주기 길이(일). */
    fun effectiveCycle(records: List<PeriodRecord>, settings: CycleSettings): Int {
        val auto = autoAverageCycle(records)
        return if (settings.autoAverage && auto != null) auto
        else settings.cycleLength.coerceIn(CycleSettings.MIN_CYCLE, CycleSettings.MAX_CYCLE)
    }

    /** 기록이 없으면 null. */
    fun predict(records: List<PeriodRecord>, settings: CycleSettings, today: LocalDate): CyclePrediction? {
        val latest = records.maxByOrNull { it.start } ?: return null
        val auto = autoAverageCycle(records)
        val cycle = effectiveCycle(records, settings)
        val period = settings.periodLength.coerceIn(CycleSettings.MIN_PERIOD, CycleSettings.MAX_PERIOD)
        val nextStart = latest.start.plusDays(cycle.toLong())
        val ovulation = nextStart.minusDays(LUTEAL_DAYS)
        val fertileStart = ovulation.minusDays(FERTILE_BEFORE)
        val fertileEnd = ovulation.plusDays(FERTILE_AFTER)
        val daysUntil = ChronoUnit.DAYS.between(today, nextStart)
        val cycleDayIndex = ChronoUnit.DAYS.between(latest.start, today).toInt().coerceAtLeast(0)
        return CyclePrediction(
            anchorStart = latest.start,
            effectiveCycle = cycle,
            effectivePeriod = period,
            nextPeriodStart = nextStart,
            predictedPeriodEnd = nextStart.plusDays((period - 1).toLong()),
            ovulation = ovulation,
            fertileStart = fertileStart,
            fertileEnd = fertileEnd,
            daysUntilNext = daysUntil,
            cycleDayIndex = cycleDayIndex,
            autoAverageCycle = auto,
            autoApplied = settings.autoAverage && auto != null,
        )
    }

    /** 날짜 하나의 분류. 실제 생리 > 예정 생리 > 배란일 > 가임기 > 보통 순으로 우선한다. */
    fun dayType(
        date: LocalDate,
        today: LocalDate,
        records: List<PeriodRecord>,
        settings: CycleSettings,
    ): DayType {
        if (records.isEmpty()) return DayType.NORMAL
        if (records.any { it.covers(date, today) }) return DayType.PERIOD
        val p = predict(records, settings, today) ?: return DayType.NORMAL
        if (!date.isBefore(p.nextPeriodStart) && !date.isAfter(p.predictedPeriodEnd)) return DayType.PREDICTED_PERIOD
        if (date == p.ovulation) return DayType.OVULATION
        if (!date.isBefore(p.fertileStart) && !date.isAfter(p.fertileEnd)) return DayType.FERTILE
        return DayType.NORMAL
    }

    /** 오늘(또는 선택 날짜)의 배지와 설명. */
    fun status(
        date: LocalDate,
        today: LocalDate,
        records: List<PeriodRecord>,
        settings: CycleSettings,
    ): DayStatus {
        if (records.isEmpty()) {
            return DayStatus(
                DayType.NORMAL,
                AppLocale.get(R.string.badge_no_record),
                AppLocale.get(R.string.status_no_record_detail),
                BadgeTone.NEUTRAL,
            )
        }
        val type = dayType(date, today, records, settings)
        val p = predict(records, settings, today)!!
        val isToday = date == today
        val record = records.filter { it.covers(date, today) }.maxByOrNull { it.start }
        return when (type) {
            DayType.PERIOD -> {
                val dayNo = record?.dayIndexOf(date) ?: 1
                // 진행 중인 생리 기록이 오늘을 포함할 때만 '생리 중', 종료된 기록(오늘이 마지막 날 포함)은 '생리일'
                val badge = if (isToday && record?.ongoing == true) {
                    AppLocale.get(R.string.badge_period_ongoing)
                } else {
                    AppLocale.get(R.string.badge_period_day)
                }
                DayStatus(type, badge, AppLocale.get(R.string.status_period_detail, dayNo), BadgeTone.ROSE)
            }
            DayType.PREDICTED_PERIOD -> {
                val dayNo = ChronoUnit.DAYS.between(p.nextPeriodStart, date).toInt() + 1
                DayStatus(
                    type,
                    AppLocale.get(R.string.badge_predicted_period),
                    AppLocale.get(R.string.status_predicted_detail, dayNo),
                    BadgeTone.ROSE,
                )
            }
            DayType.OVULATION -> DayStatus(
                type,
                AppLocale.get(R.string.badge_ovulation),
                AppLocale.get(R.string.status_ovulation_detail),
                BadgeTone.MINT,
            )
            DayType.FERTILE -> DayStatus(
                type,
                AppLocale.get(R.string.badge_fertile),
                AppLocale.get(R.string.status_fertile_detail, p.ovulation.mdE()),
                BadgeTone.MINT,
            )
            DayType.NORMAL -> {
                if (isToday && today.isAfter(p.predictedPeriodEnd)) {
                    val late = ChronoUnit.DAYS.between(p.predictedPeriodEnd, today).toInt()
                    DayStatus(
                        type,
                        AppLocale.get(R.string.badge_overdue),
                        AppLocale.quantity(R.plurals.overdue_days, late, late),
                        BadgeTone.AMBER,
                    )
                } else if (isToday) {
                    DayStatus(
                        type,
                        AppLocale.get(R.string.badge_normal),
                        AppLocale.get(R.string.status_normal_until, ddayText(p.daysUntilNext)),
                        BadgeTone.NEUTRAL,
                    )
                } else {
                    DayStatus(
                        type,
                        AppLocale.get(R.string.badge_normal),
                        AppLocale.get(R.string.status_normal_not_fertile),
                        BadgeTone.NEUTRAL,
                    )
                }
            }
        }
    }

    // ───────────────────────── 생리 시작 / 종료 ─────────────────────────

    /** 선택한 날짜에 '생리 시작'을 누를 수 있는지. 미래 날짜·기록이 있는 날·진행 중인 생리가 있을 때는 불가. */
    fun canStartPeriod(selectedDate: LocalDate, today: LocalDate, records: List<PeriodRecord>): Boolean {
        if (selectedDate.isAfter(today)) return false
        if (records.any { it.covers(selectedDate, today) }) return false
        return records.none { it.ongoing && !it.start.isAfter(today) }
    }

    /** 선택한 날짜에 '생리 종료'를 누를 수 있는지. 진행 중인 생리가 있고 선택 날짜가 시작일~오늘 사이일 때만 가능. */
    fun canEndPeriod(selectedDate: LocalDate, today: LocalDate, records: List<PeriodRecord>): Boolean {
        val ongoing = records.filter { it.ongoing && !it.start.isAfter(today) }.maxByOrNull { it.start } ?: return false
        return !selectedDate.isBefore(ongoing.start) && !selectedDate.isAfter(today)
    }

    fun startPeriod(records: List<PeriodRecord>, selectedDate: LocalDate, today: LocalDate): List<PeriodRecord> {
        if (!canStartPeriod(selectedDate, today, records)) return records
        val id = newId(records, selectedDate)
        return (records + PeriodRecord(id, selectedDate, null)).sortedBy { it.start }
    }

    fun endPeriod(records: List<PeriodRecord>, selectedDate: LocalDate, today: LocalDate): List<PeriodRecord> {
        val ongoing = records.filter { it.ongoing && !it.start.isAfter(today) }.maxByOrNull { it.start } ?: return records
        if (!canEndPeriod(selectedDate, today, records)) return records
        return records.map {
            if (it.id == ongoing.id) it.copy(end = selectedDate) else it
        }.sortedBy { it.start }
    }

    // ───────────────────────── 기록 추가 / 수정 / 삭제 ─────────────────────────

    /**
     * 기록을 추가하거나(editingId == null) 수정한다(editingId != null).
     * 검증에 실패하면 원래 기록과 오류 메시지를 돌려준다.
     */
    fun saveRecord(
        records: List<PeriodRecord>,
        start: LocalDate,
        end: LocalDate?,
        today: LocalDate,
        editingId: String? = null,
    ): RecordOpResult {
        if (start.isAfter(today)) return RecordOpResult(records, AppLocale.get(R.string.err_start_future))
        if (end != null) {
            if (end.isBefore(start)) return RecordOpResult(records, AppLocale.get(R.string.err_end_before_start))
            if (end.isAfter(today)) return RecordOpResult(records, AppLocale.get(R.string.err_end_future))
            val days = ChronoUnit.DAYS.between(start, end) + 1
            if (days > 20) return RecordOpResult(records, AppLocale.get(R.string.err_period_too_long))
        }
        val others = records.filter { it.id != editingId }
        if (end == null && others.any { it.ongoing && !it.start.isAfter(today) }) {
            return RecordOpResult(records, AppLocale.get(R.string.err_ongoing_exists))
        }
        val newStart = start
        val newEnd = end ?: maxOf(start, today)
        for (o in others) {
            val oEnd = o.coveredEnd(today)
            val overlaps = !newEnd.isBefore(o.start) && !oEnd.isBefore(newStart)
            if (overlaps) return RecordOpResult(records, AppLocale.get(R.string.err_overlap))
        }
        val id = editingId ?: newId(records, start)
        val updated = others + PeriodRecord(id, start, end)
        return RecordOpResult(updated.sortedBy { it.start }, null)
    }

    fun updateRecord(
        records: List<PeriodRecord>,
        id: String,
        start: LocalDate,
        end: LocalDate?,
        today: LocalDate,
    ): RecordOpResult = saveRecord(records, start, end, today, editingId = id)

    fun deleteRecord(records: List<PeriodRecord>, id: String): List<PeriodRecord> =
        records.filter { it.id != id }.sortedBy { it.start }

    private fun newId(records: List<PeriodRecord>, start: LocalDate): String {
        val base = "p${start.toEpochDay()}"
        if (records.none { it.id == base }) return base
        var i = 1
        while (records.any { it.id == "$base-$i" }) i++
        return "$base-$i"
    }
}
