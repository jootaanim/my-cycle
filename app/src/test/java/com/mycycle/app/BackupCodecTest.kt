package com.mycycle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** org.json 구현이 있는 Robolectric 환경에서 백업 직렬화/검증을 테스트한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupCodecTest {

    @Test
    fun backupCodec_roundTripAndRejectsInvalid() {
        val data = CycleData(
            records = listOf(
                PeriodRecord("a", LocalDate.parse("2026-11-20"), LocalDate.parse("2026-11-25")),
                PeriodRecord("b", LocalDate.parse("2026-12-18"), LocalDate.parse("2026-12-23")),
            ),
            settings = CycleSettings(cycleLength = 30, periodLength = 6, autoAverage = false),
        )
        val json = BackupCodec.encode(data, 123L)
        val decoded = BackupCodec.decode(json)
        assertNotNull(decoded.data)
        assertEquals(data.records, decoded.data!!.records)
        assertEquals(data.settings, decoded.data!!.settings)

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
