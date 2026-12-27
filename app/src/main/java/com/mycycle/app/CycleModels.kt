package com.mycycle.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 테스트에서 '오늘'을 고정할 수 있는 시계. 실제 앱에서는 기기 날짜를 쓴다. */
object Clock {
    @Volatile
    var todayOverride: LocalDate? = null

    fun today(): LocalDate = todayOverride ?: LocalDate.now()
}

/** 생리 기록 한 건. end가 null이면 아직 진행 중인 생리다. */
data class PeriodRecord(
    val id: String,
    val start: LocalDate,
    val end: LocalDate? = null,
) {
    val ongoing: Boolean get() = end == null

    /** 진행 중인 생리는 시작일부터 오늘까지를 생리일로 본다. */
    fun coveredEnd(today: LocalDate): LocalDate = end ?: maxOf(start, today)

    fun covers(date: LocalDate, today: LocalDate): Boolean {
        val e = coveredEnd(today)
        return !date.isBefore(start) && !date.isAfter(e)
    }

    fun durationDays(today: LocalDate): Int =
        (ChronoUnit.DAYS.between(start, coveredEnd(today)).toInt() + 1).coerceAtLeast(1)

    fun dayIndexOf(date: LocalDate): Int =
        ChronoUnit.DAYS.between(start, date).toInt() + 1
}

data class CycleSettings(
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    /** true면 기록이 2개 이상일 때 실제 시작 간격의 평균을 주기 길이에 자동 반영한다. */
    val autoAverage: Boolean = true,
) {
    companion object {
        const val MIN_CYCLE = 20
        const val MAX_CYCLE = 45
        const val MIN_PERIOD = 2
        const val MAX_PERIOD = 10
    }
}

data class CycleData(
    val records: List<PeriodRecord> = emptyList(),
    val settings: CycleSettings = CycleSettings(),
    /** 복약 알림 설정(기기 내부에만 저장) */
    val pill: PillSettings = PillSettings(),
    /** 복용 완료 체크한 날짜들(ISO yyyy-MM-dd 문자열, 기기 내부에만 저장) */
    val pillTakenDates: Set<String> = emptySet(),
) {
    val sortedRecords: List<PeriodRecord> get() = records.sortedBy { it.start }

    fun isPillTaken(date: LocalDate): Boolean = date.toString() in pillTakenDates

    fun ongoingRecord(today: LocalDate): PeriodRecord? =
        records.filter { it.ongoing && !it.start.isAfter(today) }.maxByOrNull { it.start }

    fun recordCovering(date: LocalDate, today: LocalDate): PeriodRecord? =
        records.filter { it.covers(date, today) }.maxByOrNull { it.start }
}

enum class DayType { NORMAL, PERIOD, FERTILE, OVULATION, PREDICTED_PERIOD }

/** 다음 생리와 배란·가임기 예측 결과. */
data class CyclePrediction(
    val anchorStart: LocalDate,
    val effectiveCycle: Int,
    val effectivePeriod: Int,
    val nextPeriodStart: LocalDate,
    val predictedPeriodEnd: LocalDate,
    val ovulation: LocalDate,
    val fertileStart: LocalDate,
    val fertileEnd: LocalDate,
    val daysUntilNext: Long,
    val cycleDayIndex: Int,
    val autoAverageCycle: Int?,
    val autoApplied: Boolean,
)

/** 특정 날짜의 상태(배지·설명). */
data class DayStatus(
    val type: DayType,
    val badge: String,
    val detail: String,
)

data class RecordOpResult(
    val records: List<PeriodRecord>,
    val error: String? = null,
) {
    val ok: Boolean get() = error == null
}

// ───────────────────────── 날짜 표기 도우미 ─────────────────────────

val KO_DAYS = listOf("일", "월", "화", "수", "목", "금", "토")

/** 일요일 = 0 … 토요일 = 6 */
fun LocalDate.koDayIndex(): Int = dayOfWeek.value % 7

fun LocalDate.koDay(): String = KO_DAYS[koDayIndex()]

/** 예: 12월 27일 (일) */
fun LocalDate.mdE(): String = "${monthValue}월 ${dayOfMonth}일 (${koDay()})"

/** 예: 12월 27일 일 */
fun LocalDate.headerDate(): String = "${monthValue}월 ${dayOfMonth}일 ${koDay()}"

/** 예: 2026년 12월 27일 (일) */
fun LocalDate.fullKo(): String = "${year}년 ${monthValue}월 ${dayOfMonth}일 (${koDay()})"

/** 예: 12.18 */
fun LocalDate.mdd(): String = "%d.%02d".format(monthValue, dayOfMonth)

fun rangeText(start: LocalDate, end: LocalDate?): String =
    if (end == null) "${start.mdd()}–진행 중" else "${start.mdd()}–${end.mdd()}"

/** 예: 12월 – 1월 (같은 달이면 12월) */
fun weekMonthLabel(weekStart: LocalDate): String {
    val weekEnd = weekStart.plusDays(6)
    return if (weekStart.monthValue == weekEnd.monthValue) "${weekStart.monthValue}월"
    else "${weekStart.monthValue}월 – ${weekEnd.monthValue}월"
}

/** 예: 2026년 12월 */
fun monthTitle(month: java.time.YearMonth): String = "${month.year}년 ${month.monthValue}월"

fun ddayText(daysUntil: Long): String = when {
    daysUntil > 0 -> "D-$daysUntil"
    daysUntil == 0L -> "D-DAY"
    else -> "D+${-daysUntil}"
}
