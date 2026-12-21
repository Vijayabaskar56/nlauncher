// A gallery app for working on :ui by itself. It uses the kit's debug build, so HotSwan reloads
// an edit to any kit file live here. The launcher uses the kit's release build and cannot.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.hotswan.compiler)
}

android {
    namespace = "com.vijayabaskar.nlauncher.uikit.catalog"

    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.vijayabaskar.nlauncher.uikit.catalog"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }
}

hotSwanCompiler {
    debugOnly.set(true)
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.activity.compose)
}
