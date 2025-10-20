// ESP32 物联网配网 App - build.gradle.kts
// Gradle 构建配置文件

plugins {
    alias(libs.plugins.android.application)    // Android 应用插件
    alias(libs.plugins.kotlin.android)         // Kotlin Android 插件
    alias(libs.plugins.kotlin.compose)         // Kotlin Compose 插件
}

android {
    namespace = "com.example.mqtt_test"
    compileSdk {
        version = release(36)  // 编译 SDK 版本：Android 14
    }

    defaultConfig {
        applicationId = "com.example.mqtt_test"  // 应用包名
        minSdk = 29  // 最低支持 Android 10
        targetSdk = 36  // 目标 Android 14
        versionCode = 1  // 版本号
        versionName = "1.0"  // 版本名称

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false  // 不启用代码混淆
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    
    // Java 编译选项
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    
    // Kotlin 编译选项
    kotlinOptions {
        jvmTarget = "11"
    }
    
    // 启用 Compose
    buildFeatures {
        compose = true
    }
}

dependencies {
    // ==================== AndroidX 核心库 ====================
    implementation(libs.androidx.core.ktx)  // AndroidX Core KTX
    implementation(libs.androidx.lifecycle.runtime.ktx)  // 生命周期运行时
    
    // ==================== Jetpack Compose ====================
    implementation(libs.androidx.activity.compose)  // Activity Compose 支持
    implementation(platform(libs.androidx.compose.bom))  // Compose BOM
    implementation(libs.androidx.compose.ui)  // Compose UI
    implementation(libs.androidx.compose.ui.graphics)  // Compose 图形
    implementation(libs.androidx.compose.ui.tooling.preview)  // Compose 预览工具
    implementation(libs.androidx.compose.material3)  // Material 3 组件
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)  // 自适应导航套件
    implementation("androidx.compose.material:material-icons-extended")  // 扩展图标库（含 CheckCircle）
    
    // ==================== 网络请求库 ====================
    // OkHttp - HTTP 客户端，用于网络请求
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    
    // ==================== JSON 解析库 ====================
    // Gson - Google 的 JSON 解析库
    implementation("com.google.code.gson:gson:2.10.1")
    
    // ==================== 协程库 ====================
    // Kotlin Coroutines - 用于异步编程
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    
    // ==================== 测试库 ====================
    testImplementation(libs.junit)  // JUnit 单元测试
    androidTestImplementation(libs.androidx.junit)  // Android JUnit
    androidTestImplementation(libs.androidx.espresso.core)  // Espresso UI 测试
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)  // Compose UI 测试
    debugImplementation(libs.androidx.compose.ui.tooling)  // Compose 调试工具
    debugImplementation(libs.androidx.compose.ui.test.manifest)  // Compose 测试清单
}