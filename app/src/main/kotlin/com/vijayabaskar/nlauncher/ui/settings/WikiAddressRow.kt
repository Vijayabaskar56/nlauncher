package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.online.wikipedia.typedWikiBaseUrl
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2TextField

/**
 * Which wiki Wikipedia search asks: the user's language's Wikipedia, or a MediaWiki site of their
 * own. It is [waiting] while Wikipedia search cannot run; the row above it says why.
 */
@Composable
internal fun WikiAddressRow(url: String, waiting: Boolean, onChange: (String) -> Unit) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    NavigationRow(
        label = stringResource(R.string.settings_wiki_address),
        about = RowAbout.WikiAddress,
        description = url.ifBlank { stringResource(R.string.settings_wiki_address_default) },
        onClick = { isEditing = true },
        // It opens a dialog, not a page.
        showChevron = false,
        waiting = waiting,
        leading = { SettingsRowIcon(SettingRow.WikiAddress) },
    )
    if (isEditing) {
        WikiAddressDialog(url = url, onSave = onChange, onDismiss = { isEditing = false })
    }
}

/**
 * Edits the wiki address. A wrong address is pointed out on Save, not while it is being typed. A
 * good one closes the dialog: [onDismiss] runs, then [onSave].
 */
@Composable
internal fun WikiAddressDialog(url: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(url) }
    var triedSave by rememberSaveable { mutableStateOf(false) }
    val saved = typedWikiBaseUrl(text)
    val showError = triedSave && saved == null
    fun SettingsDialogScope.save() {
        if (saved != null) closeThen { onSave(saved) } else triedSave = true
    }
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_wiki_address_title),
        confirmButton = {
            V2ActionButton(label = stringResource(R.string.settings_wiki_address_save), onClick = { save() })
        },
        dismissButton = { CancelButton() },
        text = {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            V2TextField(
                value = text,
                onValueChange = { newText ->
                    text = newText.take(MAX_WIKI_ADDRESS_LENGTH)
                    triedSave = false
                },
                label = stringResource(R.string.settings_wiki_address_field),
                placeholder = WIKI_ADDRESS_EXAMPLE,
                supportingText = stringResource(
                    if (showError) R.string.settings_wiki_address_error else R.string.settings_wiki_address_hint,
                ),
                isError = showError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        },
    )
}

private const val MAX_WIKI_ADDRESS_LENGTH = 200
private const val WIKI_ADDRESS_EXAMPLE = "https://wiki.example.org"
