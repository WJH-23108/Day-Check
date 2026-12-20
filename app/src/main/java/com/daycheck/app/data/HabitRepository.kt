package com.daycheck.app.data

import android.content.Context
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 把存储里的原始数据拼成界面要的形状。纯计算，逻辑能单独测。
 */
class HabitRepository(context: Context) {

    private val store = HabitStore(context)

    /* ------------------------------ 主页 ------------------------------ */

    fun load(
        selectedDay: String,
        month: YearMonth,
        nowMillis: Long = System.currentTimeMillis(),
    ): HomeState {
        val settings = store.settings()
        val todayKey = DayKeys.dayKeyAt(nowMillis, settings.resetHour)
        val habits = store.habits()
        val records = store.records()

        val byHabit = records.groupBy { it.habitId }
        val checkedByDay = records.groupBy { it.dayKey }
        // 日历上「最早可以打叉」的那天：所有事件里最早建出来的那天
        val earliestDay = habits.mapNotNull { it.addedDayKey.takeIf { d -> d.isNotBlank() } }
            .minOrNull()

        val rows = habits.map { habit ->
            val mine = byHabit[habit.id].orEmpty()
            val days = mine.map { it.dayKey }.toSet()
            val at = mine.firstOrNull { it.dayKey == selectedDay }?.atMillis
            HabitRow(
                habit = habit,
                checked = at != null,
                checkedAtMillis = at,
                streak = DayKeys.streak(days, todayKey),
                last7 = (6 downTo 0).map { offset ->
                    DayKeys.plusDays(selectedDay, -offset.toLong()) in days
                },
            )
        }

        val recent = records
            .sortedByDescending { it.atMillis }
            .take(40)
            .mapNotNull { record ->
                val habit = habits.firstOrNull { it.id == record.habitId } ?: return@mapNotNull null
                RecentItem(habit, record.dayKey, record.atMillis)
            }

        return HomeState(
            rows = rows,
            selectedDay = selectedDay,
            todayKey = todayKey,
            isToday = selectedDay == todayKey,
            doneCount = rows.count { it.checked },
            month = month,
            calendarDays = buildCalendar(
                month = month,
                checkedByDay = checkedByDay,
                todayKey = todayKey,
                selectedDay = selectedDay,
                habitCount = habits.size,
                earliestDay = earliestDay,
            ),
            recent = recent,
            hasHabits = habits.isNotEmpty(),
        )
    }

    /* ------------------------------ 统计 ------------------------------ */

    fun loadStats(
        month: YearMonth,
        year: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): StatsState {
        val settings = store.settings()
        val todayKey = DayKeys.dayKeyAt(nowMillis, settings.resetHour)
        val habits = store.habits()
        val records = store.records()
        if (habits.isEmpty()) return StatsState(month = month, year = year)

        val checkedByDay = records.groupBy { it.dayKey }
        val habitCount = habits.size
        val earliestDay = habits.mapNotNull { it.addedDayKey.takeIf { d -> d.isNotBlank() } }
            .minOrNull()

        // 有打卡的天（任意事件打了就算这天打过卡）
        val checkedDays = checkedByDay.keys

        val monthDays = buildCalendar(
            month, checkedByDay, todayKey, selectedDay = "", habitCount, earliestDay,
        )
        val monthChecked = monthDays.count { !it.empty && it.anyDone }
        // 分母就是这个月的天数。不排除未来、不排除建事件之前 ——
        // 完成率就是「这个月打了几天 / 这个月一共几天」，和日历上能数出来的一致。
        val daysInMonth = month.lengthOfMonth()

        val yearBlocks = (1..12).map { m ->
            val ym = YearMonth.of(year, m)
            buildYearBlock(ym, checkedByDay, todayKey, earliestDay, habitCount)
        }

        val allCheckedDays = checkedDays.filter { day ->
            earliestDay == null || day >= earliestDay
        }.toSortedSet()

        return StatsState(
            month = month,
            year = year,
            monthDays = monthDays,
            yearBlocks = yearBlocks,
            monthCheckedDays = monthChecked,
            monthDaysTotal = daysInMonth,
            monthRatePercent = if (daysInMonth == 0) 0
            else (monthChecked * 100 / daysInMonth),
            totalCheckedDays = allCheckedDays.size,
            bestStreak = longestStreak(allCheckedDays),
            currentStreak = DayKeys.streak(allCheckedDays, todayKey),
            log = records
                .sortedByDescending { it.atMillis }
                .mapNotNull { record ->
                    val habit = habits.firstOrNull { it.id == record.habitId }
                        ?: return@mapNotNull null
                    RecentItem(habit, record.dayKey, record.atMillis)
                },
            hasHabits = true,
        )
    }

