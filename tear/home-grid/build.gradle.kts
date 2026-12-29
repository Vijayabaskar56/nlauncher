plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    application
}

kotlin {
    jvmToolchain(17)
}

sourceSets {
    main {
        kotlin {
            srcDir("src")
            // The rules under test, compiled from the app's own files so the model runs the
            // shipped code. They are plain Kotlin with no Android imports.
            srcDir("../../app/src/main/kotlin")
            include(
                "com/vijayabaskar/nlauncher/settings/HomeSettings.kt",
                "com/vijayabaskar/nlauncher/settings/WeatherSettings.kt",
                "com/vijayabaskar/nlauncher/widgets/WidgetCatalog.kt",
                "com/vijayabaskar/nlauncher/homegrid/BuiltinWidgetRules.kt",
                "com/vijayabaskar/nlauncher/homegrid/BuiltinWidgetSpecs.kt",
                "com/vijayabaskar/nlauncher/homegrid/HomeGrid.kt",
                "com/vijayabaskar/nlauncher/homegrid/HomeMigration.kt",
                "com/vijayabaskar/nlauncher/homegrid/HomeReflow.kt",
                "com/vijayabaskar/nlauncher/ui/home/DragRules.kt",
                "com/vijayabaskar/nlauncher/ui/home/HomeDropRules.kt",
                "com/vijayabaskar/nlauncher/ui/home/HomeFixRules.kt",
                "com/vijayabaskar/nlauncher/tear/**",
            )
        }
    }
}

dependencies {
    implementation("dev.tear:tear-host:0.1.0")
    // HomeSettings carries @Serializable; only the annotations are needed at runtime.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
}

application {
    mainClass.set("com.vijayabaskar.nlauncher.tear.MainKt")
}
