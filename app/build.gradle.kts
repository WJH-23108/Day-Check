import java.util.Properties

/*
 * 可选：把构建产物挪到别的目录。
 *
 * 只有设了 DAYCHECK_BUILD_DIR 才生效，没设就用 Gradle 默认的 <模块>/build。
 * build.ps1 会设这个变量 —— 原因是本机工程放在 D:\Desktop\今打 这个中文目录里，
 * 而 Gradle 的测试 worker 会因为中文 classpath 时不时报 ClassNotFoundException
 * （daemon 按 UTF-8 写清单、worker 按 GBK 读），把产物放到纯 ASCII 路径就绕开了。
 *
 * 写成本机环境变量而不是硬编码路径，是为了让仓库在别的机器和 CI 上照常构建。
 */
System.getenv("DAYCHECK_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let {
    layout.buildDirectory.set(file(it))
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/** 口令放 local.properties，不进版本库 */
val signingProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.daycheck.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.daycheck.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 6
        versionName = "3.2"
    }

    signingConfigs {
        create("selfsign") {
            storeFile = rootProject.file("keystore/selfsign.jks")
            storePassword = signingProperties.getProperty("keystore.password")
            keyAlias = signingProperties.getProperty("keystore.alias")
            keyPassword = signingProperties.getProperty("keystore.password")
        }
    }

    buildTypes {
        release {
            /*
             * 混淆 + 资源收缩：不为了「小」本身，而是 Glance 的传递依赖把整个
             * WorkManager / Room / Compose runtime 都拉进来了，不收缩的话 APK
             * 有 8MB —— 一个每天点一下的组件不值得这个体积。
             * 布局是代码写的，没有反射查资源名的写法，收缩是安全的。
             */
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("selfsign")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            // debug 用默认证书，方便反复覆盖安装又不丢数据
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // 设置页要显示版本号，用到 BuildConfig.VERSION_NAME
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            /*
             * Robolectric 要一个可写的 user.home 放 android-all 缓存与下载锁。
             * 默认的 C:\Users\<名字> 在这个环境不可写，不覆盖的话每个测试都报
             * Couldn't create lock file。目录由 build.ps1 设成 tools/fake-home。
             */
            all {
                it.systemProperty(
                    "user.home",
                    System.getenv("ROBOLECTRIC_HOME") ?: System.getProperty("user.home"),
                )
                /*
                 * 项目在 D:\Desktop\今打 下 —— 路径里有中文。
                 *
                 * Gradle daemon 按 UTF-8 把测试 worker 的 classpath 清单写到临时文件，
                 * 而 worker JVM 默认按系统代码页（中文 Windows 是 GBK）去读它，
                 * 中文路径就被解成了乱码，于是每个测试都报
                 * ClassNotFoundException: com.daycheck.app.data.DayKeysTest。
                 *
                 * 两边统一成 UTF-8 就正常了。这个改动对 ASCII 路径的工程同样安全。
                 */
                it.jvmArgs("-Dfile.encoding=UTF-8")
            }
        }
    }
}

/* 测试侧依赖的版本对齐（Robolectric 4.13 要的 guava 版本本机缓存里没有）。 */
configurations.all {
    resolutionStrategy {
        force(
            "com.google.guava:guava:33.2.1-android",
            "com.google.errorprone:error_prone_annotations:2.28.0",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // 组件已经改成标准 RemoteViews，不再需要 Glance。
    // 移除它也顺手摆脱了 Glance 拖进来的 WorkManager / Room / datastore，
    // APK 会小很多，也少几个系统权限。
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
