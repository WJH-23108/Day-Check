package com.daycheck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daycheck.app.BuildConfig
import com.daycheck.app.data.AppSettings
import com.daycheck.app.data.CheckInRecord
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.Habit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    habits: List<Habit>,
    settings: AppSettings,
    recordCount: Int,
    onBack: () -> Unit,
    onAddHabit: () -> Unit,
    onRenameHabit: (Habit) -> Unit,
    onDeleteHabit: (Habit) -> Unit,
    onMoveHabit: (Habit, Int) -> Unit,
    onSetPrimary: (Habit) -> Unit,
    onSetResetHour: (Int) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    plateColor: Int,
    plateAlpha: Int,
    textColor: Int,
    onPlateColor: (Int) -> Unit,
    onPlateAlpha: (Int) -> Unit,
    onTextColor: (Int) -> Unit,
    streakDisplay: com.daycheck.app.data.StreakDisplay,
    onStreakDisplay: (com.daycheck.app.data.StreakDisplay) -> Unit,
) {
    var resetPickerOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Habit?>(null) }
    var importConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle("事件管理") }

            items(habits, key = { it.id }) { habit ->
                HabitManageRow(
                    habit = habit,
                    isPrimary = settings.primaryHabitId == habit.id,
                    canMoveUp = habits.indexOf(habit) > 0,
                    canMoveDown = habits.indexOf(habit) < habits.lastIndex,
                    onRename = { onRenameHabit(habit) },
                    onDelete = { deleteTarget = habit },
                    onMoveUp = { onMoveHabit(habit, -1) },
                    onMoveDown = { onMoveHabit(habit, 1) },
                    onSetPrimary = { onSetPrimary(habit) },
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                        .clickable(onClick = onAddHabit)
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "新建事件（颜色自动分配）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            item { SectionTitle("打卡") }

            item {
                SettingRow(
                    title = "换天时间",
                    value = if (settings.resetHour == 0) "0 点（自然零点）"
                    else "凌晨 ${settings.resetHour} 点",
                    onClick = { resetPickerOpen = true },
                )
            }

            item {
                SettingRow(
                    title = "数据",
                    value = "共 $recordCount 条打卡记录",
                    onClick = null,
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(onClick = onExport, modifier = Modifier.weight(1f)) {
                        Text("导出备份")
                    }
                    TextButton(onClick = { importConfirm = true }, modifier = Modifier.weight(1f)) {
                        Text("导入备份")
                    }
                }
            }

            item { SectionTitle("桌面组件") }

            item {
                WidgetAppearancePanel(
                    plateColor = plateColor,
                    alphaPercent = plateAlpha,
                    textColor = textColor,
                    streakDisplay = streakDisplay,
                    onPlateColor = onPlateColor,
                    onAlpha = onPlateAlpha,
                    onTextColor = onTextColor,
                    onStreakDisplay = onStreakDisplay,
                )
            }

            item { SectionTitle("关于") }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "今儿打了吗  v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "一个只做每日打卡的小工具。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(
                            text = "· 主页面点日历选日期，可以补打过去的日子\n" +
                                "· 桌面组件只显示「主事件」，其余在主页打\n" +
                                "· 每天 ${settings.resetHour} 点算新的一天\n" +
                                "· 数据只存本机，没有网络请求",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (resetPickerOpen) {
        ResetHourDialog(
            current = settings.resetHour,
            onDismiss = { resetPickerOpen = false },
            onPick = {
                onSetResetHour(it)
                resetPickerOpen = false
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除「${target.name}」？") },
            text = { Text("它下面所有打卡记录会一起删掉，无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteHabit(target)
                    deleteTarget = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }

    if (importConfirm) {
        AlertDialog(
            onDismissRequest = { importConfirm = false },
            title = { Text("导入备份？") },
            text = { Text("当前所有事件和记录会被备份文件覆盖，无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    onImport()
                    importConfirm = false
                }) {
                    Text("覆盖导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { importConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun HabitManageRow(
    habit: Habit,
    isPrimary: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSetPrimary: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(Color(habit.colorArgb), CircleShape),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp)
                .clickable(onClick = onRename),
        ) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isPrimary) "桌面组件显示这个" else "点名字可改名",
                style = MaterialTheme.typography.labelSmall,
                color = if (isPrimary) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!isPrimary) {
            TextButton(onClick = onSetPrimary) {
                Text("设为主", fontSize = 11.sp)
            }
        }
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = "上移",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (canMoveUp) 1f else 0.25f,
                ),
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = "下移",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (canMoveDown) 1f else 0.25f,
                ),
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 15.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResetHourDialog(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("几点算新的一天？") },
        text = {
            Column {
                Text(
                    text = "0 点到这个时间之间打卡，仍算前一天。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                DayKeys.RESET_HOUR_CHOICES.forEach { hour ->
                    val label = when (hour) {
                        0 -> "0 点（自然零点）"
                        12 -> "中午 12 点"
                        else -> "凌晨 $hour 点"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(hour) }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (hour == current) {
                            Text(
                                text = "当前",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}
