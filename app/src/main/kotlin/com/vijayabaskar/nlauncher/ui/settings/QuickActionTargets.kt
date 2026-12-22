package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.CustomActionProblem
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.DEFAULT_CUSTOM_INTENT_ACTION
import com.vijayabaskar.nlauncher.commands.customActionProblems
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.withSearchAppAdded
import com.vijayabaskar.nlauncher.settings.withSearchAppMoved
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import java.util.UUID

/**
 * The installed apps the Search-in-apps list names and draws, and how to find the ones that take a
 * search. The activity builds it, as it builds the hidden apps' loaders.
 */
@Immutable
class SearchAppChoices(
    /** Every installed app, so an added package shows its name and icon. */
    val installed: List<InstalledApp>,
    /** The apps whose own search a quick action can open; reads the package manager, so it is only asked for when the picker opens. */
    val loadSearchable: suspend () -> List<InstalledApp>,
    val loadIcon: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val cachedIcon: (InstalledApp, sizePx: Int) -> ImageBitmap?,
) {
    /** The personal-profile app for [packageName], or null once it is uninstalled. */
    fun appFor(packageName: String): InstalledApp? =
        installed.firstOrNull { app -> app.profile == ProfileKind.Personal && app.component.packageName == packageName }

    companion object {
        val None = SearchAppChoices(installed = emptyList(), loadSearchable = { emptyList() }, loadIcon = { _, _ -> null }, cachedIcon = { _, _ -> null })
    }
}

/** [packageName] put back at [at] after it was removed, or last when the list has since grown shorter. */
internal fun LauncherSettings.withSearchAppRestored(packageName: String, at: Int): LauncherSettings {
    if (packageName in searchInApps) return this
    val added = withSearchAppAdded(packageName)
    return added.withSearchAppMoved(packageName, at - added.searchInApps.lastIndex)
}

/**
 * The apps a query searches inside, in their order, with a row to add one. None are added until the
 * user picks them. [onRestore] puts a removed app back at its place, from the Undo in [onMessage].
 */
