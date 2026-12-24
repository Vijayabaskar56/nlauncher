package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Immutable
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.WebsiteItem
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
    /** The name the user gave it, shown instead of its own; see [withName]. */
    val customName: String? = null,
) : LauncherResult {
    override val id: String get() = shortcut.id
    override val title: String get() = customName ?: shortcut.label
    override val subtitle: String? get() = app?.label
}

@Immutable
data class SettingResult(
    val setting: SettingDestination,
    override val titleHighlights: List<IntRange> = emptyList(),
    /** The name the user gave it, shown instead of its own; see [withName]. */
    val customName: String? = null,
) : LauncherResult {
    override val id: String get() = setting.id
    override val title: String get() = customName ?: setting.title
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
            is CurrencyConversion -> "command:currency"
            is WebSearch -> "command:web-search"
            is OpenLink -> "command:link"
        }

    override val title: String
        get() = when (command) {
            is Calculation -> command.answer
            is Conversion -> command.answer
            is CurrencyConversion -> command.answer
            is WebSearch -> command.terms
            is OpenLink -> command.display
        }

    override val subtitle: String?
        get() = when (command) {
            is Calculation -> command.expression
            is Conversion -> command.amount
            is CurrencyConversion -> command.amount
            is WebSearch -> command.engineName
            is OpenLink -> null
        }

    override val titleHighlights: List<IntRange> get() = emptyList()
}

/**
 * Something a `SearchProvider` found. Each kind only carries its item; the row, its glyph, what a
 * tap opens and the long-press sheet are shared, so a new provider supplies data and nothing else.
 * Its [id] is its [key], so tags, favourites, hiding and the usage history all name it the same way.
 */
@Immutable
sealed interface ProviderResult : LauncherResult {
    val key: ResultKey
    override val id: String get() = key.serialized

    /** Whether opening it is remembered for ranking. False for rows worked out from the query alone. */
    val remembersPick: Boolean get() = true

    /** A picture the row shows instead of its glyph once loaded, such as a contact's photo. */
    val hasImage: Boolean get() = false

    /** This result with [highlights] marking what the query matched in its title. */
    fun highlighted(highlights: List<IntRange>): ProviderResult
}

@Immutable
data class ContactResult(
    val contact: ContactItem,
    override val titleHighlights: List<IntRange> = emptyList(),
    /** The name the user gave it, shown instead of its own; see [withName]. */
    val customName: String? = null,
) : ProviderResult {
    override val key: ResultKey get() = ResultKey(ResultKind.Contact, contact.lookupKey)
    override val title: String get() = customName ?: contact.name
    override val subtitle: String? get() = contact.phones.firstOrNull() ?: contact.emails.firstOrNull()
    override val hasImage: Boolean get() = contact.photoUri != null
    override fun highlighted(highlights: List<IntRange>) = copy(titleHighlights = highlights)
}

@Immutable
data class EventResult(
    val event: EventItem,
    override val titleHighlights: List<IntRange> = emptyList(),
) : ProviderResult {
    /** One key per occurrence, so a weekly meeting's rows stay apart. */
    override val key: ResultKey get() = ResultKey(ResultKind.Event, "${event.eventId}@${event.beginMs}")
    override val title: String get() = event.title
    override val subtitle: String? get() = event.detail
    override fun highlighted(highlights: List<IntRange>) = copy(titleHighlights = highlights)
}

@Immutable
data class FileResult(
    val file: FileItem,
    override val titleHighlights: List<IntRange> = emptyList(),
    /** The name the user gave it, shown instead of its own; see [withName]. */
    val customName: String? = null,
) : ProviderResult {
    override val key: ResultKey get() = ResultKey(ResultKind.File, file.contentUri)
    override val title: String get() = customName ?: file.name
    override val subtitle: String? get() = file.detail

    /** Photos and videos show the system's thumbnail. */
    override val hasImage: Boolean
        get() = file.mimeType?.let { type -> type.startsWith("image/") || type.startsWith("video/") } == true
    override fun highlighted(highlights: List<IntRange>) = copy(titleHighlights = highlights)
}

@Immutable
data class ArticleResult(
    val article: ArticleItem,
    override val titleHighlights: List<IntRange> = emptyList(),
) : ProviderResult {
    override val key: ResultKey get() = ResultKey(ResultKind.Article, article.url)
    override val title: String get() = article.title
    override val subtitle: String? get() = article.summary ?: article.source.takeIf(String::isNotEmpty)
    override val hasImage: Boolean get() = article.imageUrl != null
    override fun highlighted(highlights: List<IntRange>) = copy(titleHighlights = highlights)
}

@Immutable
data class WebsiteResult(
    val website: WebsiteItem,
    override val titleHighlights: List<IntRange> = emptyList(),
) : ProviderResult {
    override val key: ResultKey get() = ResultKey(ResultKind.Website, website.url)
    override val title: String get() = website.title
    override val subtitle: String? get() = website.description ?: website.url.removePrefix("https://").removePrefix("http://")
    override val hasImage: Boolean get() = website.iconUrl != null
    override fun highlighted(highlights: List<IntRange>) = copy(titleHighlights = highlights)
}

