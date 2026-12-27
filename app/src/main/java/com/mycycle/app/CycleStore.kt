package com.mycycle.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** 기기 내부 SharedPreferences에만 주기 기록과 설정을 저장한다(외부 전송 없음). */
class CycleStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CycleData {
        val raw = prefs.getString(KEY_DATA, null) ?: return CycleData()
        return try {
            BackupCodec.decode(raw).data ?: CycleData()
        } catch (_: Throwable) {
            CycleData()
        }
    }

    fun save(data: CycleData) {
        prefs.edit().putString(KEY_DATA, BackupCodec.encode(data)).commit()
    }

    fun clear() {
        prefs.edit().remove(KEY_DATA).commit()
    }

    companion object {
        const val PREFS_NAME = "my_cycle_store"
        const val KEY_DATA = "cycle_data_json"
    }
}

data class BackupDecodeResult(val data: CycleData?, val error: String?)

/** JSON 백업 내보내기/가져오기·로컬 저장 공통 직렬화. */
object BackupCodec {
    const val APP_TAG = "my-cycle"
    const val FORMAT_VERSION = 1

    fun encode(data: CycleData, exportedAt: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("app", APP_TAG)
        root.put("format", FORMAT_VERSION)
        root.put("exportedAt", exportedAt)
        val s = data.settings
        root.put(
            "settings",
            JSONObject()
                .put("cycleLength", s.cycleLength)
                .put("periodLength", s.periodLength)
                .put("autoAverage", s.autoAverage)
        )
        val arr = JSONArray()
        for (r in data.sortedRecords) {
            val o = JSONObject()
            o.put("id", r.id)
            o.put("start", r.start.toString())
            if (r.end != null) o.put("end", r.end.toString()) else o.put("end", JSONObject.NULL)
            arr.put(o)
        }
        root.put("records", arr)

        // 복약 알림 설정·복용 완료 체크(기기 내부·백업 모두 로컬 데이터)
        val pill = data.pill
        root.put(
            "pill",
            JSONObject()
                .put("enabled", pill.enabled)
                .put("hour", pill.hour)
                .put("minute", pill.minute)
                .put("title", pill.title)
                .put("body", pill.body)
                .put("privacyMode", pill.privacyMode)
                .put("packEnabled", pill.packEnabled)
                .put("pillDays", pill.pillDays)
                .put("restDays", pill.restDays)
                .put("packStartDate", pill.packStartDate?.toString() ?: JSONObject.NULL)
        )
        val taken = JSONArray()
        data.pillTakenDates.sorted().forEach { taken.put(it) }
        root.put("pillTakenDates", taken)
        return root.toString(2)
    }

