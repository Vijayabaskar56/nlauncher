import com.android.build.api.attributes.BuildTypeAttr

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.hotswan.compiler)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.vijayabaskar.nlauncher"

    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.vijayabaskar.nlauncher"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.1"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // Fast daily-use build: release R8/shrinking and no HotSwan interpreter, but signed with the
        // debug key under the debug id so it installs over an existing debug install and keeps data.
        create("staging") {
            initWith(getByName("release"))
            isDebuggable = false
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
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
    // Baselines are committed with the tests so the normal unit test gate can verify them.
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

// Plain JVM test runs verify recorded screenshots. Roborazzi's record/compare tasks replace these
// properties while they run, so `recordRoborazziDebug` still records.
tasks.withType<Test>().configureEach {
    // All screenshot tests render in this worker; the default 512m heap runs out of memory.
    maxHeapSize = "2g"
    systemProperty("roborazzi.test.verify", "true")
}

hotSwanCompiler {
    // HotSwan's interpreter is for live reload in the debug build. Keep its default debug-only
    // gate explicit so release-like variants (staging, release) are never instrumented.
    debugOnly.set(true)
    // HotSwan runs debug code through its interpreter so an edit can be swapped in live. Search
    // runs on every keystroke and icon drawing on every app, and interpreted they took over a
    // second per search and fifteen to draw a phone's icons. Commands parse the query on every
    // keystroke too, the contacts, calendar and files sources read and rank on every one, plugins/
    // asks the sibling apps on every one, and online/ parses responses on every debounced keystroke.
    // They stay compiled; an edit under search/, icons/, commands/, localsearch/, contacts/, calendar/,
    // files/, plugins/, online/ or weather/ needs `hotswan run` instead of a reload.
    exclude(
        "com.vijayabaskar.nlauncher.search.*",
        "com.vijayabaskar.nlauncher.icons.*",
        "com.vijayabaskar.nlauncher.commands.*",
        "com.vijayabaskar.nlauncher.online.*",
        "com.vijayabaskar.nlauncher.online.http.*",
        "com.vijayabaskar.nlauncher.online.rates.*",
        "com.vijayabaskar.nlauncher.online.website.*",
        "com.vijayabaskar.nlauncher.online.wikipedia.*",
        "com.vijayabaskar.nlauncher.online.places.*",
        "com.vijayabaskar.nlauncher.localsearch.*",
        "com.vijayabaskar.nlauncher.contacts.*",
        "com.vijayabaskar.nlauncher.calendar.*",
        "com.vijayabaskar.nlauncher.files.*",
        "com.vijayabaskar.nlauncher.plugins.*",
        "com.vijayabaskar.nlauncher.weather.*",
    )
}

dependencies {
    implementation(project(":sdk"))
    // Always the kit's release build, so HotSwan never instruments it inside the launcher: its
    // desktop-JVM interpreter breaks the launcher's unit tests when it reaches into :ui. Kit edits
    // hot-reload in the catalog app (:ui:catalog) instead.
    implementation(project(":ui")) {
        attributes {
            attribute(BuildTypeAttr.ATTRIBUTE, objects.named(BuildTypeAttr::class.java, "release"))
        }
    }
    // Notes' release build too, for the same reason: the Home widget and Search reach into it.
    implementation(project(":notes")) {
        attributes {
            attribute(BuildTypeAttr.ATTRIBUTE, objects.named(BuildTypeAttr::class.java, "release"))
        }
    }
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kxml2)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
