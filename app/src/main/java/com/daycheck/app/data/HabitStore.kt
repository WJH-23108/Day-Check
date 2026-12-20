package com.daycheck.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 全部本地数据：事件、打卡记录、设置。
 *
 * 数据量很小（几个事件 × 一年 365 条），不值得上 Room。用 SharedPreferences：
 *   habits          → 一个 JSON 数组
 *   r|<habitId>|<dayKey> = 打卡时刻（毫秒）
 *   reset_hour / primary_habit → 设置
 *
 * 写入用 commit() 而不是 apply()：桌面组件在另一个进程读同一份文件，
 * apply() 是后台异步落盘，紧接着刷新组件可能读到旧值。
 */
class HabitStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateFromSingleHabitIfNeeded()
    }

    /* ----------------------------- 事件 ----------------------------- */

    fun habits(): List<Habit> {
        val raw = prefs.getString(KEY_HABITS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Habit(
                    id = id,
                    name = o.optString("name").ifBlank { "未命名" },
                    colorArgb = o.optInt("color", nextColorAt(i)),
                    order = o.optInt("order", i),
                    addedDayKey = o.optString("added").ifBlank { fallbackAddedDay(id) },
                )
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    fun habit(id: String): Habit? = habits().firstOrNull { it.id == id }

    /**
     * 老数据没有「创建日」这个字段。
     * 回落到这个事件最早的一条记录；连记录都没有，就当是今天建的，
     * 免得一装上新版，过去所有日子都被画成叉。
     */
    private fun fallbackAddedDay(habitId: String): String {
        val earliest = records()
            .filter { it.habitId == habitId }
            .minOfOrNull { it.dayKey }
        return earliest ?: DayKeys.todayKey(settings().resetHour)
    }

    /** 新建事件：颜色自动取「还没被用过」的下一个。 */
    fun addHabit(name: String): Habit {
        val existing = habits()
        val habit = Habit(
            id = UUID.randomUUID().toString().take(8),
            name = name.trim().ifBlank { "新事件" },
            colorArgb = pickNextColor(existing.map { it.colorArgb }),
            order = (existing.maxOfOrNull { it.order } ?: -1) + 1,
            addedDayKey = DayKeys.todayKey(settings().resetHour),
        )
        saveHabits(existing + habit)
        if (settings().primaryHabitId == null) setPrimaryHabit(habit.id)
        return habit
    }

    fun renameHabit(id: String, name: String) {
        val list = habits()
        saveHabits(list.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it })
    }

    fun deleteHabit(id: String) {
        saveHabits(habits().filterNot { it.id == id })
        // 连同它的记录一起删，不然日历上会留下幽灵
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith("$RECORD_PREFIX$id|") }
            .forEach { editor.remove(it) }
        editor.commit()
        if (settings().primaryHabitId == id) {
            setPrimaryHabit(habits().firstOrNull()?.id)
        }
    }

    /** 上移/下移，delta = -1 表示往上。 */
    fun moveHabit(id: String, delta: Int) {
        val list = habits().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return
        val moved = list.removeAt(index)
        list.add(target, moved)
        saveHabits(list.mapIndexed { i, h -> h.copy(order = i) })
    }

    private fun saveHabits(list: List<Habit>) {
        val arr = JSONArray()
        list.sortedBy { it.order }.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("name", h.name)
                    .put("color", h.colorArgb)
                    .put("order", h.order)
                    .put("added", h.addedDayKey),
            )
        }
        prefs.edit().putString(KEY_HABITS, arr.toString()).commit()
    }

    /* ----------------------------- 记录 ----------------------------- */

    fun records(): List<CheckInRecord> {
        val out = ArrayList<CheckInRecord>()
        for ((key, value) in prefs.all) {
            if (!key.startsWith(RECORD_PREFIX)) continue
            val millis = (value as? Long) ?: continue
            val parts = key.removePrefix(RECORD_PREFIX).split('|')
            if (parts.size != 2) continue
            out += CheckInRecord(parts[0], parts[1], millis)
        }
        return out
    }

    fun checkedAt(habitId: String, dayKey: String): Long? =
        prefs.getLong("$RECORD_PREFIX$habitId|$dayKey", -1L).takeIf { it > 0 }

    fun isChecked(habitId: String, dayKey: String): Boolean = checkedAt(habitId, dayKey) != null

    /** 某事件所有打过卡的日期。 */
    fun checkedDays(habitId: String): Set<String> =
        records().filter { it.habitId == habitId }.map { it.dayKey }.toSet()

    /** 切换某事件某天的状态，返回切换后是否已打卡。 */
    fun toggle(habitId: String, dayKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val key = "$RECORD_PREFIX$habitId|$dayKey"
        return if (prefs.contains(key)) {
            prefs.edit().remove(key).commit()
            false
        } else {
            prefs.edit().putLong(key, nowMillis).commit()
            true
        }
    }

    /* ----------------------------- 设置 ----------------------------- */

    fun settings(): AppSettings = AppSettings(
        resetHour = prefs.getInt(KEY_RESET_HOUR, DayKeys.DEFAULT_RESET_HOUR),
        primaryHabitId = prefs.getString(KEY_PRIMARY, null)?.takeIf { it.isNotBlank() },
    )

    fun setResetHour(hour: Int) {
        prefs.edit().putInt(KEY_RESET_HOUR, hour.coerceIn(0, 23)).commit()
    }

    fun setPrimaryHabit(id: String?) {
        prefs.edit().putString(KEY_PRIMARY, id).commit()
    }

    /* ------------------------- 导出 / 导入 ------------------------- */

    fun exportJson(): String {
        val habits = habits()
        val records = records()
        val settings = settings()
        val root = JSONObject()
            .put("format", "daycheck")
            .put("version", 2)
            .put("exportedAt", System.currentTimeMillis())
            .put("resetHour", settings.resetHour)
            // 主事件也要带上，否则导回来组件不知道该显示哪个
            .put("primaryHabitId", settings.primaryHabitId ?: "")
        root.put("habits", JSONArray().apply {
            habits.forEach { h ->
                put(
                    JSONObject()
                        .put("id", h.id).put("name", h.name)
                        .put("color", h.colorArgb).put("order", h.order)
                        // 创建日必须带上，否则导回来日历上会画出一大片叉
                        .put("added", h.addedDayKey),
                )
            }
        })
        root.put("records", JSONArray().apply {
            records.forEach { r ->
                put(
                    JSONObject()
                        .put("habitId", r.habitId)
                        .put("day", r.dayKey)
                        .put("at", r.atMillis),
                )
            }
        })
        return root.toString(2)
    }

    /**
     * 导入是「整份替换」，不是合并。
     * 合并要处理同一天冲突（保留哪条？），规则说不清，不如替换干净利落 ——
     * 调用方那边有二次确认。
     */
    fun importJson(text: String): ImportResult {
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: return ImportResult.Failure("这个文件不是有效的 JSON")
        if (root.optString("format") != "daycheck") {
            return ImportResult.Failure("不是本 App 导出的备份文件")
        }

        val habitsArr = root.optJSONArray("habits") ?: JSONArray()
        val habits = (0 until habitsArr.length()).mapNotNull { i ->
            val o = habitsArr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Habit(
                id = id,
                name = o.optString("name").ifBlank { "未命名" },
                colorArgb = o.optInt("color", nextColorAt(i)),
                order = o.optInt("order", i),
                addedDayKey = o.optString("added").takeIf { it.isNotBlank() }
                    // 老备份没有这个字段，就从这份备份里它最早的一条记录推
                    ?: (root.optJSONArray("records")?.let { arr ->
                        (0 until arr.length())
                            .mapNotNull { k -> arr.optJSONObject(k) }
                            .filter { it.optString("habitId") == id }
                            .mapNotNull { it.optString("day").takeIf { d -> d.isNotBlank() } }
                            .minOrNull()
                    }) ?: DayKeys.todayKey(settings().resetHour),
            )
        }
        if (habits.isEmpty()) return ImportResult.Failure("备份里没有任何事件")

        val editor = prefs.edit()
        // 先清空旧数据，再写入
        prefs.all.keys.filter { it.startsWith(RECORD_PREFIX) }.forEach { editor.remove(it) }
        editor.remove(KEY_HABITS)

        val recordsArr = root.optJSONArray("records") ?: JSONArray()
        for (i in 0 until recordsArr.length()) {
            val o = recordsArr.optJSONObject(i) ?: continue
            val habitId = o.optString("habitId")
            val day = o.optString("day")
            val at = o.optLong("at", 0L)
            if (habitId.isBlank() || day.isBlank() || at <= 0) continue
            editor.putLong("$RECORD_PREFIX$habitId|$day", at)
        }
        editor.putInt(KEY_RESET_HOUR, root.optInt("resetHour", DayKeys.DEFAULT_RESET_HOUR))
        val primary = root.optString("primaryHabitId").takeIf { it.isNotBlank() }
        // 备份里的主事件如果在新数据里不存在（比如手工改过备份文件），就回落到第一个
        editor.putString(
            KEY_PRIMARY,
            primary?.takeIf { id -> habits.any { it.id == id } } ?: habits.first().id,
        )
        editor.commit()

        saveHabits(habits)
        return ImportResult.Success(habits.size, recordsArr.length())
    }

    sealed class ImportResult {
        data class Success(val habitCount: Int, val recordCount: Int) : ImportResult()
        data class Failure(val reason: String) : ImportResult()
    }

    /* --------------------------- 迁移 --------------------------- */

    /**
     * v1 是单打卡项：habit_name / color_argb / d<dayKey>。
     * 装上 v2 时把那份数据变成一个事件，别让用户以为记录丢了。
     */
    private fun migrateFromSingleHabitIfNeeded() {
        if (prefs.contains(KEY_HABITS)) return
        val oldName = prefs.getString("habit_name", null) ?: return
        val oldColor = prefs.getInt("color_argb", 0).takeIf { it != 0 } ?: nextColorAt(0)
        val id = UUID.randomUUID().toString().take(8)

        val editor = prefs.edit()
        var migrated = 0
        for ((key, value) in prefs.all) {
            // v1 的记录 key 是 "d" + yyyy-MM-dd，长度正好 11
            if (!key.startsWith("d") || key.length != 11) continue
            val millis = (value as? Long) ?: continue
            editor.putLong("$RECORD_PREFIX$id|${key.substring(1)}", millis)
            editor.remove(key)
            migrated++
        }
        editor.commit()

        saveHabits(listOf(Habit(id, oldName, oldColor, 0)))
        setPrimaryHabit(id)
        if (migrated > 0) {
            // 保留原始字段作痕迹，方便排查；也可删掉
            prefs.edit().remove("habit_name").remove("color_argb").commit()
        }
    }

    companion object {
        private const val PREFS_NAME = "checkin"
        private const val KEY_HABITS = "habits"
        private const val KEY_RESET_HOUR = "reset_hour"
        private const val KEY_PRIMARY = "primary_habit"
        private const val RECORD_PREFIX = "r|"

        /**
         * 新建事件自动配的颜色。
         * 顺序挑「当前用得最少」的那个，所以前 8 个事件一定是 8 个不同颜色，
         * 第 9 个才开始重复。
         */
        val PALETTE = listOf(
            0xFF4772FA.toInt(), // 蓝
            0xFF17B890.toInt(), // 绿
            0xFFF2704A.toInt(), // 橙
            0xFFE8608F.toInt(), // 玫瑰
            0xFF8A5CF6.toInt(), // 紫
            0xFF0EA5E9.toInt(), // 天蓝
            0xFFF5A524.toInt(), // 琥珀
            0xFF10B981.toInt(), // 翡翠
        )

        private fun nextColorAt(index: Int): Int = PALETTE[index % PALETTE.size]

        fun pickNextColor(used: List<Int>): Int {
            val counts = PALETTE.associateWith { color -> used.count { it == color } }
            return PALETTE.minByOrNull { counts[it] ?: 0 } ?: PALETTE.first()
        }
    }
}
