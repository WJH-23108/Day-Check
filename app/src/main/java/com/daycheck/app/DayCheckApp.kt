package com.daycheck.app

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.HabitStore
import com.daycheck.app.widget.BaseWidgetProvider
import com.daycheck.app.widget.WidgetRefreshReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 把「凌晨 4 点跨天」这件事落实到两次刷新上：
 *   1. 一个精确闹钟（AlarmManager），到点就广播，组件立刻重画；
 *   2. 主机重启 / 改时间后重新排这个闹钟。
 *
 * 为什么要闹钟：DATE_CHANGED 是系统在**零点**发的，而我们是 4 点换天。
 * 如果只靠它，0 点到 4 点之间组件会错误地显示「昨天已打卡」的样子 ——
 * 其实那还是同一个「今天」。所以自己排一次 4 点的。
 */
class DayCheckApp : Application() {

    override fun onCreate() {
        super.onCreate()
        scheduleRollover(this)
        // App 起来时顺手对一次组件状态，防止上一晚闹钟被系统省电策略吞掉
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching { BaseWidgetProvider.refreshAll(this@DayCheckApp) }
        }
    }

    companion object {

        const val ACTION_ROLLOVER = "com.daycheck.app.action.ROLLOVER"
        private const val REQUEST_CODE = 4001

        fun scheduleRollover(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            // 换天时间可以在设置里改，所以每次排闹钟都要现读
            val resetHour = HabitStore(context).settings().resetHour
            val triggerAt = DayKeys.nextResetMillis(System.currentTimeMillis(), resetHour)
            val pending = rolloverIntent(context)

            // 跨天的瞬间最好准一点，但不值得为它申请精确闹钟权限（SCHEDULE_EXACT_ALARM），
            // 直接按系统允许的方式排：能精确就精确，不能就退到不精确。
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            runCatching {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pending,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pending,
                    )
                }
            }.onFailure {
                // 有些 ROM 会直接拒绝精确闹钟，退一步用普通闹钟，不至于完全没刷新
                runCatching {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
                }
            }
        }

        private fun rolloverIntent(context: Context): PendingIntent {
            val intent = Intent(context, WidgetRefreshReceiver::class.java)
                .setAction(ACTION_ROLLOVER)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
