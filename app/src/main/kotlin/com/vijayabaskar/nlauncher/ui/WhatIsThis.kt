package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.uikit.R as KitR
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2Dialog
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout

/** What a long-press menu says when the user asks what a thing is, described in plain words. */
@Composable
internal fun whatIsThisText(result: LauncherResult): String = when (result) {
    is AppResult -> stringResource(R.string.what_is_app, result.title)
    is ShortcutResult -> result.app?.let { app ->
        stringResource(R.string.what_is_shortcut, result.title, app.label)
    } ?: stringResource(R.string.what_is_shortcut_alone, result.title)
    is SettingResult -> stringResource(R.string.what_is_setting, result.title)
    is ContactResult -> when {
        result.contact.phones.isNotEmpty() -> stringResource(R.string.what_is_contact, result.title)
        result.contact.emails.isNotEmpty() -> stringResource(R.string.what_is_contact_email, result.title)
        else -> stringResource(R.string.what_is_contact_alone, result.title)
    }
    is EventResult -> if (result.event.place.isNullOrBlank()) {
        stringResource(R.string.what_is_event_alone, result.title)
    } else {
        stringResource(R.string.what_is_event, result.title)
    }
    is FileResult -> stringResource(R.string.what_is_file, result.title)
    is ArticleResult, is WebsiteResult -> stringResource(R.string.what_is_web_result, result.title)
    is NoteResult -> stringResource(R.string.what_is_note, result.title)
    is QuickActionResult -> stringResource(R.string.what_is_quick_action, result.title)
    is ProviderResult -> stringResource(R.string.what_is_provider_result, result.title)
    is AccessResult -> stringResource(R.string.what_is_access)
    is CommandResult -> when (result.command) {
        is Calculation, is Conversion, is CurrencyConversion -> stringResource(R.string.what_is_answer)
        is WebSearch -> stringResource(R.string.what_is_web_search)
        is OpenLink -> stringResource(R.string.what_is_link)
    }
}

/** A small dialog explaining one result, opened from its long-press menu. */
@Composable
internal fun WhatIsThisDialog(
    result: LauncherResult,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.what_is_this)
    val body = whatIsThisText(result)
    V2Dialog(onDismiss = onDismiss) {
        V2SheetLayout(
            title = title,
            buttons = {
                V2ActionButton(
                    label = stringResource(KitR.string.v2_done),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Text(
                text = result.title,
                style = LauncherTheme.typography.titleStrong,
                color = LauncherTheme.colors.text,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = body,
                style = LauncherTheme.typography.paragraph,
                color = LauncherTheme.colors.text2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A small dialog explaining a Home item (a tile, folder or widget). */
@Composable
internal fun WhatIsThisHomeDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
) {
    V2Dialog(onDismiss = onDismiss) {
        V2SheetLayout(
            title = stringResource(R.string.what_is_this),
            buttons = {
                V2ActionButton(
                    label = stringResource(KitR.string.v2_done),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Text(
                text = title,
                style = LauncherTheme.typography.titleStrong,
                color = LauncherTheme.colors.text,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = body,
                style = LauncherTheme.typography.paragraph,
                color = LauncherTheme.colors.text2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
