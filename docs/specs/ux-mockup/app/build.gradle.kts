plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    // 與正式版 io.github.nexgus.jiudge 不同, 安裝時不會覆蓋正式版.
    namespace = "io.github.nexgus.jiudge.mockup"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.nexgus.jiudge.mockup"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.12"
    }

    buildTypes {
        // release 版縮減程式碼與資源, 安裝檔較小, 可裝進資料分割區較小的模擬器.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
