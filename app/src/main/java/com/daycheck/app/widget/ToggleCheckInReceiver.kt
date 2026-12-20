package com.daycheck.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.HabitStore

/**
 * 点组件左边圆圈时收到这个广播：切换「主事件」今天的打卡，然后重画组件。
 *
 * 走的是标准 RemoteViews.setOnClickPendingIntent —— 不经过 Glance 的会话调度，
 * 所以不会出现「点了没反应」。
 */
class ToggleCheckInReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE && intent.action != ACTION_TOGGLE_LEGACY) return

        val appContext = context.applicationContext
        val store = HabitStore(appContext)
        val settings = store.settings()
        val habit = settings.primaryHabitId?.let { store.habit(it) }
            ?: store.habits().firstOrNull()
            ?: return

        val today = DayKeys.todayKey(settings.resetHour)
        store.toggle(habit.id, today)

        // 立刻重画。onReceive 里直接做完，不 goAsync —— 画组件是纯内存+写图操作，
        // 很快，这样能保证用户松手时看到的就是新状态。
        BaseWidgetProvider.refreshAll(appContext)
    }

    companion object {
        const val ACTION_TOGGLE = "com.daycheck.app.action.TOGGLE"

        /** 旧版（Glance 时代）用过的心跳，留着兼容已放上桌面但还没更新的组件。 */
        const val ACTION_TOGGLE_LEGACY = "com.daycheck.app.action.TOGGLE_CHECK"
    }
}
