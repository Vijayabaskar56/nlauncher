package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import java.util.Locale

/** What kind of row the action panel was opened on. */
enum class ActionTargetKind {
    App,
    Shortcut,
    Setting,

    /** A sum or a conversion, whose row copies its answer. */
    Answer,

    /** A web search or a typed address, whose row opens the browser. */
    Web,

    /** Something a search provider found, such as a contact or a file. */
    Found,

    /** An action worked out from the query, such as calling a typed number; nothing lasting to mark. */
    QuickAction,
}

/** One entry of the action panel, in the order the panel lists them. */
enum class ResultAction {
    Open,

    /** A contact's main number in the dialler. */
    Call,

    /** A new text to a contact's main number. */
    Message,

    /** A new email to a contact's first address. */
    Email,

    /** A file, an event or a link, through the system's share sheet. */
    Share,
    ShowInFolder,
    CopyLink,

    /** To an event's place, in the maps app. */
    Directions,
    AddToHome,
    Copy,
    AddToFavourites,
    RemoveFromFavourites,
    EditTags,
    Customise,

    /** Gives anything but an app a name of the user's own; an app's name is part of [Customise]. */
    Rename,
    Hide,

    /** Hidden, and listed because hidden items are being shown. */
    Unhide,
    AppInfo,
    Uninstall,

    /** An updated system app cannot be removed; the system offers to roll it back to the factory version instead. */
    UninstallUpdates,
}

/**
 * The actions the panel offers for a row.
 *
 * An app gets the full set, minus [ResultAction.AddToHome] when it is already on Home
 * ([isOnHome]). A shortcut, a setting and a found row (a contact, an event, a file) can be opened,
 * starred, tagged and hidden; a shortcut also shows its app's details when it has an app in the
 * list ([hasOwnerApp]). A web search, a typed address and a quick action can be opened but not
 * marked, and an answer only copied. A found row and a typed address also list their [own] actions,
 * the ones their row is swiped for (see [rowSwipes]). A row that is hidden already ([isHidden]) can
 * be unhidden instead, and one that can have a name of its own ([canRename]) renamed. The uninstall
 * entry follows [uninstallAction].
 */
fun resultActions(
    kind: ActionTargetKind,
    own: List<ResultAction> = emptyList(),
    isFavorite: Boolean = false,
    isHidden: Boolean = false,
    isOnHome: Boolean = false,
    canRename: Boolean = false,
    hasOwnerApp: Boolean = false,
    isSystemApp: Boolean = false,
    isUpdatedSystemApp: Boolean = false,
): List<ResultAction> = when (kind) {
    ActionTargetKind.Web -> listOf(ResultAction.Open) + own
    ActionTargetKind.QuickAction -> listOf(ResultAction.Open)
    ActionTargetKind.Answer -> listOf(ResultAction.Copy)
    ActionTargetKind.Setting, ActionTargetKind.Found -> listOf(ResultAction.Open) + own + markActions(isFavorite, isHidden, canRename)
    ActionTargetKind.Shortcut -> listOf(ResultAction.Open) + markActions(isFavorite, isHidden, canRename) + listOfNotNull(ResultAction.AppInfo.takeIf { hasOwnerApp })
    ActionTargetKind.App -> listOfNotNull(
        ResultAction.Open,
        if (isOnHome) null else ResultAction.AddToHome,
        if (isFavorite) ResultAction.RemoveFromFavourites else ResultAction.AddToFavourites,
        ResultAction.EditTags,
        ResultAction.Customise,
        hideAction(isHidden),
        ResultAction.AppInfo,
        uninstallAction(isSystemApp, isUpdatedSystemApp),
    )
}

/** The quick actions a contact row offers after Open, in panel order. */
val ContactQuickActions = listOf(ResultAction.Call, ResultAction.Message, ResultAction.Email)

/**
 * What a contact's long press offers: Open, each of [ContactQuickActions] the contact has a number
 * or address for, then star, tag, rename and hide like any found row.
 */
fun contactActions(contact: ContactItem, isFavorite: Boolean = false, isHidden: Boolean = false): List<ResultAction> =
    listOf(ResultAction.Open) +
        ContactQuickActions.filter { action -> contactQuickAction(contact, action) != null } +
        markActions(isFavorite, isHidden, canRename = true)

