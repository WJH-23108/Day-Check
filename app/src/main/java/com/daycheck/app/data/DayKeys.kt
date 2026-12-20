package com.daycheck.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 「今天」是怎么算的。
 *
 * 默认凌晨 4 点才算新的一天：0~4 点这段时间算前一天。
 * 这样熬夜到 1 点打卡不会算成「第二天打过了」，也不会把连续天数算断。
 * 换天的小时现在可配（设置里改），所以每个函数都收一个 resetHour 参数。
 */
object DayKeys {

    /** 默认换天时间。设置里改过之后以设置里的为准。 */
    const val DEFAULT_RESET_HOUR = 4

    /** 设置里能选的换天时间范围（含两端）。 */
    val RESET_HOUR_CHOICES: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6, 12)

    fun dayKeyAt(
        millis: Long,
        resetHour: Int = DEFAULT_RESET_HOUR,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(millis)
        .atZone(zone)
        .minusHours(resetHour.toLong())
        .toLocalDate()
        .toString()

    fun todayKey(
        resetHour: Int = DEFAULT_RESET_HOUR,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = dayKeyAt(System.currentTimeMillis(), resetHour, zone)

    fun toLocalDate(dayKey: String): LocalDate = LocalDate.parse(dayKey)

    fun previous(dayKey: String): String = toLocalDate(dayKey).minusDays(1).toString()

    fun plusDays(dayKey: String, days: Long): String = toLocalDate(dayKey).plusDays(days).toString()

    /** 下一次换天的时刻：下一个 resetHour 点整。 */
    fun nextResetMillis(
        nowMillis: Long,
        resetHour: Int = DEFAULT_RESET_HOUR,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val zdt = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var reset = zdt.toLocalDate().atTime(resetHour, 0).atZone(zone)
        if (!reset.toInstant().isAfter(Instant.ofEpochMilli(nowMillis))) {
            reset = reset.plusDays(1)
        }
        return reset.toInstant().toEpochMilli()
    }

    /**
     * 判断某个日期是不是「还没到」。
     * 用 dayKey 比较而不是 LocalDate 比较，这样换天时间改了也不会错。
     */
    fun isFuture(dayKey: String, todayKey: String): Boolean = dayKey > todayKey

    /** 连续打卡天数：从今天往前数（今天没打就从昨天数）。 */
    fun streak(checkedDays: Set<String>, todayKey: String): Int {
        var day = if (todayKey in checkedDays) todayKey else previous(todayKey)
        var count = 0
        while (day in checkedDays) {
            count++
            day = previous(day)
        }
        return count
    }
}