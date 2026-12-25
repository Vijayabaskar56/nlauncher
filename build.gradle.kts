import com.android.build.api.dsl.ApplicationExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.plugin.compose) apply false
    alias(libs.plugins.kotlin.plugin.serialization) apply false
    alias(libs.plugins.hotswan.compiler) apply false
    alias(libs.plugins.roborazzi) apply false
}

// Every app's release build is signed here, with one key: the ecosystem permission is granted only
// between apps that share it. scripts/release.sh passes these two properties. Without them a release
// build still runs, and its APK is unsigned.
val releaseStoreFile = providers.gradleProperty("nlReleaseStoreFile").orNull
val releasePassword = providers.gradleProperty("nlReleasePassword").orNull

subprojects {
    plugins.withId("com.android.application") {
        if (releaseStoreFile == null) return@withId
        extensions.configure<ApplicationExtension> {
            val releaseSigning = signingConfigs.create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releasePassword
                keyAlias = "nlauncher"
                keyPassword = releasePassword
            }
            buildTypes.getByName("release") { signingConfig = releaseSigning }
        }
    }
}
