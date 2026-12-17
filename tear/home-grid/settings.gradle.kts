// A JVM-only build: the home grid's rules compiled straight from the app's sources, served to
// tear as a Kotlin host. It stays out of the app's own build, so the gate never needs tear.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "home-grid"

// tear's Kotlin host helper ships as sources in a tear checkout, not in a registry. TEAR_HOME
// names the checkout; the default is a sibling `references/tear` next to this repository.
val tearHome = providers.environmentVariable("TEAR_HOME").orNull
    ?: rootDir.resolve("../../../references/tear").path
includeBuild("$tearHome/hosts/kotlin")
