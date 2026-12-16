package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Immutable
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination

/** One row of the launcher's list. */
@Immutable
sealed interface LauncherResult {
    /** Stable across restarts and unique among results of every kind. */
    val id: String
    val title: String

    /** Shown dimmed after the title, such as the app a shortcut belongs to. */
    val subtitle: String?

    /** The parts of [title] the query matched. */
    val titleHighlights: List<IntRange>
}

@Immutable
data class AppResult(
    /** Carries the label the user gave the app, when they renamed it. */
    val app: InstalledApp,
    override val titleHighlights: List<IntRange> = emptyList(),
) : LauncherResult {
    override val id: String get() = app.id
    override val title: String get() = app.label
    override val subtitle: String? get() = null
}

@Immutable
data class ShortcutResult(
    val shortcut: AppShortcut,
    /** The app the shortcut belongs to; null when it has no entry in the app list. */
    val app: InstalledApp?,
    override val titleHighlights: List<IntRange> = emptyList(),
) : LauncherResult {
    override val id: String get() = shortcut.id
    override val title: String get() = shortcut.label
    override val subtitle: String? get() = app?.label
}

@Immutable
data class SettingResult(
    val setting: SettingDestination,
    override val titleHighlights: List<IntRange> = emptyList(),
) : LauncherResult {
    override val id: String get() = setting.id
    override val title: String get() = setting.title
    override val subtitle: String? get() = null
}

/**
 * An answer worked out from the query, or something the query can open on the web. It is not found
 * by the search, so it has no highlights and is never remembered as a pick.
 */
@Immutable
data class CommandResult(val command: Command) : LauncherResult {
    /** One id per kind, not per query, so the row stays the same row while the user types. */
    override val id: String
        get() = when (command) {
            is Calculation -> "command:calculation"
            is Conversion -> "command:conversion"
            is WebSearch -> "command:web-search"
            is OpenLink -> "command:link"
        }

    override val title: String
        get() = when (command) {
            is Calculation -> command.answer
            is Conversion -> command.answer
            is WebSearch -> command.terms
            is OpenLink -> command.display
        }

    override val subtitle: String?
        get() = when (command) {
            is Calculation -> command.expression
            is Conversion -> command.amount
            is WebSearch -> command.engineName
            is OpenLink -> null
        }

    override val titleHighlights: List<IntRange> get() = emptyList()
}

/** In the order the list shows them: [Answer] leads the matches and [Web] follows them. */
enum class ResultSectionKind { Favorites, Recent, Suggested, Applications, Answer, Results, Web }

/** A titled run of rows. The same app can sit in two sections, so rows are keyed by section and id. */
@Immutable
data class ResultSection(
    val kind: ResultSectionKind,
    val results: List<LauncherResult>,
)
