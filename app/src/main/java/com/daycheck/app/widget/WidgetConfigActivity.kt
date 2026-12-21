package com.daycheck.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daycheck.app.data.HabitStore
import com.daycheck.app.data.WidgetPrefs
import com.daycheck.app.ui.DayCheckTheme
import com.daycheck.app.ui.WidgetAppearancePanel

/**
 * 组件外观设置页。
 *
 * 由 appwidget-provider 里的 android:configure 指定：
 *   · 第一次把组件拖到桌面时会自动弹出（系统的标准行为）
 *   · 之后在桌面上长按组件 → 选择「编辑」/「Edit」也会打开它
 *
 * 系统要求这个 Activity 结束时必须 setResult：
 *   · 用户确认 → RESULT_OK + EXTRA_APPWIDGET_ID
 *   · 直接返回 → RESULT_CANCELED（否则组件会被认为没配置成功，不会出现在桌面上）
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 先默认「取消」，这样用户直接按返回键时组件不会被错误地加上
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        enableEdgeToEdge()
        setContent { ConfigScreen() }
    }

    @Composable
    private fun ConfigScreen() {
        val widgetPrefs = remember { WidgetPrefs(this) }
        var plateColor by remember { mutableStateOf(widgetPrefs.plateColorArgb()) }
        var alpha by remember { mutableStateOf(widgetPrefs.plateAlpha()) }
        var textColor by remember { mutableStateOf(widgetPrefs.textColorArgb()) }
        var streakDisplay by remember { mutableStateOf(widgetPrefs.streakDisplay()) }

        DayCheckTheme(accentArgb = plateColor) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "组件设置",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "以后也可以长按桌面组件，选「编辑」再回来改。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    WidgetAppearancePanel(
                        plateColor = plateColor,
                        alphaPercent = alpha,
                        textColor = textColor,
                        streakDisplay = streakDisplay,
                        onPlateColor = { plateColor = it },
                        onAlpha = { alpha = it },
                        onTextColor = { textColor = it },
                        onStreakDisplay = { streakDisplay = it },
                    )

                    Spacer(Modifier.height(4.dp))

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            widgetPrefs.setPlateColorArgb(plateColor)
                            widgetPrefs.setPlateAlpha(alpha)
                            widgetPrefs.setTextColorArgb(textColor)
                            widgetPrefs.setStreakDisplay(streakDisplay)
                            BaseWidgetProvider.refreshAll(this@WidgetConfigActivity)

                            val result = Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                appWidgetId,
                            )
                            setResult(Activity.RESULT_OK, result)
                            finish()
                        },
                    ) { Text("完成") }

                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { finish() },
                    ) { Text("取消") }
                }
            }
        }
    }
}
