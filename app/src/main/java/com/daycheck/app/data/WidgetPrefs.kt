package com.daycheck.app.data

import android.content.Context

/** 组件上那个「连续天数」要显示哪一种。 */
enum class StreakDisplay {
    /** 连续打卡（默认）。 */
    CHECKIN,

    /** 连续未打卡。 */
    MISSED,
}

/**
 * 桌面组件自己的外观设置：底色、透明度、文字色。
 *
 * 和事件无关，所以单独存一份 —— 用户可能只想让组件淡淡的，不想动事件本身。
 */
class WidgetPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 背景底色。默认跟随事件色，也可以固定一个颜色。 */
    fun plateColorArgb(): Int = prefs.getInt(KEY_PLATE_COLOR, DEFAULT_PLATE_COLOR)

    fun setPlateColorArgb(color: Int) = prefs.edit().putInt(KEY_PLATE_COLOR, color).commit()

    /** 背景透明度：0 = 全透明，100 = 不透明。默认就是 100（不透明）。 */
    fun plateAlpha(): Int = prefs.getInt(KEY_ALPHA, DEFAULT_ALPHA)

    fun setPlateAlpha(percent: Int) =
        prefs.edit().putInt(KEY_ALPHA, percent.coerceIn(0, 100)).commit()

    /** 文字主色。深色底用浅字，浅色底用深字，所以也允许用户改。 */
    fun textColorArgb(): Int = prefs.getInt(KEY_TEXT_COLOR, DEFAULT_TEXT_COLOR)

    fun setTextColorArgb(color: Int) = prefs.edit().putInt(KEY_TEXT_COLOR, color).commit()

    /** 未打卡圆点（最近 7 天里空白的那几个）的颜色。 */
    fun dotsEmptyColor(): Int = prefs.getInt(KEY_DOTS_EMPTY, DEFAULT_DOTS_EMPTY)

    fun setDotsEmptyColor(color: Int) = prefs.edit().putInt(KEY_DOTS_EMPTY, color).commit()

    /** 组件上显示「连续打卡」还是「连续未打卡」。默认后者不选。 */
    fun streakDisplay(): StreakDisplay =
        if (prefs.getInt(KEY_STREAK_MODE, 0) == 1) StreakDisplay.MISSED else StreakDisplay.CHECKIN

    fun setStreakDisplay(mode: StreakDisplay) {
        prefs.edit().putInt(KEY_STREAK_MODE, if (mode == StreakDisplay.MISSED) 1 else 0).commit()
    }

    companion object {
        private const val PREFS_NAME = "widget_look"
        private const val KEY_PLATE_COLOR = "plate_color"
        private const val KEY_ALPHA = "plate_alpha"
        private const val KEY_TEXT_COLOR = "text_color"
        private const val KEY_DOTS_EMPTY = "dots_empty"
        private const val KEY_STREAK_MODE = "streak_mode"

        /** 浅色模式下的默认底色：白。深色模式在渲染时按系统判断再兜底。 */
        const val DEFAULT_PLATE_COLOR = 0xFFFFFFFF.toInt()
        const val DEFAULT_ALPHA = 100
        const val DEFAULT_TEXT_COLOR = 0xFF16181D.toInt()
        const val DEFAULT_DOTS_EMPTY = 0xFFE3E6EC.toInt()
    }
}
