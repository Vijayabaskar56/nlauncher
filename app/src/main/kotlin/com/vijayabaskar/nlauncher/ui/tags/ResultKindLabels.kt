package com.vijayabaskar.nlauncher.ui.tags

import androidx.annotation.StringRes
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.ui.LauncherResult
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
    ResultKind.Place -> R.string.result_kind_place
    ResultKind.QuickAction -> R.string.result_kind_action
}
