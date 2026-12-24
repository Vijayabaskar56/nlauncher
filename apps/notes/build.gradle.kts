import com.android.build.api.attributes.BuildTypeAttr

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.vijayabaskar.nlauncher.notes"

    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.vijayabaskar.nlauncher.notes"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.1"
    }

    // The same three as the launcher, with the permission names of :sdk's build types: a library's
    // manifest placeholder does not reach the app's own manifest. ManifestTest checks they match.
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["nlEcosystemPermission"] = "com.vijayabaskar.nlauncher.debug.permission.ECOSYSTEM"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            manifestPlaceholders["nlEcosystemPermission"] = "com.vijayabaskar.nlauncher.permission.ECOSYSTEM"
        }
        create("staging") {
            initWith(getByName("release"))
            isDebuggable = false
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            manifestPlaceholders["nlEcosystemPermission"] = "com.vijayabaskar.nlauncher.debug.permission.ECOSYSTEM"
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

// Plain test runs verify the committed screenshots, as in :app.
tasks.withType<Test>().configureEach {
    maxHeapSize = "1g"
    systemProperty("roborazzi.test.verify", "true")
}

dependencies {
    implementation(project(":sdk"))
    // The kit's release build, as in :app; see "The shared UI kit" in docs/ECOSYSTEM.md.
    implementation(project(":ui")) {
        attributes {
            attribute(BuildTypeAttr.ATTRIBUTE, objects.named(BuildTypeAttr::class.java, "release"))
        }
    }
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
