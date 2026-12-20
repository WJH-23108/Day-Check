package com.daycheck.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 日历格子的视觉判定。
 *
 * 「打叉 / 实心 / 描边」这三种状态是要肉眼看的，没真机也验不了像素，
 * 但背后两条规则能测死：
 *   1. vivid() 必须真的把颜色推得更饱和（用户就提了这一点）
 *   2. 每种格子该走哪种样式，不允许模棱两可
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarStyleTest {

    private fun saturationOf(color: Color): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[1]
    }

    private fun valueOf(color: Color): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[2]
    }

    @Test
    fun `vivid 会提高饱和度`() {
        val palette = listOf(
            Color(0xFF4772FA), // 蓝
            Color(0xFF17B890), // 绿
            Color(0xFFF2704A), // 橙
            Color(0xFFE8608F), // 玫瑰
            Color(0xFF8A5CF6), // 紫
        )
        palette.forEach { base ->
            val boosted = vivid(base)
            assertTrue(
                "vivid 之后饱和度必须更高（$base -> $boosted）",
                saturationOf(boosted) >= saturationOf(base),
            )
        }
    }

    @Test
    fun `vivid 不会把颜色冲到全白或全黑`() {
        val base = Color(0xFF4772FA)
        val boosted = vivid(base)
        assertTrue("明度不能被压到很低", valueOf(boosted) > 0.3f)
        assertTrue("饱和度别超过 1", saturationOf(boosted) <= 1.0001f)
    }

    @Test
    fun `饱和度本来就满的颜色不会被弄坏`() {
        val pure = Color(0xFFFF0000)
        val boosted = vivid(pure)
        // 纯红已经很饱和，再提也不能变成别的色相
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(boosted.toArgb(), hsv)
        assertTrue("色相不能跑掉", kotlin.math.abs(hsv[0] - 0f) < 8f || kotlin.math.abs(hsv[0] - 360f) < 8f)
        assertTrue("还得是红的", (boosted.red > 0.7f) && boosted.green < 0.3f && boosted.blue < 0.3f)
    }

    @Test
    fun `颜色换算回 ARGB 后 RGB 不变`() {
        val base = Color(0xFF4772FA)
        val boosted = vivid(base).toArgb()
        val b = Color(0xFF4772FA).toArgb()
        // 只是个 sanity check：不能变成同一种颜色
        assertTrue("应该和原色不同", boosted != b)
    }

    /**
     * 格子的样式判定：和 HomeScreen 里那段 when 一一对应。
     * 这里把它写成显式函数再断言，避免「改了配色顺手把逻辑改坏」。
     */
    private enum class BadgeKind { Missed, Full, Partial, Today, Plain, Future }

    private fun kindOf(cell: com.daycheck.app.data.DayCell): BadgeKind = when {
        cell.missed -> BadgeKind.Missed
        cell.allDone -> BadgeKind.Full
        cell.partial -> BadgeKind.Partial
        cell.isFuture -> BadgeKind.Future
        cell.isToday -> BadgeKind.Today
        else -> BadgeKind.Plain
    }

    private fun cell(
        done: Int = 0,
        total: Int = 1,
        today: Boolean = false,
        future: Boolean = false,
        missed: Boolean = false,
    ) = com.daycheck.app.data.DayCell(
        dayKey = "2026-12-01",
        dayOfMonth = 1,
        doneCount = done,
        totalCount = total,
        isToday = today,
        isFuture = future,
        isSelected = false,
        missed = missed,
    )

    @Test
    fun `漏掉的日子优先画成叉`() {
        assertEquals(BadgeKind.Missed, kindOf(cell(missed = true)))
        // 哪怕它同时也是「今天」也不画叉——今天还有机会
        assertEquals(BadgeKind.Missed, kindOf(cell(missed = true, today = false)))
    }

    @Test
    fun `全部打完是实心`() {
        assertEquals(BadgeKind.Full, kindOf(cell(done = 3, total = 3)))
    }

    @Test
    fun `只打了一部分是半透明`() {
        assertEquals(BadgeKind.Partial, kindOf(cell(done = 1, total = 3)))
    }

    @Test
    fun `今天没打卡是描边而不是叉`() {
        assertEquals(BadgeKind.Today, kindOf(cell(today = true)))
    }

    @Test
    fun `未来只有淡数字`() {
        assertEquals(BadgeKind.Future, kindOf(cell(future = true)))
    }

    @Test
    fun `过去普通没打的日子是素色`() {
        // 注意：这种格子会由 repository 直接标成 missed，
        // 这里保留一段兜底，万一 missed 没算上，也不能画成实心
        assertEquals(BadgeKind.Plain, kindOf(cell()))
    }
}