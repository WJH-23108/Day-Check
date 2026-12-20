package com.daycheck.app.data

import java.time.LocalDate
import java.time.YearMonth

/** 一个打卡事件。 */
data class Habit(
    val id: String,
    val name: String,
    val colorArgb: Int,
    val order: Int,
    /**
     * 这个事件是哪天建出来的（dayKey）。
     *
     * 只用来回答一个问题：日历上「打叉」最早从哪天开始画。
     * 没有它的话，装 App 之前的所有日子都会被画成叉，看起来像欠了一堆债。
     * 老数据没有这个字段，读取时回落到「这个人最早的一条记录」。
     */
    val addedDayKey: String = "",
)

/** 一条打卡：某个事件在某个「天」被打了卡。 */
data class CheckInRecord(
    val habitId: String,
    val dayKey: String,
    val atMillis: Long,
)

/** 全局设置。 */
data class AppSettings(
    val resetHour: Int = DayKeys.DEFAULT_RESET_HOUR,
    /** 桌面组件绑定的那个「主事件」。 */
    val primaryHabitId: String? = null,
)

/* ---------- 界面用的视图模型 ---------- */

/**
 * 某一天的状态，给日历网格用。
 *
 * [missed] 是算出来的，不是存下来的：
 * 过去的某一天没有任何打卡 → 就是漏了。这样不需要任何后台任务去「到点标叉」，
 * 页面一刷新、日期一翻，答案自然就对。
 */
data class DayCell(
    val dayKey: String,
    val dayOfMonth: Int,
    val doneCount: Int,
    val totalCount: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isSelected: Boolean,
    val missed: Boolean = false,
    val isWeekend: Boolean = false,
) {
    val empty: Boolean get() = dayKey.isEmpty()
    val allDone: Boolean get() = totalCount > 0 && doneCount >= totalCount
    val anyDone: Boolean get() = doneCount > 0
    val partial: Boolean get() = anyDone && !allDone
}

/** 主页列表里的一行。 */
data class HabitRow(
    val habit: Habit,
    val checked: Boolean,
    val checkedAtMillis: Long?,
    val streak: Int,
    val last7: List<Boolean>,
)

data class RecentItem(
    val habit: Habit,
    val dayKey: String,
    val atMillis: Long,
)

data class HomeState(
    val rows: List<HabitRow> = emptyList(),
    val selectedDay: String = "",
    val todayKey: String = "",
    val isToday: Boolean = true,
    val doneCount: Int = 0,
    val month: YearMonth = YearMonth.now(),
    val calendarDays: List<DayCell> = emptyList(),
    val recent: List<RecentItem> = emptyList(),
    val hasHabits: Boolean = false,
)

/* ---------- 统计页 ---------- */

/** 年视图里的一格（一天）。 */
data class YearDay(
    val dayKey: String,
    val dayOfMonth: Int,
    /** 0 = 没打，1 = 打了一部分，2 = 全部打完 */
    val level: Int,
    val isFuture: Boolean,
    val isToday: Boolean,
)

/** 年视图里的一个月。 */
data class YearMonthBlock(
    val month: YearMonth,
    val days: List<YearDay>,
    /** 这个月总共打了多少天 */
    val checkedDays: Int,
    /** 这个月的总天数（完成率的分母） */
    val daysInMonth: Int,
)

data class StatsState(
    val month: YearMonth = YearMonth.now(),
    val year: Int = YearMonth.now().year,
    /** 月视图那 42 格 */
    val monthDays: List<DayCell> = emptyList(),
    /** 年视图：12 个月 */
    val yearBlocks: List<YearMonthBlock> = emptyList(),

    // 四张数字卡
    val monthCheckedDays: Int = 0,
    /** 完成率的分母：当月总天数。 */
    val monthDaysTotal: Int = 0,
    val monthRatePercent: Int = 0,
    val totalCheckedDays: Int = 0,
    val bestStreak: Int = 0,
    val currentStreak: Int = 0,

    val log: List<RecentItem> = emptyList(),
    val hasHabits: Boolean = false,
) {
    companion object {
        /** 某个月第一天是周几（周一起算的前导空格数）。 */
        fun leadingBlanks(month: YearMonth): Int =
            month.atDay(1).dayOfWeek.value - 1

        fun isWeekend(date: LocalDate): Boolean {
            val dow = date.dayOfWeek.value
            return dow == 6 || dow == 7
        }
    }
}
