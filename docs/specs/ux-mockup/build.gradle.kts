plugins {
    // AGP 9 內建 Kotlin 支援, 不另加 kotlin-android plugin.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
