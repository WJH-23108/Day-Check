package com.daycheck.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * 「今天」的边界是这个 App 最容易写错的地方，单独测。
 * 时区固定成东八区，免得测试机时区不同就红。
 */
class DayKeysTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        java.time.ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `默认四点为界 零点算前一天`() {
        assertEquals("2026-12-20", DayKeys.dayKeyAt(at(2026, 12, 21, 0, 30), 4, zone))
        assertEquals("2026-12-20", DayKeys.dayKeyAt(at(2026, 12, 21, 3, 59), 4, zone))
        assertEquals("2026-12-21", DayKeys.dayKeyAt(at(2026, 12, 21, 4, 0), 4, zone))
        assertEquals("2026-12-21", DayKeys.dayKeyAt(at(2026, 12, 21, 13, 45), 4, zone))
    }

    @Test
    fun `换成零点为界 就是自然日`() {
        assertEquals("2026-12-20", DayKeys.dayKeyAt(at(2026, 12, 20, 23, 59), 0, zone))
        assertEquals("2026-12-21", DayKeys.dayKeyAt(at(2026, 12, 21, 0, 0), 0, zone))
        assertEquals("2026-12-21", DayKeys.dayKeyAt(at(2026, 12, 21, 3, 59), 0, zone))
    }

    @Test
    fun `换成中午十二点为界`() {
        assertEquals("2026-12-20", DayKeys.dayKeyAt(at(2026, 12, 21, 11, 59), 12, zone))
        assertEquals("2026-12-21", DayKeys.dayKeyAt(at(2026, 12, 21, 12, 0), 12, zone))
    }

    @Test
    fun `前一天会跨月`() {
        assertEquals("2026-11-30", DayKeys.previous("2026-12-01"))
    }

    @Test
    fun `下一次换天听得懂自定义小时`() {
        // 默认 4 点：今天 00:30 → 今天 4:00
        assertEquals(
            at(2026, 12, 21, 4, 0),
            DayKeys.nextResetMillis(at(2026, 12, 21, 0, 30), 4, zone),
        )
        // 过了 4 点 → 明天 4:00
        assertEquals(
            at(2026, 12, 22, 4, 0),
            DayKeys.nextResetMillis(at(2026, 12, 21, 10, 0), 4, zone),
        )
        // 零点为界：今天 00:30 → 明天 0:00
        assertEquals(
            at(2026, 12, 22, 0, 0),
            DayKeys.nextResetMillis(at(2026, 12, 21, 0, 30), 0, zone),
        )
    }

    @Test
    fun `未来日期判断`() {
        assertTrue(DayKeys.isFuture("2026-12-22", "2026-12-21"))
        assertFalse(DayKeys.isFuture("2026-12-21", "2026-12-21"))
        assertFalse(DayKeys.isFuture("2026-12-20", "2026-12-21"))
    }

    @Test
    fun `连续天数从今天往前数`() {
        val days = setOf("2026-12-20", "2026-12-19", "2026-12-18")
        assertEquals(3, DayKeys.streak(days, "2026-12-21"))
    }

    @Test
    fun `今天打过则算上今天`() {
        val days = setOf("2026-12-21", "2026-12-20", "2026-12-19")
        assertEquals(3, DayKeys.streak(days, "2026-12-21"))
    }

    @Test
    fun `断了就停`() {
        assertEquals(1, DayKeys.streak(setOf("2026-12-21", "2026-12-19"), "2026-12-21"))
    }

    @Test
    fun `一天没打是零`() {
        assertEquals(0, DayKeys.streak(emptySet(), "2026-12-21"))
        assertEquals(0, DayKeys.streak(setOf("2026-12-01"), "2026-12-21"))
    }

    @Test
    fun `连续天数能跨月`() {
        val days = setOf(
            "2027-01-02", "2027-01-01",
            "2026-12-31", "2026-12-30", "2026-12-29",
        )
        assertEquals(5, DayKeys.streak(days, "2027-01-02"))
    }
}
