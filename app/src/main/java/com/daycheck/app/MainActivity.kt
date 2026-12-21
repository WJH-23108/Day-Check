package com.daycheck.app

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.Habit
import com.daycheck.app.data.HabitRepository
import com.daycheck.app.data.HabitStore
import com.daycheck.app.data.WidgetPrefs
import com.daycheck.app.ui.DayCheckTheme
import com.daycheck.app.ui.HomeScreen
import com.daycheck.app.ui.SettingsScreen
import com.daycheck.app.ui.StatsScreen
import com.daycheck.app.widget.BaseWidgetProvider

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot() }
    }
}

private enum class Screen { Home, Settings, Stats }

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val store = remember { HabitStore(context) }
    val repository = remember { HabitRepository(context) }
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(Screen.Home) }
    var version by remember { mutableStateOf(0) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    // 统计页自己记着在看哪个月 / 哪一年，和主页那份选中日期互不干扰
    var statsMonth by remember { mutableStateOf(YearMonth.now()) }
    var statsYear by remember { mutableStateOf(YearMonth.now().year) }
    var statsYearMode by remember { mutableStateOf(false) }
    // 用户是在看「今天」还是翻到了过去某天。跨天时前者要跟着滚，后者不动。
    var followToday by remember { mutableStateOf(true) }
    var selectedDay by remember {
        mutableStateOf(DayKeys.todayKey(store.settings().resetHour))
    }
    var editing by remember { mutableStateOf<EditTarget?>(null) }

    // 从后台回来时重读：可能过了换天点，也可能在桌面组件上打过卡
    LifecycleResumeEffect(Unit) {
        val today = DayKeys.todayKey(store.settings().resetHour)
        if (followToday) selectedDay = today
        version++
        onPauseOrDispose { }
    }

    /*
     * App 一直开着跨过换天点的情况。
     *
     * 用 30 秒轮询「今天是哪天」即可：日期没变什么都不做，变了才触发重算。
     * 不做成精确定时器，是因为这点延迟对「昨天的叉什么时候出现」没有意义，
     * 但一直开着页面、第二天回来发现还是昨天，那是真会觉得坏了。
     */
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            val today = DayKeys.todayKey(store.settings().resetHour)
            if (followToday && selectedDay != today) {
                selectedDay = today
                version++
            } else if (!followToday) {
                // 停在过去的某天时也要刷，否则「昨天刚变成漏掉」这件事不会显示出来
                version++
            }
        }
    }

    val state = remember(version, selectedDay, month) {
        repository.load(selectedDay = selectedDay, month = month, nowMillis = System.currentTimeMillis())
    }
    val settings = remember(version) { store.settings() }
    val habits = remember(version) { store.habits() }
    val recordCount = remember(version) { store.records().size }
    val widgetPrefs = remember { WidgetPrefs(context) }
    val plateColor = remember(version) { widgetPrefs.plateColorArgb() }
    val plateAlpha = remember(version) { widgetPrefs.plateAlpha() }
    val widgetTextColor = remember(version) { widgetPrefs.textColorArgb() }
    val widgetStreakDisplay = remember(version) { widgetPrefs.streakDisplay() }

    val stats = remember(version, statsMonth, statsYear) {
        repository.loadStats(
            month = statsMonth,
            year = statsYear,
            nowMillis = System.currentTimeMillis(),
        )
    }

    val accentArgb = habits.firstOrNull { it.id == settings.primaryHabitId }?.colorArgb
        ?: habits.firstOrNull()?.colorArgb
        ?: HabitStore.PALETTE.first()
    val accent = Color(accentArgb)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(store.exportJson().toByteArray(Charsets.UTF_8))
            }
        }.onSuccess {
            toast(context, "已导出到所选文件")
        }.onFailure {
            toast(context, "导出失败：${it.message}")
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text == null) {
            toast(context, "读不到这个文件")
            return@rememberLauncherForActivityResult
        }
        when (val result = store.importJson(text)) {
            is HabitStore.ImportResult.Success -> {
                toast(context, "已导入 ${result.habitCount} 个事件、${result.recordCount} 条记录")
                selectedDay = DayKeys.todayKey(store.settings().resetHour)
                version++
                refreshWidget(context, scope)
            }
            is HabitStore.ImportResult.Failure -> toast(context, "导入失败：${result.reason}")
        }
    }

    DayCheckTheme(accentArgb = accentArgb) {
        when (screen) {
            Screen.Home -> Box(
                modifier = Modifier
                    .padding(WindowInsets.statusBars.asPaddingValues())
                    .padding(
                        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
            ) {
                HomeScreen(
                    state = state,
                    accent = accent,
                    onToggleHabit = { habitId ->
                        store.toggle(habitId, selectedDay)
                        version++
                        refreshWidget(context, scope)
                    },
                    onSelectDay = {
                        selectedDay = it
                        followToday = it == state.todayKey
                    },
                    onPrevMonth = { month = month.minusMonths(1) },
                    onNextMonth = { month = month.plusMonths(1) },
                    onBackToToday = {
                        selectedDay = DayKeys.todayKey(store.settings().resetHour)
                        month = YearMonth.now()
                        followToday = true
                    },
                    onOpenSettings = { screen = Screen.Settings },
                    onOpenStats = { screen = Screen.Stats },
                    onAddHabit = { editing = EditTarget.Add },
                )
            }

            Screen.Stats ->
                StatsScreen(
                    state = stats,
                    accent = accent,
                    yearMode = statsYearMode,
                    onBack = { screen = Screen.Home },
                    onToggleMode = { statsYearMode = !statsYearMode },
                    onPrev = {
                        if (statsYearMode) {
                            statsYear -= 1
                        } else {
                            statsMonth = statsMonth.minusMonths(1)
                            statsYear = statsMonth.year
                        }
                    },
                    onNext = {
                        if (statsYearMode) {
                            statsYear += 1
                        } else {
                            statsMonth = statsMonth.plusMonths(1)
                            statsYear = statsMonth.year
                        }
                    },
                )

            Screen.Settings ->
                SettingsScreen(
                    habits = habits,
                    settings = settings,
                    recordCount = recordCount,
                    onBack = { screen = Screen.Home },
                    onAddHabit = { editing = EditTarget.Add },
                    onRenameHabit = { editing = EditTarget.Rename(it) },
                    onDeleteHabit = { habit ->
                        store.deleteHabit(habit.id)
                        version++
                        refreshWidget(context, scope)
                    },
                    onMoveHabit = { habit, delta ->
                        store.moveHabit(habit.id, delta)
                        version++
                    },
                    onSetPrimary = { habit ->
                        store.setPrimaryHabit(habit.id)
                        version++
                        refreshWidget(context, scope)
                    },
                    onSetResetHour = { hour ->
                        store.setResetHour(hour)
                        selectedDay = DayKeys.todayKey(hour)
                        followToday = true
                        month = YearMonth.now()
                        version++
                        DayCheckApp.scheduleRollover(context)
                        refreshWidget(context, scope)
                    },
                    onExport = {
                        exportLauncher.launch("今儿打了吗-备份-${state.todayKey}.json")
                    },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    plateColor = plateColor,
                    plateAlpha = plateAlpha,
                    textColor = widgetTextColor,
                    onPlateColor = {
                        widgetPrefs.setPlateColorArgb(it)
                        version++
                        refreshWidget(context, scope)
                    },
                    onPlateAlpha = {
                        widgetPrefs.setPlateAlpha(it)
                        version++
                        refreshWidget(context, scope)
                    },
                    onTextColor = {
                        widgetPrefs.setTextColorArgb(it)
                        version++
                        refreshWidget(context, scope)
                    },
                    streakDisplay = widgetStreakDisplay,
                    onStreakDisplay = {
                        widgetPrefs.setStreakDisplay(it)
                        version++
                        refreshWidget(context, scope)
                    },
                )
        }

        when (val target = editing) {
            is EditTarget.Add -> NameDialog(
                title = "新建打卡事件",
                initial = "",
                placeholder = "比如：喝水、读书、健身",
                confirmLabel = "创建",
                onDismiss = { editing = null },
                onConfirm = { name ->
                    val habit = store.addHabit(name)
                    editing = null
                    selectedDay = state.todayKey
                    version++
                    refreshWidget(context, scope)
                    toast(context, "已创建「${habit.name}」")
                },
            )

            is EditTarget.Rename -> NameDialog(
                title = "改名字",
                initial = target.habit.name,
                placeholder = "事件名称",
                confirmLabel = "保存",
                onDismiss = { editing = null },
                onConfirm = { name ->
                    store.renameHabit(target.habit.id, name)
                    editing = null
                    version++
                    refreshWidget(context, scope)
                },
            )

            null -> Unit
        }
    }
}

private sealed interface EditTarget {
    data object Add : EditTarget
    data class Rename(val habit: Habit) : EditTarget
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(placeholder) },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

/** 主页面改完数据后，让桌面组件跟着变。会写图，别放主线程。 */
private fun refreshWidget(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
    scope.launch {
        withContext(Dispatchers.IO) {
            // 两个组件都刷：用户可能只放了其中一个，也可能两个都放
            runCatching { BaseWidgetProvider.refreshAll(context) }
        }
    }
}

private fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
