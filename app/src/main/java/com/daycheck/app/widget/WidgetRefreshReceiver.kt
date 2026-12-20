package com.daycheck.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daycheck.app.DayCheckApp

/**
 * 跨天时把组件重画一遍。
 *
 * 组件自己不知道「过了换天时间」，不管的话今天打的勾会一直挂到下次打开 App。
 * 这里监听换天闹钟、系统时间/时区变更、开机，每次重画完顺手排下一次闹钟。
 */
class WidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED) return

        val appContext = context.applicationContext
        DayCheckApp.scheduleRollover(appContext)
        BaseWidgetProvider.refreshAll(appContext)
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            DayCheckApp.ACTION_ROLLOVER,
        )
    }
}
