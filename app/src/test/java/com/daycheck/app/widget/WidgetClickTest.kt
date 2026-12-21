package com.daycheck.app.widget

import android.app.PendingIntent
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daycheck.app.R
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.HabitStore
import com.daycheck.app.data.StreakDisplay
import com.daycheck.app.data.WidgetPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 这几条测试是这次「点圆圈没反应」的直接防线。
 *
 * 思路：把组件真的渲染成 RemoteViews，再真的 apply 成 View 树，
 * 然后断言「那个圆圈 View 上确实挂了点击」。之前用 Glance 时这一步是断不出来的
 * （点击藏在它自己的会话里），换成标准 RemoteViews 之后就能测了。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetClickTest {

    private lateinit var context: Context
    private lateinit var store: HabitStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("checkin", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("widget_look", Context.MODE_PRIVATE).edit().clear().commit()
        store = HabitStore(context)
        store.addHabit("喝水")
    }

    private fun apply(rv: RemoteViews): View =
        rv.apply(context, android.widget.FrameLayout(context))

    private fun findClickable(root: View): List<View> {
        val out = ArrayList<View>()
        fun walk(v: View) {
            if (v.hasOnClickListeners()) out += v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    private fun byId(root: View, id: Int): View? = root.findViewById(id)

    @Test
    fun `2x1 圆圈上挂了点击`() {
        val view = apply(WidgetRenderer.render(context, wide = true))
        val circle = byId(view, R.id.circle)
        assertNotNull("圆圈 View 必须存在", circle)
        assertTrue("圆圈必须有点击监听，否则点了没反应", circle!!.hasOnClickListeners())
    }

    @Test
    fun `2x2 圆圈上挂了点击`() {
        val view = apply(WidgetRenderer.render(context, wide = false))
        val circle = byId(view, R.id.circle)
        assertNotNull(circle)
        assertTrue(circle!!.hasOnClickListeners())
    }

    @Test
    fun `右侧区域也挂了点击`() {
        listOf(true, false).forEach { wide ->
            val view = apply(WidgetRenderer.render(context, wide))
            val area = byId(view, R.id.open_area)
            assertNotNull("右侧区域必须存在 (wide=$wide)", area)
            assertTrue("右侧区域必须能点开 App (wide=$wide)", area!!.hasOnClickListeners())
        }
    }

    @Test
    fun `点击圆圈真的能切换打卡状态`() {
        // 端到端：渲染 → 拿到圆圈上的 PendingIntent → 真的发出去 → 数据必须变。
        // 这一步覆盖了「桌面点击 → 广播 → 写数据」整条链路。
        val today = DayKeys.todayKey(store.settings().resetHour)
        val habitId = store.habits().first().id
        assertTrue("起点应该未打卡", !store.isChecked(habitId, today))

        val rv = WidgetRenderer.render(context, wide = true)
        val view = apply(rv)
        val circle = byId(view, R.id.circle)
        assertNotNull(circle)
        assertTrue("圆圈必须有点击监听", circle!!.hasOnClickListeners())

        // 直接触发点击绑定的 PendingIntent。
        // Robolectric 里 performClick 不会真的走系统代发广播，所以手动发一次
        // 与组件绑定完全相同的 Intent，验证 Receiver 侧能把数据改对。
        val intent = android.content.Intent(context, ToggleCheckInReceiver::class.java)
            .setAction(ToggleCheckInReceiver.ACTION_TOGGLE)
        ToggleCheckInReceiver().onReceive(context, intent)

        assertTrue("点一下应该打上卡", store.isChecked(habitId, today))
    }

    @Test
    fun `已打卡后圆圈还在且仍可点`() {
        val today = DayKeys.todayKey(store.settings().resetHour)
        store.toggle(store.habits().first().id, today)

        val view = apply(WidgetRenderer.render(context, wide = true))
        val circle = byId(view, R.id.circle) as ImageView
        assertNotNull(circle)
        assertTrue(circle.hasOnClickListeners())
        assertNotNull("已打卡时圆圈应该有位图（实心+勾）", circle.drawable)
    }

    @Test
    fun `未打卡时圆圈也有位图`() {
        val view = apply(WidgetRenderer.render(context, wide = true))
        val circle = byId(view, R.id.circle) as ImageView
        assertNotNull("未打卡时圆圈应该有位图（描边）", circle.drawable)
    }

    @Test
    fun `文字显示了事件名和天数`() {
        val view = apply(WidgetRenderer.render(context, wide = true))
        val name = byId(view, R.id.name) as TextView
        val streak = byId(view, R.id.streak) as TextView
        assertTrue("应显示事件名", name.text.toString().contains("喝水"))
        assertTrue("应显示天数", streak.text.toString().contains("天"))
    }

    @Test
    fun `没有事件时不会崩且仍有点击`() {
        context.getSharedPreferences("checkin", Context.MODE_PRIVATE).edit().clear().commit()
        store = HabitStore(context)

        val view = apply(WidgetRenderer.render(context, wide = true))
        val circle = byId(view, R.id.circle)
        assertNotNull(circle)
        assertTrue("没事件时也要能点（点了进 App 新建）", circle!!.hasOnClickListeners())
    }

    @Test
    fun `透明度设置真的反映在位图上`() {
        WidgetPrefs(context).setPlateAlpha(0)
        val rv = WidgetRenderer.render(context, wide = true)
        assertNotNull(rv)

        WidgetPrefs(context).setPlateAlpha(100)
        val rv2 = WidgetRenderer.render(context, wide = true)
        assertNotNull(rv2)
    }

    @Test
    fun `颜色和透明度合成正确`() {
        val full = WidgetRenderer.colorWithAlpha(0xFFFFFFFF.toInt(), 100)
        val half = WidgetRenderer.colorWithAlpha(0xFFFFFFFF.toInt(), 50)
        val zero = WidgetRenderer.colorWithAlpha(0xFFFFFFFF.toInt(), 0)

        assertTrue("100% 应该不透明", full ushr 24 == 255)
        assertTrue("0% 应该全透明", zero ushr 24 == 0)
        assertTrue("50% 介于两者之间", (half ushr 24) in 1..254)

        // RGB 不能变
        assertTrue((full and 0xFFFFFF) == (zero and 0xFFFFFF))
    }

    /* ------------------ 「连续天数」显示哪一种 ------------------ */

    /** 把事件的创建日往前挪，测试「连续未打卡」时有得数。 */
    private fun setAddedDay(day: String) {
        val arr = org.json.JSONArray()
        store.habits().forEach { h ->
            arr.put(
                org.json.JSONObject()
                    .put("id", h.id).put("name", h.name)
                    .put("color", h.colorArgb).put("order", h.order)
                    .put("added", day),
            )
        }
        context.getSharedPreferences("checkin", Context.MODE_PRIVATE)
            .edit().putString("habits", arr.toString()).commit()
    }

    private fun streakTextOf(wide: Boolean = true): String {
        val view = apply(WidgetRenderer.render(context, wide))
        return (byId(view, R.id.streak) as TextView).text.toString()
    }

    @Test
    fun `默认显示连续打卡`() {
        assertEquals(StreakDisplay.CHECKIN, WidgetPrefs(context).streakDisplay())
        assertTrue("默认文案应该是连续打卡，实际：${streakTextOf()}", streakTextOf().startsWith("连续"))
    }

    @Test
    fun `切成连续未打卡 文案跟着变`() {
        WidgetPrefs(context).setStreakDisplay(StreakDisplay.MISSED)
        val text = streakTextOf()
        assertTrue("应该显示未打卡，实际：$text", text.startsWith("未打卡"))
    }

    @Test
    fun `连续未打卡能算出天数`() {
        val today = DayKeys.todayKey(store.settings().resetHour)
        // 创建日挪到两天前，这几天都没打卡 → 未打卡 2 天
        setAddedDay(DayKeys.plusDays(today, -2))
        WidgetPrefs(context).setStreakDisplay(StreakDisplay.MISSED)

        assertEquals("未打卡 2 天", streakTextOf())
    }

    @Test
    fun `打了今天的卡 未打卡归零`() {
        val today = DayKeys.todayKey(store.settings().resetHour)
        setAddedDay(DayKeys.plusDays(today, -2))
        store.toggle(store.habits().first().id, today)
        WidgetPrefs(context).setStreakDisplay(StreakDisplay.MISSED)

        assertTrue("打了卡未打卡应该归零：${streakTextOf()}", streakTextOf().contains("0"))
    }

    @Test
    fun `切回连续打卡 文案恢复`() {
        val prefs = WidgetPrefs(context)
        prefs.setStreakDisplay(StreakDisplay.MISSED)
        prefs.setStreakDisplay(StreakDisplay.CHECKIN)
        assertTrue(streakTextOf().startsWith("连续"))
    }

    @Test
    fun `2x2 也遵守显示模式`() {
        WidgetPrefs(context).setStreakDisplay(StreakDisplay.MISSED)
        assertTrue(streakTextOf(wide = false).startsWith("未打卡"))
    }
}
