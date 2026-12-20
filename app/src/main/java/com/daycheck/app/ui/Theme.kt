package com.daycheck.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * 主题：跟随系统深浅色 + 用户自选主题色。
 *
 * 不做完整的 Material3 色彩引擎（那要拉 material-color-utilities），
 * 只把主色和它派生出的几个容器色算出来，其余沿用 M3 默认浅/深色板。
 */
@Composable
fun DayCheckTheme(
    accentArgb: Int,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val accent = Color(accentArgb)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = onColorFor(accent),
            primaryContainer = blend(accent, Color.Black, 0.72f),
            onPrimaryContainer = blend(accent, Color.White, 0.72f),
            secondary = accent,
            background = Color(0xFF101114),
            onBackground = Color(0xFFE7E8EC),
            surface = Color(0xFF17191E),
            onSurface = Color(0xFFE7E8EC),
            surfaceVariant = Color(0xFF1E2127),
            onSurfaceVariant = Color(0xFFA2A7B3),
            outline = Color(0xFF3A3F49),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onColorFor(accent),
            primaryContainer = blend(accent, Color.White, 0.84f),
            onPrimaryContainer = blend(accent, Color.Black, 0.42f),
            secondary = accent,
            background = Color(0xFFF7F8FA),
            onBackground = Color(0xFF16181D),
            surface = Color.White,
            onSurface = Color(0xFF16181D),
            surfaceVariant = Color(0xFFEFF1F6),
            onSurfaceVariant = Color(0xFF63697A),
            outline = Color(0xFFD5D9E3),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(colorScheme = scheme, content = content)
}

/** 主题色够亮就用黑字，否则白字 —— 保证任何自选色都有对比度。 */
private fun onColorFor(color: Color): Color =
    if (color.luminance() > 0.55f) Color(0xFF101114) else Color.White

/** 线性混合，t=0 取 a，t=1 取 b。 */
private fun blend(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

/** 设置里可选的主题色。 */
val ACCENT_CHOICES: List<Int> = listOf(
    0xFF4772FA.toInt(), // 滴答蓝
    0xFF17B890.toInt(), // 薄荷绿
    0xFFF2704A.toInt(), // 暖橙
    0xFFE8608F.toInt(), // 玫瑰
    0xFF8A5CF6.toInt(), // 紫罗兰
    0xFF3A3F49.toInt(), // 石墨
)
