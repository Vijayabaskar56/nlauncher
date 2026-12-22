package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.CustomActionProblem
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.DEFAULT_CUSTOM_INTENT_ACTION
import com.vijayabaskar.nlauncher.commands.customActionProblems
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

/** The apps a query searches inside, in their order, with a row to add one. None are added until the user picks them. */
@Composable
internal fun SearchAppsSection(
    packages: List<String>,
    choices: SearchAppChoices,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }

    SettingsSectionLabel(title = stringResource(R.string.settings_search_apps))
    SettingsCard {
        packages.forEachIndexed { index, packageName ->
            if (index > 0) SettingsDivider()
            val app = choices.appFor(packageName)
            val label = app?.label ?: packageName
            ReorderableRow(
                label = label,
                canMoveUp = index > 0,
                canMoveDown = index < packages.lastIndex,
                onMove = { by -> onMove(packageName, by) },
            ) { modifier ->
                V2SettingsRow(
                    title = label,
                    trailing = V2SettingsTrailing.None,
                    onClick = { removing = packageName },
                    leading = { AppIcon(app, choices) },
                    modifier = modifier,
                )
            }
        }
        if (packages.isNotEmpty()) SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_search_apps_add),
            onClick = { picking = true },
            showChevron = false,
            leading = { V2Icon(V2Glyphs.Plus, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
        SettingsNote(text = stringResource(R.string.settings_search_apps_note))
    }

    if (picking) {
        SearchAppPicker(
            added = packages.toSet(),
            choices = choices,
            onPick = { packageName ->
                onAdd(packageName)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
    val removingPackage = removing
    if (removingPackage != null) {
        val label = choices.appFor(removingPackage)?.label ?: removingPackage
        ConfirmDialog(
            title = stringResource(R.string.settings_search_apps_remove, label),
            message = stringResource(R.string.settings_search_apps_remove_body),
            confirmLabel = stringResource(R.string.settings_search_apps_remove_confirm),
            onConfirm = {
                onRemove(removingPackage)
                removing = null
            },
            onDismiss = { removing = null },
            destructive = true,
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
        size = V2Spacing.pageGlyph,
        load = { sizePx -> choices.loadIcon(app, sizePx) },
        cached = { sizePx -> choices.cachedIcon(app, sizePx) },
    )
}

/** The searchable apps not yet added; a tap adds one. The list is read when the dialog opens. */
@Composable
private fun SearchAppPicker(
    added: Set<String>,
    choices: SearchAppChoices,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var searchable by remember { mutableStateOf<List<InstalledApp>?>(null) }
    LaunchedEffect(choices) { searchable = choices.loadSearchable() }
    val offered = searchable?.filter { app -> app.component.packageName !in added }

    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_search_apps_picker_title),
        dismissButton = {
            V2ActionButton(label = stringResource(R.string.settings_cancel), onClick = onDismiss, style = V2ActionStyle.Secondary)
        },
        text = {
            when {
                offered == null -> SettingsNote(text = stringResource(R.string.settings_search_apps_picker_loading))
                offered.isEmpty() -> SettingsNote(text = stringResource(R.string.settings_search_apps_picker_empty))
                else -> Column(modifier = Modifier.heightIn(max = PickerMaxHeight).verticalScroll(rememberScrollState())) {
                    offered.forEach { app ->
                        V2SettingsRow(
                            title = app.label,
                            trailing = V2SettingsTrailing.None,
                            onClick = { onPick(app.component.packageName) },
                            leading = { AppIcon(app, choices) },
                        )
                    }
                }
            }
        },
    )
}

private val PickerMaxHeight = 420.dp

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
    SettingsCard {
        actions.forEachIndexed { index, action ->
            if (index > 0) SettingsDivider()
            ReorderableRow(
                label = action.label,
                canMoveUp = index > 0,
                canMoveDown = index < actions.lastIndex,
                onMove = { by -> onMove(action.id, by) },
            ) { modifier ->
                V2SettingsRow(
                    title = action.label,
                    subtitle = action.uriTemplate,
                    trailing = V2SettingsTrailing.Chevron,
                    onClick = { editing = action.id },
                    leading = { V2Icon(V2Glyphs.Bulb, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    modifier = modifier,
                )
            }
        }
        if (actions.isNotEmpty()) SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_custom_actions_add),
            onClick = { editing = NEW_ACTION },
            showChevron = false,
            leading = { V2Icon(V2Glyphs.Plus, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
        SettingsNote(text = stringResource(R.string.settings_custom_actions_note))
    }

    val editingId = editing
    if (editingId != null) {
        val existing = actions.firstOrNull { action -> action.id == editingId }
        if (confirmingDelete && existing != null) {
            ConfirmDeleteDialog(
                name = existing.label,
                onConfirm = {
                    onDelete(existing.id)
                    confirmingDelete = false
                    editing = null
                },
                onDismiss = { confirmingDelete = false },
            )
        } else {
            CustomActionDialog(
                action = existing,
                onSave = { action ->
                    onSave(action)
                    editing = null
                },
                onDelete = existing?.let { { confirmingDelete = true } },
                onDismiss = { editing = null },
            )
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
        onDismissRequest = onDismiss,
        title = stringResource(if (action == null) R.string.settings_custom_actions_add else R.string.settings_custom_actions_edit),
        confirmButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_web_engine_save),
                onClick = {
                    triedSave = true
                    if (problems.isEmpty()) onSave(draft.copy(id = action?.id ?: UUID.randomUUID().toString()))
                },
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                if (onDelete != null) {
                    V2ActionButton(
                        label = stringResource(R.string.settings_web_engine_delete),
                        onClick = onDelete,
                        style = V2ActionStyle.Secondary,
                        destructive = true,
                    )
                }
                V2ActionButton(label = stringResource(R.string.settings_cancel), onClick = onDismiss, style = V2ActionStyle.Secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
                V2TextField(
                    value = label,
                    onValueChange = { label = it },
                    label = stringResource(R.string.settings_custom_action_label),
                    placeholder = stringResource(R.string.settings_custom_action_label_hint),
                    supportingText = labelError,
                    isError = labelError != null,
                )
                V2TextField(
                    value = address,
                    onValueChange = { address = it },
                    label = stringResource(R.string.settings_custom_action_address),
                    placeholder = stringResource(R.string.settings_custom_action_address_hint),
                    supportingText = addressError ?: stringResource(R.string.settings_custom_action_address_help),
                    isError = addressError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = intentAction,
                    onValueChange = { intentAction = it },
                    label = stringResource(R.string.settings_custom_action_intent),
                    supportingText = intentError,
                    isError = intentError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = stringResource(R.string.settings_custom_action_package),
                    placeholder = stringResource(R.string.settings_custom_action_package_hint),
                    supportingText = packageError ?: stringResource(R.string.settings_custom_action_package_help),
                    isError = packageError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
    )
}