@Composable
internal fun SearchAppsSection(
    packages: List<String>,
    choices: SearchAppChoices,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRestore: (packageName: String, at: Int) -> Unit,
    onMessage: PostMessage,
) {
    var picking by rememberSaveable { mutableStateOf(false) }

    SettingsSectionLabel(title = stringResource(R.string.settings_search_apps))
    SettingsRowList(
        items = packages,
        key = { packageName -> packageName },
        emptyText = stringResource(R.string.settings_search_apps_none),
        onMove = { packageName, move -> onMove(packageName, move.by) },
    ) { packageName ->
        val app = choices.appFor(packageName)
        val label = app?.label ?: packageName
        val removed = stringResource(R.string.home_removed, label)
        V2SettingsRow(
            title = label,
            trailing = V2SettingsTrailing.None,
            leading = { AppIcon(app, choices) },
            leadingSize = V2Spacing.leadingPlate,
            modifier = rowModifier,
            action = {
                Row {
                    ListRemoveButton(
                        label = stringResource(R.string.settings_search_apps_remove, label),
                        onRemove = {
                            val at = packages.indexOf(packageName)
                            onRemove(packageName)
                            onMessage(removed) { onRestore(packageName, at) }
                        },
                    )
                    Handle()
                }
            },
        )
    }
    // Its own card: a glyph row beside the apps' larger icons would break their text column.
    SettingsCardGap()
    SettingsCard { AddRow(label = stringResource(R.string.settings_search_apps_add), onClick = { picking = true }) }
    SettingsNote(text = stringResource(R.string.settings_search_apps_note))

    if (picking) {
        SearchAppPicker(
            added = packages.toSet(),
            choices = choices,
            onPick = onAdd,
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun AppIcon(app: InstalledApp?, choices: SearchAppChoices) {
    if (app == null) {
        V2Icon(V2Glyphs.Search, V2Spacing.pageGlyph, LauncherTheme.colors.text)
        return
    }
    AsyncIcon(
        key = app.id,
        size = V2Spacing.leadingPlate,
        load = { sizePx -> choices.loadIcon(app, sizePx) },
        cached = { sizePx -> choices.cachedIcon(app, sizePx) },
    )
}

/** The searchable apps not yet added; a tap adds one. The list is read when the sheet opens. */
@Composable
private fun SearchAppPicker(
    added: Set<String>,
    choices: SearchAppChoices,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var searchable by remember { mutableStateOf<List<InstalledApp>?>(null) }
    LaunchedEffect(choices) { searchable = choices.loadSearchable() }
    val groups = remember(searchable, added, choices) {
        searchable?.let { apps ->
            val offered = apps.map { app ->
                AppChoice(key = app.component.packageName, label = app.label, icon = { AppIcon(app, choices) })
            }
            // The list stores packages, so an app with two launcher icons is one choice.
            listOf(AppChoiceGroup(title = null, choices = offered.filter { choice -> choice.key !in added }.distinctBy(AppChoice::key)))
        }
    }
    AppPickerSheet(
        title = stringResource(R.string.settings_search_apps_picker_title),
        groups = groups,
        emptyText = stringResource(R.string.settings_search_apps_picker_empty),
        onPick = onPick,
        onDismiss = onDismiss,
    )
}

/** The user's custom actions, in their order, with a row to add one. */
@Composable
internal fun CustomActionsSection(
    actions: List<CustomIntentAction>,
    onSave: (CustomIntentAction) -> Unit,
    onDelete: (String) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    // The action being edited by id, or NEW_ACTION for one being added; null while no dialog shows.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    SettingsSectionLabel(title = stringResource(R.string.settings_custom_actions))
    SettingsRowList(
        items = actions,
        key = { action -> action.id },
        onMove = { action, move -> onMove(action.id, move.by) },
        footer = { AddRow(label = stringResource(R.string.settings_custom_actions_add), onClick = { editing = NEW_ACTION }) },
    ) { action ->
        V2SettingsRow(
            title = action.label,
            subtitle = action.uriTemplate,
            trailing = V2SettingsTrailing.None,
            onClick = { editing = action.id },
            leading = { V2Icon(V2Glyphs.Bulb, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
            modifier = rowModifier,
            action = { Handle() },
        )
    }
    SettingsNote(text = stringResource(R.string.settings_custom_actions_note))

    // Keeps what was typed while the delete question stands in the edit dialog's place.
    val drafts = rememberSaveableStateHolder()
    val editingId = editing
    if (editingId != null) {
        val existing = actions.firstOrNull { action -> action.id == editingId }
        val close: () -> Unit = {
            drafts.removeState(editingId)
            confirmingDelete = false
            editing = null
        }
        if (confirmingDelete && existing != null) {
            ConfirmDeleteDialog(
                name = existing.label,
                onConfirm = {
                    onDelete(existing.id)
                    close()
                },
                onDismiss = { confirmingDelete = false },
            )
        } else {
            drafts.SaveableStateProvider(editingId) {
                CustomActionDialog(
                    action = existing,
                    onSave = { action ->
                        onSave(action)
                        close()
                    },
                    onDelete = existing?.let { { confirmingDelete = true } },
                    onDismiss = close,
                )
            }
        }
    }
}

private const val NEW_ACTION = "new"

/**
 * Adds or edits one custom action: a label, the intent action, the data address with `{query}`
 * where the query goes, and an optional package. Problems show under their field once the user
 * tries to save.
 */
@Composable
private fun CustomActionDialog(
    action: CustomIntentAction?,
    onSave: (CustomIntentAction) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var label by rememberSaveable { mutableStateOf(action?.label.orEmpty()) }
    var intentAction by rememberSaveable { mutableStateOf(action?.intentAction ?: DEFAULT_CUSTOM_INTENT_ACTION) }
    var address by rememberSaveable { mutableStateOf(action?.uriTemplate.orEmpty()) }
    var packageName by rememberSaveable { mutableStateOf(action?.packageName.orEmpty()) }
    var triedSave by rememberSaveable { mutableStateOf(false) }
    // Leaving to ask about a delete is not a dismissal: the draft stays for when the answer is no.
    var isDeleting by remember { mutableStateOf(false) }

    val draft = CustomIntentAction(
        id = action?.id ?: NEW_ACTION,
        label = label.trim(),
        intentAction = intentAction.trim(),
        uriTemplate = address.trim(),
        packageName = packageName.trim().ifEmpty { null },
    )
    val problems = customActionProblems(draft)
    fun errorFor(vararg kinds: CustomActionProblem): Boolean = triedSave && kinds.any { kind -> kind in problems }
    val labelError = stringResource(R.string.settings_custom_action_error_label).takeIf { errorFor(CustomActionProblem.BlankLabel) }
    val intentError = stringResource(R.string.settings_custom_action_error_intent).takeIf { errorFor(CustomActionProblem.InvalidIntentAction) }
    val addressError = when {
        errorFor(CustomActionProblem.MissingPlaceholder) -> stringResource(R.string.settings_custom_action_error_placeholder)
        errorFor(CustomActionProblem.InvalidUri) -> stringResource(R.string.settings_custom_action_error_address)
        else -> null
    }
    val packageError = stringResource(R.string.settings_custom_action_error_package).takeIf { errorFor(CustomActionProblem.InvalidPackage) }

    SettingsDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = stringResource(if (action == null) R.string.settings_custom_actions_add else R.string.settings_custom_actions_edit),
        confirmButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_web_engine_save),
                onClick = {
                    triedSave = true
                    if (problems.isEmpty()) {
                        val saved = draft.copy(id = action?.id ?: UUID.randomUUID().toString())
                        closeThen { onSave(saved) }
                    }
                },
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                if (onDelete != null) {
                    V2ActionButton(
                        label = stringResource(R.string.settings_web_engine_delete),
                        onClick = {
                            isDeleting = true
                            closeThen(onDelete)
                        },
                        style = V2ActionStyle.Secondary,
                        destructive = true,
                    )
                }
                CancelButton()
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
                V2TextField(
                    value = label,
                    onValueChange = { typed ->
                        label = typed
                        triedSave = false
                    },
                    modifier = Modifier.focusRequester(rememberFirstFieldFocus(isNew = action == null)),
                    label = stringResource(R.string.settings_custom_action_label),
                    placeholder = stringResource(R.string.settings_custom_action_label_hint),
                    supportingText = labelError,
                    isError = labelError != null,
                    onTile = true,
                )
                V2TextField(
                    value = address,
                    onValueChange = { typed ->
                        address = typed
                        triedSave = false
                    },
                    label = stringResource(R.string.settings_custom_action_address),
                    placeholder = stringResource(R.string.settings_custom_action_address_hint),
                    supportingText = addressError ?: stringResource(R.string.settings_custom_action_address_help),
                    isError = addressError != null,
                    onTile = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = intentAction,
                    onValueChange = { typed ->
                        intentAction = typed
                        triedSave = false
                    },
                    label = stringResource(R.string.settings_custom_action_intent),
                    supportingText = intentError,
                    isError = intentError != null,
                    onTile = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = packageName,
                    onValueChange = { typed ->
                        packageName = typed
                        triedSave = false
                    },
                    label = stringResource(R.string.settings_custom_action_package),
                    placeholder = stringResource(R.string.settings_custom_action_package_hint),
                    supportingText = packageError ?: stringResource(R.string.settings_custom_action_package_help),
                    isError = packageError != null,
                    onTile = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
    )
}
