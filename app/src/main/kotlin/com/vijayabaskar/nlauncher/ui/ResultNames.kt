package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.RenameableKinds
import com.vijayabaskar.nlauncher.settings.isNumberOrAddress

// The user's own names for shortcuts, settings pages, contacts and files, keyed by `ResultKey.serialized`.

val LauncherResult.canBeRenamed: Boolean get() = resultKey?.kind in RenameableKinds

/**
 * This result called [name], or by its own name when that is null. A kind that cannot be renamed
 * stays as it is. What the query matched was found in the old name, so the highlights go.
 */
fun LauncherResult.withName(name: String?): LauncherResult = when (this) {
    is ShortcutResult -> copy(customName = name, titleHighlights = emptyList())
    is SettingResult -> copy(customName = name, titleHighlights = emptyList())
    is ContactResult -> copy(customName = name, titleHighlights = emptyList())
    is FileResult -> copy(customName = name, titleHighlights = emptyList())
    else -> this
}

/** This result under the name [names] holds for it, if any. */
fun LauncherResult.named(names: Map<String, String>): LauncherResult {
    if (names.isEmpty()) return this
    val name = names[resultKey?.serialized] ?: return this
    return withName(name)
}

/** What it is called apart from any name the user gave it. */
val LauncherResult.ownTitle: String get() = withName(null).title

/** The name to store for [typed]: null, for the item's own, when it is blank or [ownName] itself. */
fun chosenName(ownName: String, typed: String): String? = typed.trim().takeUnless { name -> name.isEmpty() || name == ownName }

/** Whether [name] may be stored for this result: a contact's number or address never is. */
fun LauncherResult.acceptsName(name: String?): Boolean =
    name == null || resultKey?.kind != ResultKind.Contact || !isNumberOrAddress(name)

/** [key] called [name], or by its own name again when that is null. */
fun LauncherSettings.withResultName(key: String, name: String?): LauncherSettings =
    copy(resultNames = if (name == null) resultNames - key else resultNames + (key to name))