/**
 * A note in the sibling app [packageName]. What it says is private: opening it is not remembered,
 * since the usage history keeps what was typed, and it cannot be starred, tagged or hidden.
 */
@Immutable
data class NoteResult(
    val packageName: String,
    val noteId: String,
    override val title: String,
    override val subtitle: String?,
) : ProviderResult {
    override val key: ResultKey get() = ResultKey(ResultKind.Note, noteId)
    override val titleHighlights: List<IntRange> get() = emptyList()
    override val remembersPick: Boolean get() = false
    override fun highlighted(highlights: List<IntRange>) = this
}

/**
 * An action worked out from the query, such as calling a typed number. Like a command, it is
 * never remembered as a pick; its row names the action as its kind and [display] as its title.
 */
@Immutable
data class QuickActionResult(
    val action: QuickAction,
    /** What the action acts on, as the row shows it, such as `+44 20 7946 0958` or `16:30`. */
    val display: String,
    /** Whether Enter may run it from the quick actions section; only the first action of a plain number, address, time, span or place. */
    val takesEnter: Boolean = false,
) : ProviderResult {
    /** One key per kind (per app or custom action for those), not per query, so the row stays the same row while the user types. */
    override val key: ResultKey get() = ResultKey(ResultKind.QuickAction, action.identity)
    override val title: String get() = display
    override val subtitle: String? get() = null
    override val titleHighlights: List<IntRange> get() = emptyList()
    override val remembersPick: Boolean get() = false

    /** A search inside an app shows that app's icon. */
    override val hasImage: Boolean get() = action is QuickAction.SearchInApp
    override fun highlighted(highlights: List<IntRange>) = this
}

/**
 * The one row that stands in for every provider still waiting for access, listing the [accesses]
 * they need in provider order. A tap asks for all of them; nothing is asked until then. Its row
 * draws its own words, so [title] is only a name.
 */
@Immutable
data class AccessResult(val accesses: List<RequiredAccess>) : LauncherResult {
    override val id: String get() = "access"
    override val title: String get() = accesses.joinToString { access -> access.name }
    override val subtitle: String? get() = null
    override val titleHighlights: List<IntRange> get() = emptyList()
}

/** The key tags, favourites and hiding use for this row; null for a command or an access row, which are never marked. */
val LauncherResult.resultKey: ResultKey?
    get() = when (this) {
        is AppResult -> ResultKey(ResultKind.App, app.id)
        is ShortcutResult -> ResultKey(ResultKind.Shortcut, shortcut.id)
        is SettingResult -> ResultKey(ResultKind.Setting, setting.id)
        is ProviderResult -> key
        is CommandResult, is AccessResult -> null
    }

/**
 * In the order the list holds them; a typed query's list is drawn bottom up, so [Answer] sits
 * nearest the search field, then [Results], and [Web] furthest. Enter opens the first row of the
 * first section, so provider sections come after [Results] and never take Enter from an app.
 */
enum class ResultSectionKind {
    Favorites,
    Recent,
    Suggested,
    Applications,

    /** Hidden apps and results, shown on the browse view only while the eye is on. */
    Hidden,
    Answer,
    Results,
    QuickActions,
    Contacts,
    Events,
    Notes,

    /** Photos and videos, drawn as a strip of pictures. */
    Photos,

    /** Audio, and documents where the phone allows them. */
    Files,
    Articles,
    Websites,
    Web,
}

/** A titled run of rows. The same app can sit in two sections, so rows are keyed by section and id. */
@Immutable
data class ResultSection(
    val kind: ResultSectionKind,
    val results: List<LauncherResult>,
    /**
     * The rows answer an earlier query: a provider's ranked answer kept until it answers this one,
     * so its section does not blink. Shown, but never the Enter target.
     */
    val heldOver: Boolean = false,
    /** How many the query matches in all; more than [results] holds when the source stopped at its cap. */
    val total: Int = results.size,
)

/** This section with only [kept] of its results; the rows left out no longer count towards the total. */
internal fun ResultSection.keeping(kept: List<LauncherResult>): ResultSection =
    copy(results = kept, total = total - (results.size - kept.size))

internal fun LauncherResult.withHighlights(highlights: List<IntRange>): LauncherResult = when (this) {
    is AppResult -> copy(titleHighlights = highlights)
    is ShortcutResult -> copy(titleHighlights = highlights)
    is SettingResult -> copy(titleHighlights = highlights)
    is ProviderResult -> highlighted(highlights)
    is CommandResult, is AccessResult -> this
}

/**
 * Whether a row showing this result looks and acts the same for [other]. Rows draw no highlights,
 * and typing further changes them on every keystroke, so a row may keep the instance it has.
 */
internal fun LauncherResult.drawsSameAs(other: LauncherResult): Boolean =
    this === other || this == other || withHighlights(emptyList()) == other.withHighlights(emptyList())