/** One entry of a menu: what it does and, for a contact with several numbers, to which. */
data class ActionEntry(val action: ResultAction, val number: ContactNumber? = null)

/**
 * These actions as menu entries for [result]. A contact with several numbers gets one Call and one
 * Message for each, main number first; everything else is one entry each.
 */
fun List<ResultAction>.entriesFor(result: LauncherResult): List<ActionEntry> {
    val numbers = (result as? ContactResult)?.contact?.allNumbers.orEmpty()
    return flatMap { action ->
        val isPerNumber = action == ResultAction.Call || action == ResultAction.Message
        if (isPerNumber && numbers.size > 1) numbers.map { number -> ActionEntry(action, number) } else listOf(ActionEntry(action))
    }
}

/**
 * What [action] does for [contact], or null when it has nothing to act on. Without a [number] it is
 * the first, the one the row shows: the contact's default.
 */
fun contactQuickAction(contact: ContactItem, action: ResultAction, number: String? = null): QuickAction? = when (action) {
    ResultAction.Call -> (number ?: contact.phones.firstOrNull())?.let(QuickAction::Call)
    ResultAction.Message -> (number ?: contact.phones.firstOrNull())?.let(QuickAction::Message)
    ResultAction.Email -> contact.emails.firstOrNull()?.let(QuickAction::Email)
    else -> null
}

private fun markActions(isFavorite: Boolean, isHidden: Boolean, canRename: Boolean): List<ResultAction> = listOfNotNull(
    if (isFavorite) ResultAction.RemoveFromFavourites else ResultAction.AddToFavourites,
    ResultAction.EditTags,
    ResultAction.Rename.takeIf { canRename },
    hideAction(isHidden),
)

private fun hideAction(isHidden: Boolean): ResultAction = if (isHidden) ResultAction.Unhide else ResultAction.Hide

/** What asking for an app to be placed on Home did, for the action panel to report. */
enum class AddToHomeOutcome { Added, AlreadyThere, NoRoom }

/**
 * How an app can be removed, from its `ApplicationInfo` flags. An app the user installed is
 * uninstalled. A system app that has been updated can only lose its updates, so the entry says
 * that instead of promising a removal. A system app as shipped cannot be removed, so it gets none.
 */
fun uninstallAction(isSystemApp: Boolean, isUpdatedSystemApp: Boolean): ResultAction? = when {
    !isSystemApp -> ResultAction.Uninstall
    isUpdatedSystemApp -> ResultAction.UninstallUpdates
    else -> null
}

private const val TAG_SEPARATOR = ','

/** The tags after an edit, and what stays in the field because the user has not finished typing it. */
data class TagInput(val tags: List<String>, val remainder: String)

/**
 * Adds what the user typed in the tag field to [current]. A comma ends a tag, so a pasted
 * `"work, mail"` adds two. Text after the last comma is still being typed and comes back as
 * [TagInput.remainder], unless [commitAll] is set (the keyboard's Done, or Save), which adds it too.
 * Every tag follows [cleanTags].
 */
fun addTypedTags(current: List<String>, typed: String, commitAll: Boolean): TagInput {
    val parts = typed.split(TAG_SEPARATOR)
    val finished = if (commitAll) parts else parts.dropLast(1)
    val remainder = if (commitAll) "" else parts.last()
    return TagInput(tags = cleanTags(current + finished), remainder = remainder)
}

/** Longest tag kept or created; stops a long word making a chip wider than the sheet. */
const val MAX_TAG_LENGTH = 40

/**
 * Tags as they are stored: trimmed, capped at [MAX_TAG_LENGTH], never blank, and never repeated.
 * Two tags that differ only in case are the same tag, since search ignores case; the first one
 * keeps its spelling.
 */
fun cleanTags(tags: List<String>): List<String> =
    tags.asSequence()
        .map { tag -> tag.trim().take(MAX_TAG_LENGTH).trim() }
        .filter { tag -> tag.isNotEmpty() }
        .distinctBy { tag -> tag.lowercase(Locale.ROOT) }
        .toList()
