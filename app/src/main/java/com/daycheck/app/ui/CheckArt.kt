package com.daycheck.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 中间那个大圆圈：未打卡是描边圆，打卡后变成实心圆 + 勾。
 *
 * 勾用 PathMeasure 一段段描出来，点下去有「划一下」的动作。
 * 这个动画只存在于 App 里 —— 桌面组件那边没有动画，点了直接变。
 */
@Composable
fun CheckCircle(
    checked: Boolean,
    accent: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "check-progress",
    )
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = false, radius = size / 2),
                onClick = onToggle,
            ),
    ) {
        Canvas(Modifier.size(size)) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val stroke = radius * 0.10f

            // 底色圆：实心程度跟着 progress 走
            drawCircle(color = accent, radius = radius, center = center, alpha = progress)

            // 描边圆：progress 越大越淡，最后看不见
            drawCircle(
                color = accent,
                radius = radius - stroke / 2f,
                center = center,
                alpha = 1f - progress,
                style = Stroke(width = stroke),
            )

            // 勾：按 progress 截取路径长度来画
            if (progress > 0.01f) {
                val path = Path().apply {
                    moveTo(this@Canvas.size.width * 0.28f, this@Canvas.size.height * 0.52f)
                    lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.68f)
                    lineTo(this@Canvas.size.width * 0.73f, this@Canvas.size.height * 0.35f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val drawn = Path()
                measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), drawn, true)
                drawPath(
                    path = drawn,
                    color = Color.White,
                    style = Stroke(
                        width = radius * 0.15f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}