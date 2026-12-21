plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vijayabaskar.nlauncher.sdk"

    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    // The ecosystem permission is named per signing key: apps that declare one permission name with
    // different keys cannot install side by side. Each app's build type picks the library build type
    // of the same name, so every app signed with one key gets one name.
    buildTypes {
        debug {
            manifestPlaceholders["nlEcosystemPermission"] = "com.vijayabaskar.nlauncher.debug.permission.ECOSYSTEM"
        }
        release {
            manifestPlaceholders["nlEcosystemPermission"] = "com.vijayabaskar.nlauncher.permission.ECOSYSTEM"
        }
        // Apps' staging builds are signed with the debug key.
        create("staging") {
            initWith(getByName("debug"))
        }
    }

    buildFeatures {
        aidl = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
