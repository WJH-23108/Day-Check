# 今儿打了吗 · DayCheck

一个只做每日打卡的小工具：桌面小组件 + 多事件 + 可选日期补打 + 统计。

纯本地、无网络请求、无账号、无埋点。

版本 `3.3`（`versionCode` 7）· 包名 `com.daycheck.app` · Kotlin 2.0.21 · AGP 8.6.1 · `compileSdk 34` / `targetSdk 34` / `minSdk 26`

## 下载

点右侧 **[Releases](https://github.com/WJH-23108/Day-Check/releases/latest)**，下载
`daycheck-*-release.apk` 直接安装（Android 8.0 及以上）。

> 升级前如果桌面上已放旧组件，先删掉再重新添加。打卡数据不受影响。

---

## 1. 它是什么

- **点一下就记**：桌面放两个小组件（2×1 长条 / 2×2 方块），点左边的圆圈即打卡。
- **多件事**：可以建多个打卡事件，每个事件自动分到一个颜色；主页一行一个，点哪行打哪行。
- **补打过去**：主页日历里点某一天就切到那天，上下的事件圆圈跟着变，可以补打或取消。
- **看得见进度**：日历上实心 = 打完、半透明 = 打了一部分、灰底叉 = 漏了、描边 = 今天还没打。
- **统计**：月 / 年两种日历密度，加月打卡、总打卡、月完成率、最高连续、当前连续和逐条日志。
- **熬夜友好**：默认凌晨 4 点才算新的一天，0–4 点打卡仍记在前一天；换天时间可改。
- **自己的事自己知道**：数据只存本机 SharedPreferences，可直接导出 JSON 备份、导入还原。

## 2. 快速开始

### 在 Android Studio 里

1. `File → Open` 选择本目录
2. 首次 Sync 会下载 Gradle 8.7 与依赖（需要网络）
3. 运行 `app` 配置到手机或模拟器

> 最低 Android 8.0（API 26）。
> 把 `local.properties.example` 复制成 `local.properties`，填上 `sdk.dir` 和签名口令。

### 命令行

```powershell
.\build.ps1                    # assembleRelease
.\build.ps1 testReleaseUnitTest # 跑全部单元测试
```

`build.ps1` 会自动找工具链（`$env:DAYCHECK_TOOLS` → 同级 `tools/` → `D:\Desktop\APK\tools`），
找不到就退回系统 `gradle` / `gradlew`。它设 `DAYCHECK_BUILD_DIR` 把构建产物放到
ASCII 路径——本机工程在中文目录下，这样能绕开 Gradle 测试 worker 的编码问题；
在别的机器和 CI 上不设这个变量，用 Gradle 默认目录。

### CI

`.github/workflows/ci.yml` 每次推送都会在干净机器上编译并跑全部单元测试。

### 发版

```bash
# 1) 打 tag（本机）
git tag -a v3.3 -m "今儿打了吗 DayCheck 3.3"

# 2) 推 tag —— 逐个推，不要用 git push --tags
node scripts/push-tags.mjs

# 3) 建 Release 并上传 APK
GITHUB_TOKEN=ghp_xxx node scripts/new-release.mjs \
  v3.3 release/daycheck-v3.3-release.apk release/notes/v3.3.md
```

`push-tags.mjs` 会**一个一个推**、每个之间停 2 秒（`--delay` 可调）。
一次 `git push --tags` 会在同一瞬间给远端发 N 个 ref 更新，容易撞上 GitHub 的并发写限制，
表现为报错或部分 tag 没上去；逐个推每步独立，失败了重跑脚本只会补没上去的那些。

## 3. 桌面组件

两个**独立**组件，在桌面选择器里名字不同：

| 名字 | 尺寸 | `minWidth × minHeight` |
|---|---|---|
| 今儿打了吗 · 2×1 | 2 格宽 × 1 格高 | 110 × 40 dp |
| 今儿打了吗 · 2×2 | 2 格宽 × 2 格高 | 110 × 110 dp |

> 桌面的格子换算规则是 `n 格 = 70×n − 30 dp`，所以 2 格宽要写 110dp 而不是 150dp。

- 组件显示设置里指定的**主事件**；点左边圆圈打卡，点右边进 App
- 长按组件 →「编辑」可以改透明度、背景色、文字色、显示哪种连续天数（也可以进 App：设置 → 桌面组件）
- 连续天数可选**连续打卡**（默认）或**连续未打卡**：后者从昨天往前数，今天还没打不算断，今天打了卡就归零
  —— 这两个数任意时刻最多只有一个大于 0，所以二选一显示就够了，不必同时摆两个数字

**实现用的是标准 `AppWidgetProvider` + `RemoteViews.setOnClickPendingIntent`，没有用 Glance。**
原因：Glance 的 `clickable` 要先打包成它自己的 action，运行时要经过一层 WorkManager
会话调度才落到 `setOnClickPendingIntent`，这一层在部分桌面/国产 ROM 上会被静默丢弃，
表现为「点了完全没反应」。换成标准路径后点击由系统直接派发，中间没有框架层。

## 4. 日历与「自动打叉」

| 样子 | 含义 |
|---|---|
| 实心高饱和圆 + 白数字 | 那天全部事件都打了卡 |
| 半透明实心圆 | 那天打了一部分 |
| 灰底 + 叉，不写数字 | 那天漏了 |
| 描边圈 + 主色数字 | 今天，还没打 |
| 淡淡的数字 | 未来的日子 |

「未打卡自动打叉」是**按数据推算**，不是定时写库：过去的某一天一条打卡都没有 → 就是漏了。
这样不需要后台任务，页面一刷新答案自然对。每个事件记着**创建日**，只从那天开始画叉，
免得把装 App 之前的日子也标成漏。

## 5. 统计

- **月完成率 = 当月打卡天数 ÷ 当月总天数**（卡片下方会标出 `15/31 天`）
- 月打卡只算当月；总打卡算全部；最高连续取历史最长那一段，能跨月
- 年视图把 12 个月排成 3×4 点阵，每个月是一小片

## 6. 构建与测试

**83 个单元测试**（`Robolectric` + `@GraphicsMode(NATIVE)`），全部通过：

| 测试 | 覆盖 |
|---|---|
| `DayKeysTest` (18) | 换天边界、自定义换天小时、跨月连续天数、连续未打卡 |
| `HabitStoreTest` (19) | 多事件 CRUD、自动配色、导出入往返、旧数据迁移 |
| `StatsTest` (17) | 打叉规则、完成率口径、最高/当前连续、年视图 |
| `CalendarStyleTest` (10) | 饱和度提升、格子五种样式的判定 |
| `WidgetArtTest` (3) | 圆圈与勾的像素级验证 |
| `WidgetClickTest` (16) | RemoteViews 渲染后 View 上确实挂了点击；连续天数两种显示模式 |

> 没有真机也能验到这一层：把组件渲染成 RemoteViews 再 apply 成真实 View 树，
> 然后断言 `View.hasOnClickListeners()`。这是「点击失效」那类问题唯一可靠的回归护栏。

## 7. 目录

```
app/src/main/java/com/daycheck/app/
├── DayCheckApp.kt            Application：排换天闹钟
├── MainActivity.kt           页面切换、弹窗、导出导入
├── data/
│   ├── DayKeys.kt            换天计算、连续天数（换天小时可配）
│   ├── Habit.kt              事件 / 记录 / 设置 / 界面数据结构
│   ├── HabitStore.kt         全部读写：事件 CRUD、记录、迁移、导出入
│   ├── HabitRepository.kt    原始数据 → 列表 / 日历 / 统计
│   └── WidgetPrefs.kt        组件外观（透明度/背景色/文字色）
├── ui/
│   ├── Theme.kt              跟随系统深浅色 + 主题色
│   ├── CheckArt.kt           大圆圈 + 划勾动画
│   ├── HomeScreen.kt         主页
│   ├── StatsScreen.kt        统计页
│   ├── SettingsScreen.kt     设置页
│   └── WidgetAppearancePanel.kt 组件外观面板
└── widget/
    ├── BaseWidgetProvider.kt   标准 AppWidgetProvider，两个尺寸的基类
    ├── WidgetRenderer.kt       渲染成 RemoteViews（点击 + 外观）
    ├── WidgetConfigActivity.kt 长按「编辑」打开的外观设置
    ├── ToggleCheckInReceiver.kt 点圆圈收到的广播
    ├── WidgetRefreshReceiver.kt 换天 / 开机重画
    └── WidgetArt.kt            圆圈与勾的位图绘制
```

## 8. 注意

- `local.properties` 和 `keystore/` **不进版本库**：前者含签名口令，后者是签名证书本身。
- 升级安装前如果桌面上已放旧组件，先删掉再重新添加。