    private fun buildYearBlock(
        month: YearMonth,
        checkedByDay: Map<String, List<CheckInRecord>>,
        todayKey: String,
        earliestDay: String?,
        habitCount: Int,
    ): YearMonthBlock {
        val days = (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            val key = date.toString()
            val done = checkedByDay[key].orEmpty().distinctBy { it.habitId }.size
            YearDay(
                dayKey = key,
                dayOfMonth = day,
                level = when {
                    done == 0 -> 0
                    habitCount > 0 && done >= habitCount -> 2
                    else -> 1
                },
                isFuture = key > todayKey,
                isToday = key == todayKey,
            )
        }
        return YearMonthBlock(
            month = month,
            days = days,
            checkedDays = days.count { it.level > 0 },
            daysInMonth = month.lengthOfMonth(),
        )
    }

    /** 最长连续：在一串有序日期里找最长的等差为 1 的片段。 */
    private fun longestStreak(sortedDays: Set<String>): Int {
        if (sortedDays.isEmpty()) return 0
        var best = 1
        var run = 1
        var prev: LocalDate? = null
        for (key in sortedDays) {
            val date = DayKeys.toLocalDate(key)
            run = if (prev != null && prev.plusDays(1) == date) run + 1 else 1
            if (run > best) best = run
            prev = date
        }
        return best
    }

    /* ------------------------------ 日历 ------------------------------ */

    private fun buildCalendar(
        month: YearMonth,
        checkedByDay: Map<String, List<CheckInRecord>>,
        todayKey: String,
        selectedDay: String,
        habitCount: Int,
        earliestDay: String?,
    ): List<DayCell> {
        val today = DayKeys.toLocalDate(todayKey)
        val first = month.atDay(1)
        // DayOfWeek: MONDAY=1 … SUNDAY=7，正好当前导空格数
        val leading = first.dayOfWeek.value - 1
        val total = month.lengthOfMonth()

        val cells = ArrayList<DayCell>(leading + total)
        repeat(leading) {
            cells += DayCell("", 0, 0, 0, false, false, false)
        }
        for (day in 1..total) {
            val date: LocalDate = month.atDay(day)
            val key = date.toString()
            val done = checkedByDay[key].orEmpty().distinctBy { it.habitId }.size
            val future = key > todayKey
            val started = earliestDay == null || key >= earliestDay
            cells += DayCell(
                dayKey = key,
                dayOfMonth = day,
                doneCount = done,
                totalCount = habitCount,
                isToday = date == today,
                isFuture = future,
                isSelected = key == selectedDay,
                // 过去 + 没打卡 + 已经建过事件 → 漏了。今天不算漏，今天还有机会。
                missed = !future && key < todayKey && done == 0 && started,
                isWeekend = date.dayOfWeek.value >= 6,
            )
        }
        return cells
    }

    fun settings(): AppSettings = store.settings()

    fun store(): HabitStore = store

    companion object {
        val RECORD_DATE: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
        val RECORD_TIME: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
        val MONTH_TITLE: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)
        val DAY_TITLE: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)
        val LOG_DATE: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)
    }
}
