package com.mycycle.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.TimeZone

/**
 * 복약 알림(약 먹을 시간) 설정. 모든 값은 기기 내부에만 저장된다.
 * - 알림은 매일 같은 시각에 울린다(기본 21:00).
 * - 복용·휴약 주기는 선택 사항으로, 오늘 탭·설정 탭에 현재 위치를 표시하는 용도다.
 * - title/body 가 비어 있으면 기기 언어의 기본 문구(R.string.pill_default_title / body)를 쓴다.
 */
data class PillSettings(
    val enabled: Boolean = false,
    val hour: Int = 21,
    val minute: Int = 0,
    val title: String = DEFAULT_TITLE,
    val body: String = DEFAULT_BODY,
    /** 켜면 잠금화면·알림에 제목·문구 대신 단순 문구(R.string.pill_privacy_notif_title / body)를 표시한다. */
    val privacyMode: Boolean = false,
    /** 복용 N일 / 휴약 M일 주기를 오늘 탭에 표시할지 여부(알림 자체는 매일 울림). */
    val packEnabled: Boolean = false,
    val pillDays: Int = 21,
    val restDays: Int = 7,
    /** 복용 주기 시작일(복용 1일차). 복용·휴약 주기를 켤 때 오늘로 설정된다. */
    val packStartDate: LocalDate? = null,
) {
    companion object {
        /** 빈 문자열 = 기본 문구(기기 언어 리소스) 사용 표시 */
        const val DEFAULT_TITLE = ""
        const val DEFAULT_BODY = ""
        const val MIN_PILL_DAYS = 1
        const val MAX_PILL_DAYS = 90
        const val MIN_REST_DAYS = 0
        const val MAX_REST_DAYS = 30
        const val MAX_TITLE_LEN = 40
        const val MAX_BODY_LEN = 80

        fun defaultTitle(): String = AppLocale.get(R.string.pill_default_title)
        fun defaultBody(): String = AppLocale.get(R.string.pill_default_body)
        fun privacyTitle(): String = AppLocale.get(R.string.pill_privacy_notif_title)
        fun privacyBody(): String = AppLocale.get(R.string.pill_privacy_notif_body)
    }
}

data class PillPackStatus(
    val isPillDay: Boolean,
    val day: Int,
    val totalDays: Int,
) {
    val label: String
        get() = if (isPillDay) AppLocale.get(R.string.pill_pack_pill_day, day, totalDays)
        else AppLocale.get(R.string.pill_pack_rest_day, day, totalDays)
}

/** 복약 알림 계산 로직(순수 함수 — Android 의존성 없음). */
object PillCalculator {

    fun formatTime(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    fun timeText(settings: PillSettings): String = formatTime(settings.hour, settings.minute)

    /** 설정된 제목(비어 있으면 기기 언어의 기본 제목). 개인정보 보호 모드는 적용 전 값. */
    fun displayTitle(settings: PillSettings): String =
        settings.title.trim().ifBlank { PillSettings.defaultTitle() }

    /** 설정된 문구(비어 있으면 기기 언어의 기본 문구). 개인정보 보호 모드는 적용 전 값. */
    fun displayBody(settings: PillSettings): String =
        settings.body.trim().ifBlank { PillSettings.defaultBody() }

    /** 잠금화면·알림에 실제로 보이는 제목 */
    fun effectiveTitle(settings: PillSettings): String =
        if (settings.privacyMode) PillSettings.privacyTitle() else displayTitle(settings)

    /** 잠금화면·알림에 실제로 보이는 문구 */
    fun effectiveBody(settings: PillSettings): String =
        if (settings.privacyMode) PillSettings.privacyBody() else displayBody(settings)

    /**
     * 지금(nowMillis) 이후에 처음 도래하는 알림 시각. 오늘의 시각이 이미 지났으면 내일로 넘긴다.
     */
    fun nextTriggerMillis(settings: PillSettings, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val zoneId: ZoneId = zone.toZoneId()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val hour = settings.hour.coerceIn(0, 23)
        val minute = settings.minute.coerceIn(0, 59)
        var candidate = now.toLocalDate().atTime(hour, minute).atZone(zoneId)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }

    /** 복용·휴약 주기를 켰을 때 오늘의 위치. 꺼져 있거나 시작일이 없으면 null. */
    fun packStatus(today: LocalDate, settings: PillSettings): PillPackStatus? {
        if (!settings.packEnabled) return null
        val start = settings.packStartDate ?: return null
        val pillDays = settings.pillDays.coerceIn(PillSettings.MIN_PILL_DAYS, PillSettings.MAX_PILL_DAYS)
        val restDays = settings.restDays.coerceIn(PillSettings.MIN_REST_DAYS, PillSettings.MAX_REST_DAYS)
        val elapsed = ChronoUnit.DAYS.between(start, today).toInt()
        if (restDays == 0) {
            val idx = Math.floorMod(elapsed, pillDays)
            return PillPackStatus(true, idx + 1, pillDays)
        }
        val cycle = pillDays + restDays
        val idx = Math.floorMod(elapsed, cycle)
        return if (idx < pillDays) PillPackStatus(true, idx + 1, pillDays)
        else PillPackStatus(false, idx - pillDays + 1, restDays)
    }
}
