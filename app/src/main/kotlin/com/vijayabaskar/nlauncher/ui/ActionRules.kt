package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ContactItem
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

    /** Something a search provider found, such as a contact or a file. Tags, favourites and hiding come with the tags batch. */
    Found,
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
    AddToHome,
    Copy,
    AddToFavourites,
    RemoveFromFavourites,
    EditTags,
    Customise,
    Hide,
    AppInfo,
    Uninstall,

    /** An updated system app cannot be removed; the system offers to roll it back to the factory version instead. */
    UninstallUpdates,
}

/**
 * The actions the panel offers for a row.
 *
 * An app gets the full set, minus [ResultAction.AddToHome] when it is already on Home
 * ([isOnHome]). A shortcut can be opened, and its app's details shown when the shortcut has an
 * app in the list ([hasOwnerApp]). A setting, a web search and a typed address can only be
 * opened, and an answer only copied. The uninstall entry follows [uninstallAction].
 */
fun resultActions(
    kind: ActionTargetKind,
    isFavorite: Boolean = false,
    isOnHome: Boolean = false,
    hasOwnerApp: Boolean = false,
    isSystemApp: Boolean = false,
    isUpdatedSystemApp: Boolean = false,
): List<ResultAction> = when (kind) {
    ActionTargetKind.Setting, ActionTargetKind.Web, ActionTargetKind.Found -> listOf(ResultAction.Open)
    ActionTargetKind.Answer -> listOf(ResultAction.Copy)
    ActionTargetKind.Shortcut -> if (hasOwnerApp) listOf(ResultAction.Open, ResultAction.AppInfo) else listOf(ResultAction.Open)
    ActionTargetKind.App -> listOfNotNull(
        ResultAction.Open,
        if (isOnHome) null else ResultAction.AddToHome,
        if (isFavorite) ResultAction.RemoveFromFavourites else ResultAction.AddToFavourites,
        ResultAction.EditTags,
        ResultAction.Customise,
        ResultAction.Hide,
        ResultAction.AppInfo,
        uninstallAction(isSystemApp, isUpdatedSystemApp),
    )
}

/** The quick actions a contact row offers after Open, in panel order. */
val ContactQuickActions = listOf(ResultAction.Call, ResultAction.Message, ResultAction.Email)

/** What a contact's row and long press offer: Open, then each of [ContactQuickActions] the contact has a number or address for. */
fun contactActions(contact: ContactItem): List<ResultAction> =
    listOf(ResultAction.Open) + ContactQuickActions.filter { action -> contactQuickAction(contact, action) != null }

/**
 * The buttons on a contact's row: Call and Message for a contact with a number, else Email for one
 * with an address. Email beside two others would squeeze the name, so it stays in the long press.
 */
fun contactRowButtons(contact: ContactItem): List<ResultAction> = when {
    contact.phones.isNotEmpty() -> listOf(ResultAction.Call, ResultAction.Message)
    contact.emails.isNotEmpty() -> listOf(ResultAction.Email)
    else -> emptyList()
}

/**
 * What [action] does for [contact], or null when it has nothing to act on. The first number is
 * the one the row shows, the contact's default.
 */
fun contactQuickAction(contact: ContactItem, action: ResultAction): QuickAction? = when (action) {
    ResultAction.Call -> contact.phones.firstOrNull()?.let(QuickAction::Call)
    ResultAction.Message -> contact.phones.firstOrNull()?.let(QuickAction::Message)
    ResultAction.Email -> contact.emails.firstOrNull()?.let(QuickAction::Email)
    else -> null
}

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
