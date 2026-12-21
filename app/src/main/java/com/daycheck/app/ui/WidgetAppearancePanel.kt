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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daycheck.app.data.StreakDisplay

/**
 * 组件外观面板：透明度 + 背景色 + 文字色。
 *
 * 这里给的是一组预设色块，不是任意取色器 —— 预设能保证任意组合下文字都看得清，
 * 一个自由取色器很容易调出「白底白字」那种没法用的状态。
 */
@Composable
fun WidgetAppearancePanel(
    plateColor: Int,
    alphaPercent: Int,
    textColor: Int,
    streakDisplay: StreakDisplay,
    onPlateColor: (Int) -> Unit,
    onAlpha: (Int) -> Unit,
    onTextColor: (Int) -> Unit,
    onStreakDisplay: (StreakDisplay) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "桌面组件设置",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "改完立刻生效，不用重新添加组件",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )

            Spacer(Modifier.height(14.dp))

            // ---- 天数的口径：连续打卡 / 连续未打卡 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "显示天数",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreakChip(
                        label = "连续打卡",
                        selected = streakDisplay == StreakDisplay.CHECKIN,
                        onClick = { onStreakDisplay(StreakDisplay.CHECKIN) },
                    )
                    StreakChip(
                        label = "连续未打卡",
                        selected = streakDisplay == StreakDisplay.MISSED,
                        onClick = { onStreakDisplay(StreakDisplay.MISSED) },
                    )
                }
            }
            Text(
                text = "「连续未打卡」从昨天往前数，今天还没打不算断；今天打了卡就归零。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(12.dp))

            // ---- 透明度 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "透明度",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp),
                )
                Slider(
                    value = alphaPercent.toFloat(),
                    onValueChange = { onAlpha(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                Text(
                    text = "$alphaPercent%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(44.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            // ---- 背景色 ----
            SwatchRow(
                label = "背景",
                colors = PLATE_COLORS,
                selected = plateColor,
                onPick = onPlateColor,
            )

            Spacer(Modifier.height(10.dp))

            // ---- 文字色 ----
            SwatchRow(
                label = "文字",
                colors = TEXT_COLORS,
                selected = textColor,
                onPick = onTextColor,
            )
        }
    }
}

@Composable
private fun StreakChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwatchRow(
    label: String,
    colors: List<Int>,
    selected: Int,
    onPick: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp),
        )
        colors.forEach { argb ->
            val chosen = argb == selected
            Box(
                modifier = Modifier
                    .size(if (chosen) 30.dp else 24.dp)
                    .background(Color(argb), CircleShape)
                    .border(
                        width = if (chosen) 2.5.dp else 1.dp,
                        color = if (chosen) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { onPick(argb) },
            )
        }
    }
}

/** 背景预设：白、浅灰、深灰、近黑、以及几个淡色。 */
val PLATE_COLORS: List<Int> = listOf(
    0xFFFFFFFF.toInt(), // 白
    0xFFF2F3F5.toInt(), // 浅灰
    0xFF1B1D22.toInt(), // 深灰
    0xFF101114.toInt(), // 近黑
    0xFFEAF0FF.toInt(), // 淡蓝
    0xFFEAF7F1.toInt(), // 淡绿
    0xFFFFF3EC.toInt(), // 淡橙
    0xFFFDEDF3.toInt(), // 淡粉
)

/** 文字预设：深色三档 + 浅色三档，配合背景色都能读。 */
val TEXT_COLORS: List<Int> = listOf(
    0xFF16181D.toInt(), // 近黑
    0xFF4B5563.toInt(), // 中灰
    0xFF9AA0AA.toInt(), // 浅灰
    0xFFFFFFFF.toInt(), // 白
    0xFFE7E8EC.toInt(), // 米白
    0xFF101114.toInt(), // 深黑
)