    fun decode(text: String): BackupDecodeResult {
        if (text.isBlank()) return BackupDecodeResult(null, AppLocale.get(R.string.err_backup_empty))
        val root: JSONObject = try {
            JSONObject(text)
        } catch (_: Throwable) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_json_invalid))
        }
        val app = root.optString("app", APP_TAG)
        if (app != APP_TAG) return BackupDecodeResult(null, AppLocale.get(R.string.err_not_backup))

        val settingsJson = root.optJSONObject("settings")
        val cycleLength = settingsJson?.optInt("cycleLength", 28) ?: 28
        val periodLength = settingsJson?.optInt("periodLength", 5) ?: 5
        val autoAverage = settingsJson?.optBoolean("autoAverage", true) ?: true
        if (cycleLength !in CycleSettings.MIN_CYCLE..CycleSettings.MAX_CYCLE) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_cycle_range))
        }
        if (periodLength !in CycleSettings.MIN_PERIOD..CycleSettings.MAX_PERIOD) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_period_range))
        }
        val settings = CycleSettings(cycleLength, periodLength, autoAverage)

        val arr = root.optJSONArray("records") ?: JSONArray()
        val records = ArrayList<PeriodRecord>()
        val ids = HashSet<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: return BackupDecodeResult(null, AppLocale.get(R.string.err_record_format))
            val startStr = o.optString("start", "")
            val start = parseDate(startStr) ?: return BackupDecodeResult(null, AppLocale.get(R.string.err_date_format, startStr))
            val endRaw = if (o.isNull("end")) null else o.optString("end", "").takeIf { it.isNotBlank() }
            val end = endRaw?.let { parseDate(it) ?: return BackupDecodeResult(null, AppLocale.get(R.string.err_date_format, it)) }
            if (end != null) {
                if (end.isBefore(start)) return BackupDecodeResult(null, AppLocale.get(R.string.err_backup_end_before_start))
                if (ChronoUnit.DAYS.between(start, end) + 1 > 20) {
                    return BackupDecodeResult(null, AppLocale.get(R.string.err_backup_period_over_20))
                }
            }
            var id = o.optString("id", "").ifBlank { "p${start.toEpochDay()}" }
            if (!ids.add(id)) {
                var k = 1
                while (!ids.add("$id-$k")) k++
                id = "$id-$k"
            }
            records.add(PeriodRecord(id, start, end))
        }
        val sorted = records.sortedBy { it.start }
        // 겹치는 기록 검증(진행 중 기록은 시작일 구간만 본다)
        val ongoing = sorted.filter { it.ongoing }
        if (ongoing.size > 1) return BackupDecodeResult(null, AppLocale.get(R.string.err_ongoing_multiple))
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val prevEnd = prev.end ?: prev.start
            if (!sorted[i].start.isAfter(prevEnd)) {
                return BackupDecodeResult(null, AppLocale.get(R.string.err_overlap_records))
            }
        }
        // 진행 중인 기록 뒤에 다른 기록이 이어지면(진행 중 기간과 겹침) 거부
        for (o in ongoing) {
            if (sorted.any { it.id != o.id && it.start.isAfter(o.start) }) {
                return BackupDecodeResult(null, AppLocale.get(R.string.err_overlap_records))
            }
        }

        // 복약 알림 설정(없던 백업이면 기본값 — 꺼짐·21:00)
        val pillJson = root.optJSONObject("pill")
        val pill = PillSettings(
            enabled = pillJson?.optBoolean("enabled", false) ?: false,
            hour = pillJson?.optInt("hour", 21) ?: 21,
            minute = pillJson?.optInt("minute", 0) ?: 0,
            // 빈 문자열은 "기본 문구 사용"을 뜻한다 — 기본 문구는 기기 언어에 맞춰 표시 시점에 채운다.
            title = (pillJson?.optString("title", "") ?: "").trim().take(PillSettings.MAX_TITLE_LEN),
            body = (pillJson?.optString("body", "") ?: "").trim().take(PillSettings.MAX_BODY_LEN),
            privacyMode = pillJson?.optBoolean("privacyMode", false) ?: false,
            packEnabled = pillJson?.optBoolean("packEnabled", false) ?: false,
            pillDays = pillJson?.optInt("pillDays", 21) ?: 21,
            restDays = pillJson?.optInt("restDays", 7) ?: 7,
            packStartDate = null,
        )
        if (pill.hour !in 0..23 || pill.minute !in 0..59) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_pill_time))
        }
        if (pill.pillDays !in PillSettings.MIN_PILL_DAYS..PillSettings.MAX_PILL_DAYS) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_pill_days))
        }
        if (pill.restDays !in PillSettings.MIN_REST_DAYS..PillSettings.MAX_REST_DAYS) {
            return BackupDecodeResult(null, AppLocale.get(R.string.err_rest_days))
        }
        val packStartRaw = if (pillJson == null || pillJson.isNull("packStartDate")) null
            else pillJson.optString("packStartDate", "").takeIf { it.isNotBlank() }
        val packStart = packStartRaw?.let { parseDate(it) ?: return BackupDecodeResult(null, AppLocale.get(R.string.err_date_format, it)) }
        val finalPill = pill.copy(packStartDate = packStart)

        val takenArr = root.optJSONArray("pillTakenDates") ?: JSONArray()
        val taken = LinkedHashSet<String>()
        for (i in 0 until takenArr.length()) {
            val raw = takenArr.optString(i, "")
            parseDate(raw)?.let { taken.add(it.toString()) }
        }
        return BackupDecodeResult(CycleData(sorted, settings, finalPill, taken), null)
    }

    private fun parseDate(s: String): LocalDate? = try {
        LocalDate.parse(s)
    } catch (_: DateTimeParseException) {
        null
    }
}
