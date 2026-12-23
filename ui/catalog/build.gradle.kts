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

    buildTypes {
        // For judging motion on a phone: R8 and no HotSwan interpreter, like the launcher's staging build.
        create("staging") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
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
