package com.daycheck.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import com.daycheck.app.MainActivity
import com.daycheck.app.R
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.Habit
import com.daycheck.app.data.HabitStore
import com.daycheck.app.data.WidgetPrefs

/**
 * 组件渲染器（标准 RemoteViews）。
 *
 * 为什么不用 Glance：Glance 的 clickable 最终会包一层自己的会话调度，
 * 在部分桌面 / ROM 上点击会被静默吞掉 —— 现象就是「点圆圈没变化」。
 * 这里直接用 RemoteViews.setOnClickPendingIntent，这是系统文档里桌面点击的
 * 标准做法，不经过任何中间层。
 *
 * 两个尺寸共用这一份渲染代码，只是布局和尺寸参数不同。
 */
object WidgetRenderer {

    private const val REQ_TOGGLE = 1001
    private const val REQ_OPEN = 1002

    fun render(context: Context, wide: Boolean): RemoteViews {
        val store = HabitStore(context)
        val prefs = WidgetPrefs(context)
        val settings = store.settings()
        val today = DayKeys.todayKey(settings.resetHour)

        val layout = if (wide) R.layout.widget_2x1 else R.layout.widget_2x2
        val rv = RemoteViews(context.packageName, layout)

        val habit = settings.primaryHabitId?.let { store.habit(it) }
            ?: store.habits().firstOrNull()

        // ---- 背景：颜色 + 透明度 + 圆角，全画进位图 ----
        val plateColor = prefs.plateColorArgb()
        val alpha = prefs.plateAlpha()
        rv.setImageViewBitmap(R.id.plate, roundedPlate(colorWithAlpha(plateColor, alpha), wide))

        // ---- 点击：左圆圈打卡，右区域进 App ----
        // 关键的一步。用 FLAG_IMMUTABLE：Android 12+ 强制要求。
        rv.setOnClickPendingIntent(R.id.circle, togglePendingIntent(context))
        rv.setOnClickPendingIntent(R.id.open_area, openPendingIntent(context))

        if (habit == null) {
            rv.setTextViewText(R.id.name, "还没有打卡事件")
            rv.setTextViewText(R.id.streak, "点这里新建")
            rv.setImageViewBitmap(R.id.circle, WidgetArt.ring(dp(context, 44), prefs.textColorArgb()))
            return rv
        }

        val days = store.checkedDays(habit.id)
        val checked = store.checkedAt(habit.id, today) != null
        val streak = DayKeys.streak(days, today)
        // 组件上显示哪一种「连续」：连续打卡还是连续未打卡（设置里可选）
        val streakDisplay = prefs.streakDisplay()
        val streakText = when (streakDisplay) {
            com.daycheck.app.data.StreakDisplay.CHECKIN -> "连续 $streak 天"
            com.daycheck.app.data.StreakDisplay.MISSED -> {
                // 没有创建日就退到今天（不会往回数到盘古开天）
                val since = habit.addedDayKey.ifBlank { today }
                val missed = DayKeys.missedStreak(days, today, since)
                "未打卡 $missed 天"
            }
        }

        // ---- 圆圈：未打卡是描边，已打卡是实心 + 勾 ----
        val circleDp = if (wide) 44 else 52
        val circlePx = dp(context, circleDp)
        rv.setImageViewBitmap(
            R.id.circle,
            if (checked) WidgetArt.checked(circlePx, habit.colorArgb)
            else WidgetArt.ring(circlePx, habit.colorArgb),
        )
        rv.setContentDescription(
            R.id.circle,
            if (checked) "已打卡，点击取消" else "未打卡，点击打卡",
        )

        // ---- 文字 ----
        val onPlate = prefs.textColorArgb()
        val secondary = blend(onPlate, plateColor, 0.34f)
        rv.setTextViewText(R.id.name, habit.name)
        rv.setTextColor(R.id.name, secondary)
        rv.setTextViewText(R.id.streak, streakText)
        rv.setTextColor(R.id.streak, habit.colorArgb)

        // ---- 2×2 才有的最近 7 天圆点 ----
        if (!wide) {
            rv.setImageViewBitmap(
                R.id.dots,
                dotsBitmap(context, days, today, habit.colorArgb, prefs.dotsEmptyColor()),
            )
        }
        return rv
    }

    /**
     * 最近 7 天的点，直接画成一整条位图。
     *
     * 理由：RemoteViews 的 addView 只能塞进预先定义好的子布局，
     * 每个点的「实心/空心」要分别 set，索引不稳定；画成一张图最简单也最稳，
     * 系统只需要一次 setImageViewBitmap。
     */
    fun dotsBitmap(
        context: Context,
        days: Set<String>,
        today: String,
        accent: Int,
        empty: Int,
    ): Bitmap {
        val d = dp(context, 8)
        val gap = dp(context, 5)
        val w = d * 7 + gap * 6
        val bmp = createBitmap(w.coerceAtLeast(1), d.coerceAtLeast(1))
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 7) {
            val key = DayKeys.plusDays(today, (i - 6).toLong())
            paint.color = if (key in days) accent else empty
            val left = i * (d + gap)
            c.drawOval(RectF(left.toFloat(), 0f, (left + d).toFloat(), d.toFloat()), paint)
        }
        return bmp
    }

    /* ---------------- 背景 ---------------- */

    private fun roundedPlate(color: Int, wide: Boolean): Bitmap {
        // 组件尺寸不定，画一张足够大的图让 ImageView 拉伸；圆角用像素画进图里，
        // 拉伸后会有轻微变形，但圆角比例基本保持。这里画 400x400 再 fitXY。
        val size = 400
        val bmp = createBitmap(size, size)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val radius = if (wide) 60f else 66f
        c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return bmp
    }

    fun colorWithAlpha(color: Int, alphaPercent: Int): Int {
        val a = (alphaPercent.coerceIn(0, 100) * 255 / 100)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun blend(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )

    /* ---------------- PendingIntent ---------------- */

    private fun togglePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ToggleCheckInReceiver::class.java)
            .setAction(ToggleCheckInReceiver.ACTION_TOGGLE)
            // 加一个唯一的 data，避免多个组件的 PendingIntent 被系统当成同一个
            // （那样刷新一个会带上另一个的 extra）
            .setData(android.net.Uri.parse("daycheck://toggle/${System.identityHashCode(context)}"))
        return PendingIntent.getBroadcast(
            context,
            REQ_TOGGLE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = android.net.Uri.parse("daycheck://open")
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
}
