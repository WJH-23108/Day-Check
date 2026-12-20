$ErrorActionPreference = 'Continue'

# 项目根 = 本脚本所在目录，搬到哪里都能用。
$ProjectRoot = $PSScriptRoot

# ---------------------------------------------------------------
# 工具链查找顺序
#   1. $env:DAYCHECK_TOOLS        —— 显式指定
#   2. 与本工程同级的 tools/      —— 自带工具链的情况
#   3. D:\Desktop\APK\tools       —— 作者本机的位置
# 都没有就退回系统 PATH 里的 gradle（装了 Android Studio 通常就有）
# ---------------------------------------------------------------
function Find-Tools {
    $candidates = @()
    if ($env:DAYCHECK_TOOLS) { $candidates += $env:DAYCHECK_TOOLS }
    $candidates += (Join-Path (Split-Path -Parent $ProjectRoot) 'tools')
    $candidates += 'D:\Desktop\APK\tools'
    foreach ($c in $candidates) {
        if ($c -and (Test-Path (Join-Path $c 'jdk17')) -and (Test-Path (Join-Path $c 'android-sdk'))) {
            return $c
        }
    }
    return $null
}

$Tools = Find-Tools

if ($Tools) {
    $env:JAVA_HOME = Join-Path $Tools 'jdk17'
    $env:ANDROID_HOME = Join-Path $Tools 'android-sdk'
    $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
    $env:ANDROID_USER_HOME = Join-Path $Tools 'android-home'
    $env:GRADLE_USER_HOME = Join-Path $Tools 'gradle-home'
    # Robolectric 要一个可写的 user.home 放 android-all 缓存与下载锁
    $env:ROBOLECTRIC_HOME = Join-Path $Tools 'fake-home'
    $env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"

    # Kotlin 编译器要往 java.io.tmpdir 写 .alive 检查文件。
    # 从某些终端（比如 MSYS bash）启动时，继承来的 TEMP 目录不可写，
    # 表现为 AccessDeniedException: ...kotlin-compiler-in-*.alive。钉到工具链目录下。
    $tmp = Join-Path $Tools 'daycheck-tmp'
    New-Item -ItemType Directory -Force -Path $tmp | Out-Null
    $env:TEMP = $tmp
    $env:TMP = $tmp

    # 构建产物放到纯 ASCII 路径。
    #
    # 本机工程在 D:\Desktop\今打（中文目录），AGP 那边用 overridePathCheck 放行了，
    # 但 Gradle 的测试 worker 会因为中文 classpath 时不时报 ClassNotFoundException。
    # 把中间产物挪到 ASCII 路径就绕开了。没设这个变量时用 Gradle 默认目录，
    # 所以仓库在别的机器 / CI 上照常构建。
    $env:DAYCHECK_BUILD_DIR = Join-Path $Tools 'daycheck-build'
    New-Item -ItemType Directory -Force -Path $env:DAYCHECK_BUILD_DIR | Out-Null
} else {
    Write-Host "[WARN] 没找到本机工具链，退回系统 PATH 里的 gradle（需要已装 JDK17 与 Android SDK）"
}

Write-Host "PROJECT     = $ProjectRoot"
Write-Host "TOOLS       = $(if ($Tools) { $Tools } else { '(系统 PATH)' })"
if ($env:DAYCHECK_BUILD_DIR) { Write-Host "BUILD OUT   = $env:DAYCHECK_BUILD_DIR" }

# 优先用工具链里那个确定能用的 gradle 8.7；没有就用仓库里的 wrapper
$gradleArgs = @()
if ($Tools) {
    $gradle = Join-Path $Tools 'gradle-8.7\bin\gradle.bat'
    if (-not (Test-Path $gradle)) { Write-Host "[FAIL] gradle not found: $gradle"; exit 1 }
    $gradleArgs += @('--offline')
} else {
    $wrapper = Join-Path $ProjectRoot 'gradlew.bat'
    if (Test-Path $wrapper) {
        $gradle = $wrapper
    } else {
        $gradle = 'gradle'
    }
}

$task = if ($args.Count -gt 0) { $args[0] } else { 'assembleRelease' }
Write-Host "=== gradle $task ==="
$callArgs = @('--no-daemon', '--no-watch-fs', '--console=plain', '-p', $ProjectRoot) + $gradleArgs + @($task)
if ($env:TEMP -and $Tools) { $callArgs = @("-Djava.io.tmpdir=$env:TEMP") + $callArgs }
& $gradle @callArgs 2>&1
$code = $LASTEXITCODE
Write-Host "=== gradle exit code: $code ==="

$apkRoot = if ($env:DAYCHECK_BUILD_DIR) {
    Join-Path $env:DAYCHECK_BUILD_DIR 'outputs\apk'
} else {
    Join-Path $ProjectRoot 'app\build\outputs\apk'
}
Get-ChildItem $apkRoot -Recurse -Filter '*.apk' -ErrorAction SilentlyContinue |
  ForEach-Object { Write-Host "$($_.FullName)  $([math]::Round($_.Length/1KB,1)) KB" }
exit $code