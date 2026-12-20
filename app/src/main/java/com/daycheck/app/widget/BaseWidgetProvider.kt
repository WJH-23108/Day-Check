package com.daycheck.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * 组件基类（标准 AppWidgetProvider，不是 Glance）。
 *
 * 两个尺寸各有一个子类，区别只是 wide=true/false 和各自的 provider xml。
 */
abstract class BaseWidgetProvider : AppWidgetProvider() {

    /** true = 2×1，false = 2×2。 */
    protected abstract val wide: Boolean

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            runCatching {
                appWidgetManager.updateAppWidget(id, WidgetRenderer.render(context, wide))
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        // 尺寸变了就重画一次（虽然 resizeMode=none，某些桌面仍会调）
        runCatching {
            appWidgetManager.updateAppWidget(appWidgetId, WidgetRenderer.render(context, wide))
        }
    }

    companion object {
        /** 把所有组件实例都重画一遍。数据变化后调用。 */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            listOf(
                CheckInWidget2x1Provider::class.java to true,
                CheckInWidget2x2Provider::class.java to false,
            ).forEach { (klass, wide) ->
                val ids = runCatching {
                    manager.getAppWidgetIds(ComponentName(context, klass))
                }.getOrDefault(IntArray(0))
                ids.forEach { id ->
                    runCatching {
                        manager.updateAppWidget(id, WidgetRenderer.render(context, wide))
                    }
                }
            }
        }

        fun refreshAllAsync(context: Context) {
            refreshAll(context.applicationContext)
        }
    }
}

/** 2×1 组件。 */
class CheckInWidget2x1Provider : BaseWidgetProvider() {
    override val wide: Boolean = true
}

/** 2×2 组件。 */
class CheckInWidget2x2Provider : BaseWidgetProvider() {
    override val wide: Boolean = false
}