package com.daycheck.app.data

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 统计与「未打卡打叉」的计算。
 *
 * 这两个功能的核心都不在界面，而在「用已有数据算出来」——
 * 所以全部做成纯数据测试，不碰 UI。
 */
@RunWith(RobolectricTestRunner::class)
class StatsTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private lateinit var store: HabitStore
    private lateinit var repo: HabitRepository

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("widget_look", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        store = HabitStore(ctx)
        repo = HabitRepository(ctx)
    }

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long =
        ZonedDateTime.of(y, m, d, h, 0, 0, 0, zone).toInstant().toEpochMilli()

    /** 建一个明确「创建日」的事件，绕开默认的「今天」。 */
    private fun habitOn(day: String, name: String = "喝水"): Habit {
        val h = store.addHabit(name)
        // 用导入的方式来设定创建日，避免为了测试在生产代码里开个口子
        val json = com.daycheck.app.data.HabitStore::class.java
        // 直接改存储：先读现有 habits，替换 added 字段，再写回
        val all = store.habits().map {
            if (it.id == h.id) it.copy(addedDayKey = day) else it
        }
        writeHabits(all)
        return all.first { it.id == h.id }
    }

    private fun writeHabits(habits: List<Habit>) {
        val arr = org.json.JSONArray()
        habits.forEach { h ->
            arr.put(
                org.json.JSONObject()
                    .put("id", h.id)
                    .put("name", h.name)
                    .put("color", h.colorArgb)
                    .put("order", h.order)
                    .put("added", h.addedDayKey),
            )
        }
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE)
            .edit().putString("habits", arr.toString()).commit()
    }

    /* -------------------- 未打卡打叉 -------------------- */

    @Test
    fun `过去没打卡的日子会被标成漏了`() {
        val h = habitOn("2026-12-10")
        store.toggle(h.id, "2026-12-10")

        // 以 12-15 为「今天」来看 12 月
        val state = repo.load(
            selectedDay = "2026-12-15",
            month = YearMonth.of(2026, 12),
            nowMillis = at(2026, 12, 15),
        )
        val cells = state.calendarDays.filter { !it.empty }
        fun cell(day: Int) = cells.first { it.dayOfMonth == day }

        assertFalse("打过的日子不算漏", cell(10).missed)
        assertTrue("12 号没打，应该标漏", cell(12).missed)
        assertTrue("14 号没打，应该标漏", cell(14).missed)
        assertFalse("今天是 15 号，还没结束，不该标叉", cell(15).missed)
        assertTrue("未来不标叉", !cell(20).missed)
    }

    @Test
    fun `建事件之前的日子不标叉`() {
        habitOn("2026-12-10")

        val state = repo.load(
            selectedDay = "2026-12-15",
            month = YearMonth.of(2026, 12),
            nowMillis = at(2026, 12, 15),
        )
        val cells = state.calendarDays.filter { !it.empty }

        assertTrue("12 月 1 号在事件创建之前，不该画叉", !cells.first { it.dayOfMonth == 1 }.missed)
        assertTrue("9 号也在创建之前", !cells.first { it.dayOfMonth == 9 }.missed)
        assertTrue("10 号建的事件，没打卡算漏", cells.first { it.dayOfMonth == 10 }.missed)
    }

    @Test
    fun `没有创建日字段的老数据回落到最早记录`() {
        // 直接写一份老格式：没有 added 字段
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("habits", """[{"id":"old1","name":"旧事件","color":123,"order":0}]""")
            .putLong("r|old1|2026-12-08", at(2026, 12, 8))
            .commit()
        store = HabitStore(ctx)

        val habit = store.habits().first()
        assertEquals("应该回落到最早一条记录的日期", "2026-12-08", habit.addedDayKey)
    }

    /* -------------------- 统计数字 -------------------- */

    @Test
    fun `月打卡天数只算当月`() {
        val h = habitOn("2026-11-01")
        listOf("2026-12-01", "2026-12-03", "2026-12-05", "2026-11-20").forEach {
            store.toggle(h.id, it)
        }

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 20),
        )
        assertEquals(3, stats.monthCheckedDays)
        assertEquals(4, stats.totalCheckedDays)
    }

    @Test
    fun `月完成率就是打卡天数除以当月总天数`() {
        val h = habitOn("2026-12-01")
        // 12 月共 31 天，打了 5 天 → 5/31 = 16%
        (1..5).forEach { store.toggle(h.id, "2026-12-0$it") }

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 10),
        )
        assertEquals(5, stats.monthCheckedDays)
        assertEquals("分母是当月总天数", 31, stats.monthDaysTotal)
        assertEquals("5/31 = 16%", 16, stats.monthRatePercent)
    }

    @Test
    fun `分母不排除未来也不排除建事件之前`() {
        val h = habitOn("2026-12-20")
        store.toggle(h.id, "2026-12-20")

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 20),
        )
        // 只打了一天，依然除 31，不是除「已过的 20 天」也不是除「建事件后的 12 天」
        assertEquals(31, stats.monthDaysTotal)
        assertEquals("1/31 = 3%", 3, stats.monthRatePercent)
    }

    @Test
    fun `对照参考图 15 天 31 天应该算成 48%`() {
        val h = habitOn("2026-12-01")
        (1..15).forEach { store.toggle(h.id, "2026-12-%02d".format(it)) }

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 20),
        )
        assertEquals(15, stats.monthCheckedDays)
        assertEquals("15/31 要显示成 48%", 48, stats.monthRatePercent)
    }

    @Test
    fun `二月按实际天数算分母`() {
        val h = habitOn("2026-02-01")
        store.toggle(h.id, "2026-02-01")

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 2),
            year = 2026,
            nowMillis = at(2026, 2, 28),
        )
        assertEquals("2026 年 2 月是 28 天", 28, stats.monthDaysTotal)
        assertEquals("1/28 = 3%", 3, stats.monthRatePercent)
    }

    @Test
    fun `最高连续能跨月算`() {
        val h = habitOn("2026-12-28")
        listOf(
            "2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31",
            "2027-01-01", "2027-01-02",
        ).forEach { store.toggle(h.id, it) }

        val stats = repo.loadStats(
            month = YearMonth.of(2027, 1),
            year = 2027,
            nowMillis = at(2027, 1, 5),
        )
        assertEquals("12/28 ~ 1/2 应该是 6 天", 6, stats.bestStreak)
    }

    @Test
    fun `最高连续取最长的那段而不是最后那段`() {
        val h = habitOn("2026-12-01")
        // 一段 5 天（12/1~12/5），一段 2 天（12/9~12/10）
        listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-09", "2026-12-10",
        ).forEach { store.toggle(h.id, it) }

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 10),
        )
        assertEquals(5, stats.bestStreak)
    }

    @Test
    fun `当前连续和最高连续是两个数`() {
        val h = habitOn("2026-12-01")
        listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            "2026-12-09", "2026-12-10",
        ).forEach { store.toggle(h.id, it) }

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 10),
        )
        assertEquals("历史最长是 4", 4, stats.bestStreak)
        assertEquals("当前是 2（12/9-12/10）", 2, stats.currentStreak)
    }

    @Test
    fun `没有任何事件时统计不崩`() {
        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 10),
        )
        assertFalse(stats.hasHabits)
        assertEquals(0, stats.monthCheckedDays)
        assertEquals(0, stats.monthRatePercent)
        assertEquals(0, stats.bestStreak)
    }

    @Test
    fun `年视图有 12 个月且每天都有格子`() {
        val h = habitOn("2026-01-01")
        store.toggle(h.id, "2026-03-15")
        store.toggle(h.id, "2026-07-04")

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 3),
            year = 2026,
            nowMillis = at(2026, 12, 31),
        )
        assertEquals(12, stats.yearBlocks.size)

        val march = stats.yearBlocks.first { it.month.monthValue == 3 }
        assertEquals(31, march.days.size)
        assertEquals(1, march.checkedDays)
        assertEquals("3 月 15 号应该是有打卡的", 2, march.days.first { it.dayOfMonth == 15 }.level)
        assertEquals("3 月 14 号没有", 0, march.days.first { it.dayOfMonth == 14 }.level)

        val july = stats.yearBlocks.first { it.month.monthValue == 7 }
        assertEquals(1, july.checkedDays)
    }

    @Test
    fun `多个事件时全打完才算满格`() {
        val a = habitOn("2026-12-01", "喝水")
        val b = store.addHabit("读书")
        writeHabits(store.habits().map { if (it.id == b.id) it.copy(addedDayKey = "2026-12-01") else it })
        store = HabitStore(ApplicationProvider.getApplicationContext())
        repo = HabitRepository(ApplicationProvider.getApplicationContext())

        store.toggle(a.id, "2026-12-05")
        val one = repo.loadStats(
            month = YearMonth.of(2026, 12), year = 2026, nowMillis = at(2026, 12, 10),
        )
        assertEquals("只打了一个，是部分完成", 1, one.yearBlocks.first { it.month.monthValue == 12 }
            .days.first { it.dayOfMonth == 5 }.level)

        store.toggle(store.habits().first { it.name == "读书" }.id, "2026-12-05")
        val two = repo.loadStats(
            month = YearMonth.of(2026, 12), year = 2026, nowMillis = at(2026, 12, 10),
        )
        assertEquals("两个都打了，满格", 2, two.yearBlocks.first { it.month.monthValue == 12 }
            .days.first { it.dayOfMonth == 5 }.level)
    }

    @Test
    fun `换天时间为零点时统计也跟着走`() {
        val h = habitOn("2026-12-01")
        store.setResetHour(0)
        store.toggle(h.id, DayKeys.dayKeyAt(at(2026, 12, 5, 0), resetHour = 0, zone = zone))

        val stats = repo.loadStats(
            month = YearMonth.of(2026, 12),
            year = 2026,
            nowMillis = at(2026, 12, 5, 0),
        )
        assertEquals(1, stats.monthCheckedDays)
    }

    @Test
    fun `新建事件时记下了创建日`() {
        val h = store.addHabit("新事件")
        val expected = DayKeys.todayKey(store.settings().resetHour)
        assertEquals(expected, h.addedDayKey)
        // 存盘再读也要还在
        assertEquals(expected, store.habits().first { it.id == h.id }.addedDayKey)
    }

    @Test
    fun `导出导入后创建日不丢`() {
        val h = habitOn("2026-11-11")
        store.toggle(h.id, "2026-12-01")
        val json = store.exportJson()

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val fresh = HabitStore(ctx)
        fresh.importJson(json)

        assertEquals("2026-11-11", fresh.habits().first().addedDayKey)
    }
}
