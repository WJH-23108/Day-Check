package com.daycheck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.daycheck.app.data.RecentItem
import com.daycheck.app.data.StatsState

private val WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 统计页。
 *
 * 上面是日历（月 / 年可切），下面是四张数字卡，再下面是打卡日志。
 * 颜色规则和主页日历一致：实心=打了，半透明=打了一部分，灰底=漏了（不画叉，
 * 因为这里格子小，叉会糊成一片）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: StatsState,
    accent: Color,
    yearMode: Boolean,
    onBack: () -> Unit,
    onToggleMode: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val vividAccent = vivid(accent)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("统计", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 月 / 年切换
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable(onClick = onToggleMode)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (yearMode) "年" else "月",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // ---------- 日历 ----------
            CalendarCard(
                state = state,
                accent = vividAccent,
                yearMode = yearMode,
                onPrev = onPrev,
                onNext = onNext,
            )

            Spacer(Modifier.height(16.dp))

            // ---------- 四张数字卡 ----------
            StatGrid(state, vividAccent)

            Spacer(Modifier.height(16.dp))

            // ---------- 日志 ----------
            LogCard(state)

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CalendarCard(
    state: StatsState,
    accent: Color,
    yearMode: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Arrow("‹", onPrev)
                Text(
                    text = if (yearMode) "${state.year}年" else state.month.format(HabitRepository.MONTH_TITLE),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                Arrow("›", onNext)
            }

            Spacer(Modifier.height(12.dp))

            if (yearMode) {
                YearGrid(state, accent)
            } else {
                MonthGrid(state.monthDays, accent)
            }

            Spacer(Modifier.height(12.dp))
            Legend(accent)
        }
    }
}

@Composable
private fun MonthGrid(days: List<DayCell>, accent: Color) {
    Row(Modifier.fillMaxWidth()) {
        WEEKDAYS.forEachIndexed { index, label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (index >= 5) 0.5f else 1f,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    days.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val cell = week.getOrNull(i)
                Box(
                    modifier = Modifier.weight(1f).height(34.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cell != null && !cell.empty) MonthBadge(cell, accent)
                }
            }
        }
    }
}

@Composable
private fun MonthBadge(cell: DayCell, accent: Color) {
    val bg = when {
        cell.allDone -> accent
        cell.partial -> accent.copy(alpha = 0.5f)
        cell.missed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val fg = when {
        cell.allDone || cell.partial -> Color.White
        cell.missed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        cell.isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        cell.isToday -> accent
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .then(
                if (cell.isToday && !cell.allDone) Modifier.border(1.5.dp, accent, CircleShape)
                else Modifier,
            )
            .background(bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cell.dayOfMonth.toString(),
            fontSize = 12.sp,
            color = fg,
            fontWeight = if (cell.isToday || cell.allDone) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

/** 年视图：12 个月，每个月的日子排成小网格，点一下能看到当月的密度。 */
@Composable
private fun YearGrid(state: StatsState, accent: Color) {
    // 三个月一行
    state.yearBlocks.chunked(3).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            row.forEach { block ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${block.month.monthValue}月",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    // 把一个月排成 7 列的小方块
                    val leading = StatsState.leadingBlanks(block.month)
                    val cells = buildList {
                        repeat(leading) { add(null) }
                        addAll(block.days)
                        while (size % 7 != 0) add(null)
                    }
                    cells.chunked(7).forEach { week ->
                        Row {
                            week.forEach { day ->
                                Box(
                                    modifier = Modifier
                                        .padding(1.dp)
                                        .size(7.dp)
                                        .background(
                                            when {
                                                day == null -> Color.Transparent
                                                day.level == 2 -> accent
                                                day.level == 1 -> accent.copy(alpha = 0.45f)
                                                day.isFuture -> MaterialTheme.colorScheme.surfaceVariant
                                                    .copy(alpha = 0.5f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    .copy(alpha = 0.18f)
                                            },
                                            RoundedCornerShape(2.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
            // 补满一行
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Legend(accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendDot(accent, "打了")
        LegendDot(accent.copy(alpha = 0.5f), "部分")
        LegendDot(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f), "漏了")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatGrid(state: StatsState, accent: Color) {
    Text(
        text = "打卡数据",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatCard("月打卡", state.monthCheckedDays, "天", accent, Modifier.weight(1f))
        StatCard("总打卡", state.totalCheckedDays, "天", accent, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 把分母也标出来：完成率 = 当月打卡天数 ÷ 当月总天数，一眼能对上
        StatCard(
            label = "月完成率",
            value = state.monthRatePercent,
            unit = "%",
            accent = accent,
            modifier = Modifier.weight(1f),
            sub = "${state.monthCheckedDays}/${state.monthDaysTotal} 天",
        )
        StatCard("最高连续", state.bestStreak, "天", accent, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    // 当前连续单独一条，窄卡片塞不下四个
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "当前连续",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${state.currentStreak} 天",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier,
    sub: String? = null,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text(
                    text = " $unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            if (sub != null) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LogCard(state: StatsState) {
    val monthLog = state.log.filter {
        DayKeys.toLocalDate(it.dayKey).let { d ->
            d.year == state.month.year && d.monthValue == state.month.monthValue
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "${state.month.monthValue}月打卡日志",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))

            if (monthLog.isEmpty()) {
                Text(
                    text = "这个月还没有记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                return@Column
            }

            monthLog.take(30).forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    )
                }
                LogRow(item)
            }
        }
    }
}

@Composable
private fun LogRow(item: RecentItem) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(vivid(Color(item.habit.colorArgb)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            text = DayKeys.toLocalDate(item.dayKey).format(HabitRepository.LOG_DATE),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 10.dp),
        )
        Text(
            text = item.habit.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        Text(
            text = timeOf(item.atMillis),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Arrow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

