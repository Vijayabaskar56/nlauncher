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
                "com/vijayabaskar/nlauncher/commands/**",
                "com/vijayabaskar/nlauncher/search/FoldedText.kt",
                "com/vijayabaskar/nlauncher/search/Search.kt",
                "com/vijayabaskar/nlauncher/search/TextMatch.kt",
                "com/vijayabaskar/nlauncher/search/UsageHistory.kt",
                "com/vijayabaskar/nlauncher/localsearch/FieldMatch.kt",
                "com/vijayabaskar/nlauncher/localsearch/RelativeDays.kt",
                "com/vijayabaskar/nlauncher/contacts/ContactRules.kt",
                "com/vijayabaskar/nlauncher/files/FileRules.kt",
                "com/vijayabaskar/nlauncher/calendar/CalendarRules.kt",
                "com/vijayabaskar/nlauncher/tear/**",
            )
        }
    }
}

dependencies {
    implementation("dev.tear:tear-host:0.1.0")
    // The stored types carry @Serializable; only the annotations are needed at runtime.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
}

application {
    mainClass.set("com.vijayabaskar.nlauncher.tear.MainKt")
}
