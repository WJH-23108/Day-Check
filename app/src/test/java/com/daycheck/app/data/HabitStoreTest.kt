package com.daycheck.app.data

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 多事件的存储：新建/改名/删除/排序、颜色自动分配、导出入、旧的单事件数据迁移。
 * 这些都是纯数据逻辑，Robolectric 提供 SharedPreferences 就够。
 */
@RunWith(RobolectricTestRunner::class)
class HabitStoreTest {

    private fun newStore(): HabitStore =
        HabitStore(ApplicationProvider.getApplicationContext())

    private fun clean() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun `新建事件按调色板顺序自动配色`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        val b = store.addHabit("读书")
        val c = store.addHabit("健身")

        assertEquals(HabitStore.PALETTE[0], a.colorArgb)
        assertEquals(HabitStore.PALETTE[1], b.colorArgb)
        assertEquals(HabitStore.PALETTE[2], c.colorArgb)
        // 三个颜色互不相同
        assertEquals(3, setOf(a.colorArgb, b.colorArgb, c.colorArgb).size)
    }

    @Test
    fun `超过调色板长度后颜色开始复用`() {
        clean()
        val store = newStore()
        val all = (0 until HabitStore.PALETTE.size + 2).map { store.addHabit("事件$it") }
        // 前 8 个一定各不相同
        assertEquals(
            HabitStore.PALETTE.size,
            all.take(HabitStore.PALETTE.size).map { it.colorArgb }.toSet().size,
        )
        // 第 9 个回到第 1 个颜色
        assertEquals(all[0].colorArgb, all[HabitStore.PALETTE.size].colorArgb)
    }

    @Test
    fun `第一个事件自动成为主事件`() {
        clean()
        val store = newStore()
        val first = store.addHabit("喝水")
        assertEquals(first.id, store.settings().primaryHabitId)

        // 第二个不会抢
        store.addHabit("读书")
        assertEquals(first.id, store.settings().primaryHabitId)
    }

    @Test
    fun `改名`() {
        clean()
        val store = newStore()
        val h = store.addHabit("喝水")
        store.renameHabit(h.id, "多喝水")
        assertEquals("多喝水", store.habit(h.id)?.name)
    }

    @Test
    fun `空名字不会把事件名清掉`() {
        clean()
        val store = newStore()
        val h = store.addHabit("喝水")
        store.renameHabit(h.id, "   ")
        assertEquals("喝水", store.habit(h.id)?.name)
    }

    @Test
    fun `删除事件会连它的记录一起删`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        val b = store.addHabit("读书")
        store.toggle(a.id, "2026-12-20")
        store.toggle(a.id, "2026-12-21")
        store.toggle(b.id, "2026-12-21")

        store.deleteHabit(a.id)

        assertNull(store.habit(a.id))
        assertEquals(0, store.checkedDays(a.id).size)
        // 别的事件的记录不能受影响
        assertEquals(1, store.checkedDays(b.id).size)
    }

    @Test
    fun `删掉主事件后主事件自动落到剩下第一个`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        val b = store.addHabit("读书")
        store.deleteHabit(a.id)
        assertEquals(b.id, store.settings().primaryHabitId)
    }

    @Test
    fun `排序上移下移`() {
        clean()
        val store = newStore()
        val a = store.addHabit("A")
        val b = store.addHabit("B")
        val c = store.addHabit("C")

        assertEquals(listOf("A", "B", "C"), store.habits().map { it.name })

        store.moveHabit(c.id, -1)
        assertEquals(listOf("A", "C", "B"), store.habits().map { it.name })

        store.moveHabit(a.id, 1)
        assertEquals(listOf("C", "A", "B"), store.habits().map { it.name })

        // 已经在最上还往上移，应该没变化也不会崩
        store.moveHabit(c.id, -1)
        assertEquals(listOf("C", "A", "B"), store.habits().map { it.name })
    }

    @Test
    fun `打卡切换`() {
        clean()
        val store = newStore()
        val h = store.addHabit("喝水")

        assertFalse(store.isChecked(h.id, "2026-12-21"))
        assertTrue(store.toggle(h.id, "2026-12-21"))
        assertTrue(store.isChecked(h.id, "2026-12-21"))
        assertFalse(store.toggle(h.id, "2026-12-21"))
        assertFalse(store.isChecked(h.id, "2026-12-21"))
    }

    @Test
    fun `两个事件同一天互不影响`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        val b = store.addHabit("读书")
        store.toggle(a.id, "2026-12-21")

        assertTrue(store.isChecked(a.id, "2026-12-21"))
        assertFalse(store.isChecked(b.id, "2026-12-21"))
    }

    @Test
    fun `补打过去某天`() {
        clean()
        val store = newStore()
        val h = store.addHabit("喝水")
        store.toggle(h.id, "2026-12-01")
        assertTrue(store.isChecked(h.id, "2026-12-01"))
        assertEquals(setOf("2026-12-01"), store.checkedDays(h.id))
    }

    @Test
    fun `换天时间可改且能读回`() {
        clean()
        val store = newStore()
        assertEquals(DayKeys.DEFAULT_RESET_HOUR, store.settings().resetHour)
        store.setResetHour(0)
        assertEquals(0, store.settings().resetHour)
        store.setResetHour(6)
        assertEquals(6, store.settings().resetHour)
    }

    @Test
    fun `换天时间超出范围会被夹住`() {
        clean()
        val store = newStore()
        store.setResetHour(99)
        assertEquals(23, store.settings().resetHour)
        store.setResetHour(-5)
        assertEquals(0, store.settings().resetHour)
    }

    @Test
    fun `导出再导入能原样还原`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        val b = store.addHabit("读书")
        store.toggle(a.id, "2026-12-20")
        store.toggle(a.id, "2026-12-21")
        store.toggle(b.id, "2026-12-21")
        store.setResetHour(3)
        store.setPrimaryHabit(b.id)

        val json = store.exportJson()

        // 清空后导入
        clean()
        val restored = newStore()
        val result = restored.importJson(json)
        assertTrue(result is HabitStore.ImportResult.Success)
        assertEquals(2, restored.habits().size)
        assertEquals(3, restored.records().size)
        assertEquals(3, restored.settings().resetHour)
        assertEquals(b.id, restored.settings().primaryHabitId)
        assertTrue(restored.isChecked(a.id, "2026-12-20"))
        assertTrue(restored.isChecked(b.id, "2026-12-21"))
        assertEquals("喝水", restored.habit(a.id)?.name)
        assertEquals(a.colorArgb, restored.habit(a.id)?.colorArgb)
    }

    @Test
    fun `导入会整份替换而不是合并`() {
        clean()
        val store = newStore()
        val a = store.addHabit("喝水")
        store.toggle(a.id, "2026-12-20")
        val json = store.exportJson()

        // 再加一个事件和记录，然后导入旧备份
        val b = store.addHabit("读书")
        store.toggle(b.id, "2026-12-21")

        store.importJson(json)

        assertNull(store.habit(b.id))
        assertEquals(1, store.habits().size)
        assertEquals(1, store.records().size)
    }

    @Test
    fun `导入垃圾文件会报错而不是崩`() {
        clean()
        val store = newStore()
        assertTrue(store.importJson("这不是 json") is HabitStore.ImportResult.Failure)
        assertTrue(store.importJson("""{"a":1}""") is HabitStore.ImportResult.Failure)
        assertTrue(store.importJson("""{"format":"other"}""") is HabitStore.ImportResult.Failure)
    }

    @Test
    fun `旧版单事件数据会迁移成一个事件`() {
        clean()
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE)
        // 模拟 v1 存下的东西
        prefs.edit()
            .putString("habit_name", "每天喝水")
            .putInt("color_argb", 0xFF4772FA.toInt())
            .putLong("d2026-12-19", 1000L)
            .putLong("d2026-12-20", 2000L)
            .commit()

        val store = newStore()
        val habits = store.habits()
        assertEquals(1, habits.size)
        assertEquals("每天喝水", habits[0].name)
        assertEquals(0xFF4772FA.toInt(), habits[0].colorArgb)

        // 记录必须跟过来，不能丢
        val days = store.checkedDays(habits[0].id)
        assertEquals(setOf("2026-12-19", "2026-12-20"), days)
        assertEquals(2000L, store.checkedAt(habits[0].id, "2026-12-20"))

        // 迁移只做一次：再构造一个 store 不会多出一个事件
        val again = HabitStore(ctx)
        assertEquals(1, again.habits().size)
    }

    @Test
    fun `已经迁移过的不会被重复迁移`() {
        clean()
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = ctx.getSharedPreferences("checkin", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putString("habits", """[{"id":"x","name":"已有","color":123,"order":0}]""")
            .putString("habit_name", "旧的")
            .commit()

        val store = HabitStore(ctx)
        assertEquals(listOf("已有"), store.habits().map { it.name })
    }

    @Test
    fun `主事件的 id 找不到时会回落到第一个事件`() {
        clean()
        val store = newStore()
        store.addHabit("喝水")
        store.setPrimaryHabit("不存在的id")

        // 组件读快照时就是在做这件事
        val settings = store.settings()
        val fallback = settings.primaryHabitId?.let { store.habit(it) } ?: store.habits().firstOrNull()
        assertNotNull(fallback)
        assertEquals("喝水", fallback?.name)
    }
}
