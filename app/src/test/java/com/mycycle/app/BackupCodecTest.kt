package com.mycycle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** org.json 구현이 있는 Robolectric 환경에서 백업 직렬화/검증을 테스트한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class BackupCodecTest {

    @Test
    fun backupCodec_roundTripAndRejectsInvalid() {
        val data = CycleData(
            records = listOf(
                PeriodRecord("a", LocalDate.parse("2026-11-20"), LocalDate.parse("2026-11-25")),
                PeriodRecord("b", LocalDate.parse("2026-12-18"), LocalDate.parse("2026-12-23")),
            ),
            settings = CycleSettings(cycleLength = 30, periodLength = 6, autoAverage = false),
            pill = PillSettings(
                enabled = true, hour = 7, minute = 30,
                title = "잊지마세요! 여자 몸을 지켜주는 약", body = "오늘도 챙겨 드세요",
                privacyMode = true, packEnabled = true, pillDays = 21, restDays = 7,
                packStartDate = LocalDate.parse("2026-12-01"),
            ),
            pillTakenDates = setOf("2026-12-26", "2026-12-27"),
        )
        val json = BackupCodec.encode(data, 123L)
        val decoded = BackupCodec.decode(json)
        assertNotNull(decoded.data)
        assertEquals(data.records, decoded.data!!.records)
        assertEquals(data.settings, decoded.data!!.settings)
        assertEquals(data.pill, decoded.data!!.pill)
        assertEquals(data.pillTakenDates, decoded.data!!.pillTakenDates)
        assertTrue(decoded.data!!.isPillTaken(LocalDate.parse("2026-12-27")))

        // 복약 알림 설정이 없던 예전 백업은 기본값(꺼짐·21:00)으로 읽힌다
        val legacy = BackupCodec.decode("{\"app\":\"my-cycle\",\"records\":[]}").data!!
        assertEquals(PillSettings(), legacy.pill)
        assertTrue(legacy.pillTakenDates.isEmpty())
        // 잘못된 복약 알림 시각·복용 일수는 거부
        assertNotNull(BackupCodec.decode("{\"app\":\"my-cycle\",\"pill\":{\"hour\":24}}").error)
        assertNotNull(BackupCodec.decode("{\"app\":\"my-cycle\",\"pill\":{\"pillDays\":0}}").error)
        assertNotNull(BackupCodec.decode("{\"app\":\"my-cycle\",\"pill\":{\"restDays\":31}}").error)

        assertNotNull(BackupCodec.decode("{not json").error)
        assertNotNull(BackupCodec.decode("{\"app\":\"other\",\"records\":[]}").error)
        assertNotNull(
            BackupCodec.decode("{\"app\":\"my-cycle\",\"records\":[{\"start\":\"2026-12-23\",\"end\":\"2026-12-18\"}]}").error
        )
        assertNotNull(BackupCodec.decode("{\"app\":\"my-cycle\",\"settings\":{\"cycleLength\":99}}").error)
        assertNotNull(
            BackupCodec.decode(
                "{\"app\":\"my-cycle\",\"records\":[" +
                    "{\"start\":\"2026-12-18\",\"end\":\"2026-12-23\"}," +
                    "{\"start\":\"2026-12-22\",\"end\":\"2026-12-25\"}]}"
            ).error
        )
        // 진행 중 기록이 2개면 거부
        assertNotNull(
            BackupCodec.decode(
                "{\"app\":\"my-cycle\",\"records\":[" +
                    "{\"start\":\"2026-12-01\",\"end\":null}," +
                    "{\"start\":\"2026-12-18\",\"end\":null}]}"
            ).error
        )
    }
}
