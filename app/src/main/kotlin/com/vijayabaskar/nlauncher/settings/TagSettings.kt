package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.search.ResultKind
import kotlinx.serialization.Serializable

/**
 * One of the user's tags, in their order. A tag can exist with nothing tagged yet, so it is stored
 * apart from the items' tags. [pinned] tags show as chips at the top of the empty Search screen.
 */
@Serializable
data class TagEntry(
    val name: String,
    val pinned: Boolean = true,
)

/**
 * The name a marked result had when the user tagged, starred or hid it, shown on a placeholder row
 * when its provider is off, lacks access or no longer has it. Nothing else is kept: this document
 * goes to the user's cloud backup and to exported backups, so a contact's numbers and addresses, a
 * file's folder and any URI beyond the key stay with their provider, which shows them live.
 */
@Serializable
data class SavedResult(
    val title: String,
)

/**
 * Whether a contact's [name] is its number or address rather than a name, as Android names a
 * contact that has none. Such a name is never stored.
 */
fun isNumberOrAddress(name: String): Boolean = '@' in name || (name.any(Char::isDigit) && name.none(Char::isLetter))

/**
 * The kinds the user can give a name of their own, besides apps, whose name is in [AppOverride]. An
 * event's key is one occurrence, an online result and a site are named by their page, and an action
 * is worked out from the query, so a name for any of those would soon stand on nothing.
 */
val RenameableKinds = setOf(ResultKind.Shortcut, ResultKind.Setting, ResultKind.Contact, ResultKind.File)
