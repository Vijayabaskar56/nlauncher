package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

// The words and glyphs every provider row shares, by kind, so a provider supplies data only.

/** The glyph a provider row shows on its plate, and while its picture loads. */
internal fun providerGlyph(result: ProviderResult): ImageVector = when (result) {
    is ContactResult -> V2Glyphs.Contact
    is EventResult -> V2Glyphs.Calendar
    is FileResult -> when (kindOf(result.file)) {
        FileKind.Image -> V2Glyphs.Gallery
        FileKind.Video -> V2Glyphs.Video
        FileKind.Audio -> V2Glyphs.Music
        FileKind.Spreadsheet -> V2Glyphs.Sheet
        FileKind.Pdf, FileKind.Document, FileKind.Presentation, FileKind.Archive, FileKind.Apk, FileKind.Other -> V2Glyphs.Document
    }
    is ArticleResult -> V2Glyphs.Book
    is WebsiteResult -> SettingRowGlyphs.Browser
    is NoteResult -> V2Glyphs.Note
    is QuickActionResult -> quickActionGlyph(result.action.kind)
}

internal fun quickActionGlyph(kind: QuickActionKind): ImageVector = when (kind) {
    QuickActionKind.Call -> V2Glyphs.Phone
    QuickActionKind.Message -> V2Glyphs.Message
    QuickActionKind.Email -> V2Glyphs.Mail
    QuickActionKind.AddContact -> V2Glyphs.Plus
    QuickActionKind.SetAlarm -> V2Glyphs.Clock
    QuickActionKind.StartTimer -> V2Glyphs.Timer
    QuickActionKind.ScheduleEvent -> V2Glyphs.Calendar
    QuickActionKind.ShowOnMap -> V2Glyphs.Map
    QuickActionKind.Share -> V2Glyphs.Share
    QuickActionKind.SearchWeb -> CommandGlyphs.Web
    QuickActionKind.OpenLink -> CommandGlyphs.Link
    QuickActionKind.SearchInApp -> V2Glyphs.Search
    QuickActionKind.CustomIntent -> V2Glyphs.Bulb
    QuickActionKind.NewNote -> V2Glyphs.Note
}

/** [action] for [contact] as a row to launch, on their first number unless [number] says which; null when they have nothing to act on. */
internal fun contactQuickActionResult(contact: ContactItem, action: ResultAction, number: String? = null): QuickActionResult? =
    contactQuickAction(contact, action, number)?.let { quickAction ->
        val display = when (quickAction) {
            is QuickAction.Call -> quickAction.number
            is QuickAction.Message -> quickAction.number
            is QuickAction.Email -> quickAction.address
            else -> contact.name
        }
        QuickActionResult(quickAction, display)
    }

/** The kind a provider row names on its second line; for a quick action, the action itself. */
@StringRes
internal fun providerKindLabel(result: ProviderResult): Int = when (result) {
    is ContactResult -> R.string.launcher_kind_contact
    is EventResult -> R.string.launcher_kind_event
    is FileResult -> R.string.launcher_kind_file
    is ArticleResult -> R.string.launcher_kind_article
    is WebsiteResult -> R.string.launcher_kind_website
    is NoteResult -> R.string.launcher_kind_note
    is QuickActionResult -> quickActionLabel(result.action.kind)
}

@StringRes
internal fun quickActionLabel(kind: QuickActionKind): Int = when (kind) {
    QuickActionKind.Call -> R.string.quick_action_call
    QuickActionKind.Message -> R.string.quick_action_message
    QuickActionKind.Email -> R.string.quick_action_email
    QuickActionKind.AddContact -> R.string.quick_action_add_contact
    QuickActionKind.SetAlarm -> R.string.quick_action_set_alarm
    QuickActionKind.StartTimer -> R.string.quick_action_start_timer
    QuickActionKind.ScheduleEvent -> R.string.quick_action_schedule_event
    QuickActionKind.ShowOnMap -> R.string.quick_action_show_on_map
    QuickActionKind.Share -> R.string.quick_action_share
    QuickActionKind.SearchWeb -> R.string.quick_action_search_web
    QuickActionKind.OpenLink -> R.string.quick_action_open_link
    QuickActionKind.SearchInApp -> R.string.quick_action_search_in_apps
    QuickActionKind.CustomIntent -> R.string.quick_action_custom_actions
    QuickActionKind.NewNote -> R.string.quick_action_new_note
}

/** What a quick action's pill and row call it: the app searched in, the user's own label, or the kind's verb. */
@Composable
internal fun quickActionTitle(action: QuickAction): String = when (action) {
    is QuickAction.SearchInApp -> stringResource(R.string.quick_action_search_in_app, action.appLabel)
    is QuickAction.CustomIntent -> action.label
    else -> stringResource(quickActionLabel(action.kind))
}

/** What TalkBack and the Enter button read for [result]: the action with what it acts on, such as "Search “cats” in YouTube". */
@Composable
internal fun quickActionDescription(result: QuickActionResult): String = when (val action = result.action) {
    is QuickAction.SearchInApp -> stringResource(R.string.quick_action_search_in_app_description, result.display, action.appLabel)
    else -> stringResource(R.string.quick_action_description, quickActionTitle(action), result.display)
}

/** What the access row asks for, and why. */
@StringRes
internal fun accessTitle(access: RequiredAccess): Int = when (access) {
    RequiredAccess.Contacts -> R.string.access_contacts_title
    RequiredAccess.Calendar -> R.string.access_calendar_title
    RequiredAccess.Media -> R.string.access_media_title
    RequiredAccess.Location -> R.string.access_location_title
}
