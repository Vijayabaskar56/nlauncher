import com.android.build.api.attributes.BuildTypeAttr

// Notes, as a part of the launcher: the tear-off pad, its screens and its store. The launcher draws the
// pad in a Home widget and opens the screens from Search; nothing here is an app of its own.
plugins {
    alias(libs.plugins.android.library)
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
        minSdk = libs.versions.minSdk.get().toInt()
    }

    buildFeatures {
        compose = true
    }

    // Tests run on the release build; see the note above the test tasks below.
    testBuildType = "release"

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

// Run this module's tests on its release build: `:notes:testReleaseUnitTest`. The launcher's
// HotSwan plugin rewrites this module's debug build for its interpreter, which on a desktop JVM
// hands null receivers to compiled code, and the debug tests fail on it. The release build is
// untouched, and is the one the launcher ships. `testBuildType` above leaves no debug test task.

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
    // The launcher holds the widget's view model, so the type is part of what this module offers.
    api(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // For the tests only: a debug or release dependency would put the empty test screen in the launcher.
    testImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
