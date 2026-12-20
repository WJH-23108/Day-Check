# ============================================================
# 桌面组件相关
# ============================================================
#
# 组件的 Receiver 和 Provider 类名写在 AndroidManifest 里（字符串），
# 混淆掉 → 系统找不到组件 → 桌面上是空白，或者点击没反应。
-keep class com.daycheck.app.widget.CheckInWidget2x1Provider { *; }
-keep class com.daycheck.app.widget.CheckInWidget2x2Provider { *; }
-keep class com.daycheck.app.widget.ToggleCheckInReceiver { *; }
-keep class com.daycheck.app.widget.WidgetRefreshReceiver { *; }
