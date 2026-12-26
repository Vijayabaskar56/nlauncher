package com.vijayabaskar.nlauncher.ui.tags

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.resultKey

/** What kind of result a row is, said under its name where rows of every kind are listed together. */
@StringRes
fun kindLabelOf(result: LauncherResult): Int = result.resultKey?.kind?.let(::kindLabelOf) ?: R.string.result_kind_app

@StringRes
fun kindLabelOf(kind: ResultKind): Int = when (kind) {
    ResultKind.App -> R.string.result_kind_app
    ResultKind.Shortcut -> R.string.result_kind_shortcut
    ResultKind.Setting -> R.string.result_kind_setting
    ResultKind.Contact -> R.string.result_kind_contact
    ResultKind.Event -> R.string.result_kind_event
    ResultKind.File -> R.string.result_kind_file
    ResultKind.Article -> R.string.result_kind_article
    ResultKind.Website -> R.string.result_kind_website
    ResultKind.QuickAction -> R.string.result_kind_action
    ResultKind.Note -> R.string.launcher_kind_note
}

/** The glyph a placeholder row shows for a marked result that cannot be drawn now. */
internal fun kindGlyph(kind: ResultKind): ImageVector = when (kind) {
    ResultKind.App -> V2Glyphs.Grid
    ResultKind.Shortcut -> V2Glyphs.Shortcut
    ResultKind.Setting -> V2Glyphs.Settings
    ResultKind.Contact -> V2Glyphs.Contact
    ResultKind.Event -> V2Glyphs.Calendar
    ResultKind.File -> V2Glyphs.Document
    ResultKind.Article -> V2Glyphs.Book
    ResultKind.Website -> SettingRowGlyphs.Browser
    ResultKind.QuickAction -> V2Glyphs.Bolt
    ResultKind.Note -> V2Glyphs.Note
}
