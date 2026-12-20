package com.daycheck.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daycheck.app.data.DayCell
import com.daycheck.app.data.DayKeys
import com.daycheck.app.data.HabitRepository
import com.daycheck.app.data.HabitRow
import com.daycheck.app.data.HomeState
import com.daycheck.app.data.RecentItem
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun HomeScreen(
    state: HomeState,
    accent: Color,
    onToggleHabit: (String) -> Unit,
    onSelectDay: (String) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBackToToday: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onAddHabit: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Header(
                selectedDay = state.selectedDay,
                onOpenSettings = onOpenSettings,
                onOpenStats = onOpenStats,
            )
            Spacer(Modifier.height(14.dp))

            CalendarCard(state, accent, onSelectDay, onPrevMonth, onNextMonth)
            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (state.isToday) "今天" else dayTitle(state.selectedDay),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (!state.isToday) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(accent.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .clickable(onClick = onBackToToday)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text("回到今天", fontSize = 11.sp, color = accent)
                            }
                        }
                    }
                    Text(
                        text = if (state.isToday) dayTitle(state.selectedDay)
                        else "正在看过去的记录，点圆圈可以补打或取消",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (state.hasHabits) {
                    Text(
                        text = "${state.doneCount}/${state.rows.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }

            if (state.hasHabits) {
                Spacer(Modifier.height(8.dp))
                ProgressBar(
                    fraction = if (state.rows.isEmpty()) 0f else state.doneCount.toFloat() / state.rows.size,
                    accent = accent,
                )
            }

            Spacer(Modifier.height(14.dp))

            if (!state.hasHabits) {
                EmptyHabits(accent, onAddHabit)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.rows.forEach { row ->
                        HabitCard(
                            row = row,
                            dayKey = state.selectedDay,
                            onToggle = { onToggleHabit(row.habit.id) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                AddHabitRow(onAddHabit)
            }

            Spacer(Modifier.height(20.dp))
            RecentCard(state.recent)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Header(
    selectedDay: String,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "今儿打了吗",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = DayKeys.toLocalDate(selectedDay).format(HabitRepository.DAY_TITLE),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        // 设置入口：之前漏了，这是必须有的
        IconButton(onClick = onOpenStats) {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = "统计",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "设置",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .background(accent, CircleShape),
        )
    }
}

@Composable
private fun HabitCard(row: HabitRow, dayKey: String, onToggle: () -> Unit) {
    val color = Color(row.habit.colorArgb)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (row.checked) color.copy(alpha = 0.08f)
            else MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckDot(
                checked = row.checked,
                color = color,
                size = 38.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = row.habit.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append("连续 ${row.streak} 天")
                        val at = row.checkedAtMillis
                        if (at != null) {
                            append(" · ")
                            append(timeOf(at))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            // 最近 7 天的小点，指着选中那一天往前数
            Row(verticalAlignment = Alignment.CenterVertically) {
                row.last7.forEachIndexed { index, done ->
                    if (index > 0) Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                if (done) color else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

/** 列表里那个圆圈：未打卡是描边圆，打卡后变实心 + 白勾。 */
@Composable
fun CheckDot(checked: Boolean, color: Color, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = androidx.compose.ui.geometry.Offset(
            this.size.width / 2f,
            this.size.height / 2f,
        )
        if (checked) {
            drawCircle(color = color, radius = radius, center = center)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(this@Canvas.size.width * 0.29f, this@Canvas.size.height * 0.52f)
                lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.67f)
                lineTo(this@Canvas.size.width * 0.72f, this@Canvas.size.height * 0.36f)
            }
            drawPath(
                path = path,
                color = Color.White,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = radius * 0.22f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        } else {
            drawCircle(
                color = color,
                radius = radius - 3.dp.toPx(),
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun AddHabitRow(onAddHabit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable(onClick = onAddHabit)
            .padding(vertical = 12.dp, horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "新建一个打卡事件",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun EmptyHabits(accent: Color, onAddHabit: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAddHabit),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "还没有打卡事件",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "点这里建第一个，颜色会自动分配",
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun CalendarCard(
    state: HomeState,
    accent: Color,
    onSelectDay: (String) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.month.format(HabitRepository.MONTH_TITLE),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MonthArrow("‹", onPrevMonth)
                Spacer(Modifier.width(6.dp))
                MonthArrow("›", onNextMonth)
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                WEEKDAY_LABELS.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            state.calendarDays.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val cell = week.getOrNull(i)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (cell != null && !cell.empty) {
                                DayBadge(cell, accent, dayKey = cell.dayKey, onSelectDay)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 日历里的一格。
 *
 * 视觉规则（参考滴答清单那种，但按「打卡本」的语义调整）：
 *   · 打过卡      → 整格高饱和实心圆 + 白字，最显眼
 *   · 打过一部分  → 半饱和实心（还差几项）
 *   · 漏了（过去）→ 灰底圆 + 一个叉，不写数字 —— 叉本身就是信息
 *   · 今天未打卡  → 描边圈 + 主色数字（还有机会，不打叉）
 *   · 未来        → 只有淡淡的数字
 */
@Composable
private fun DayBadge(cell: DayCell, accent: Color, dayKey: String, onSelectDay: (String) -> Unit) {
    // 高饱和：把主色往纯色方向提一点，比原来那个 alpha 叠色更「实」
    val vivid = vivid(accent)
    val bg = when {
        cell.allDone -> vivid
        cell.partial -> vivid.copy(alpha = 0.55f)
        cell.missed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
        cell.isSelected -> vivid.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val fg = when {
        cell.allDone -> Color.White
        cell.partial -> Color.White
        cell.missed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        cell.isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
        cell.isToday -> vivid
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .size(31.dp)
            // 未来的日子点了也没用，直接不给点击
            .then(
                if (cell.isFuture) Modifier
                else Modifier.clickable { onSelectDay(dayKey) },
            )
            .then(
                // 选中态再加一圈描边，和「今天」区分开
                if (cell.isSelected && !cell.allDone && !cell.partial) {
                    Modifier.border(1.5.dp, vivid, CircleShape)
                } else {
                    Modifier
                },
            )
            .background(bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (cell.missed) {
            // 未打卡：打叉，不写数字
            CrossMark(fg)
        } else {
            Text(
                text = cell.dayOfMonth.toString(),
                fontSize = 12.sp,
                color = fg,
                fontWeight = if (cell.isToday || cell.allDone) FontWeight.Bold
                else FontWeight.Normal,
            )
        }
    }
}

/** 一个小小的叉，用两条线画，比字符 × 更规整。 */
@Composable
private fun CrossMark(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(11.dp)) {
        val w = 1.6.dp.toPx()
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(w, w),
            end = androidx.compose.ui.geometry.Offset(size.width - w, size.height - w),
            strokeWidth = w,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width - w, w),
            end = androidx.compose.ui.geometry.Offset(w, size.height - w),
            strokeWidth = w,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

/** 把颜色往「更饱和」推一点：降亮度、提纯度，看起来更实。 */
internal fun vivid(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (color.red * 255).toInt(),
        (color.green * 255).toInt(),
        (color.blue * 255).toInt(),
        hsv,
    )
    hsv[1] = (hsv[1] * 1.18f).coerceAtMost(1f)   // 饱和度 +18%
    hsv[2] = (hsv[2] * 0.92f).coerceAtLeast(0.35f) // 明度 -8%，别太浅
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
private fun MonthArrow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

@Composable
private fun RecentCard(recent: List<RecentItem>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "最近打卡",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))

            if (recent.isEmpty()) {
                Text(
                    text = "还没有记录。上面点一下圆圈就算打上了。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                return@Column
            }

            recent.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(item.habit.colorArgb), CircleShape),
                    )
                    Text(
                        text = item.habit.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp),
                    )
                    Text(
                        text = DayKeys.toLocalDate(item.dayKey).format(HabitRepository.RECORD_DATE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeOf(item.atMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun dayTitle(dayKey: String): String =
    DayKeys.toLocalDate(dayKey).format(HabitRepository.DAY_TITLE)

internal fun timeOf(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(HabitRepository.RECORD_TIME)
