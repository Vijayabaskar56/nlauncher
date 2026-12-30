package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.engineTemplateForEditing
import com.vijayabaskar.nlauncher.commands.engineTemplateFrom
import com.vijayabaskar.nlauncher.commands.enginePrefixFrom
import com.vijayabaskar.nlauncher.plugins.SiblingApps
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.QuickActionEntry
import com.vijayabaskar.nlauncher.settings.WebEngine
import com.vijayabaskar.nlauncher.settings.withCustomActionMoved
import com.vijayabaskar.nlauncher.settings.withCustomActionSaved
import com.vijayabaskar.nlauncher.settings.withQuickActionEnabled
import com.vijayabaskar.nlauncher.settings.withQuickActionMoved
import com.vijayabaskar.nlauncher.settings.withWebEngineMoved
import com.vijayabaskar.nlauncher.settings.withWebEngineSaved
import com.vijayabaskar.nlauncher.settings.withSearchAppAdded
import com.vijayabaskar.nlauncher.settings.withSearchAppMoved
import com.vijayabaskar.nlauncher.settings.withoutCustomAction
import com.vijayabaskar.nlauncher.settings.withoutSearchApp
import com.vijayabaskar.nlauncher.settings.withoutWebEngine
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.quickActionGlyph
import com.vijayabaskar.nlauncher.ui.quickActionLabel
import java.util.UUID

/**
 * The Quick actions page from the stored settings, every change written straight back.
 * [onMessage] shows what a removal did, with its Undo.
 */
@Composable
internal fun QuickActionsSettingsContent(
    settings: LauncherSettings,
    onSettingsChange: (transform: (LauncherSettings) -> LauncherSettings) -> Unit,
    searchApps: SearchAppChoices = SearchAppChoices.None,
    onMessage: PostMessage = { _, _ -> },
) {
    val context = LocalContext.current
    val siblings by remember(context) { SiblingApps.getInstance(context) }.installed.collectAsState()
    val hidden = if (siblings.hasNotes) emptySet() else setOf(QuickActionKind.NewNote)
    QuickActionsPage(
        enabled = settings.isProviderEnabled(SearchProviderId.QuickActions),
        actions = settings.effectiveQuickActions().filterNot { entry -> entry.kind in hidden },
        engines = settings.webEngines,
        onEnabledChange = { on -> onSettingsChange { current -> current.withProviderEnabled(SearchProviderId.QuickActions, on) } },
        onActionEnabledChange = { kind, on -> onSettingsChange { current -> current.withQuickActionEnabled(kind, on) } },
        onActionMove = { kind, by -> onSettingsChange { current -> current.withQuickActionMoved(kind, by, hidden) } },
        onEngineSave = { engine -> onSettingsChange { current -> current.withWebEngineSaved(engine) } },
        onEngineDelete = { id -> onSettingsChange { current -> current.withoutWebEngine(id) } },
        onEngineMove = { id, by -> onSettingsChange { current -> current.withWebEngineMoved(id, by) } },
    )
    SearchAppsSection(
        packages = settings.searchInApps,
        choices = searchApps,
        onAdd = { packageName -> onSettingsChange { current -> current.withSearchAppAdded(packageName) } },
        onRemove = { packageName -> onSettingsChange { current -> current.withoutSearchApp(packageName) } },
        onMove = { packageName, by -> onSettingsChange { current -> current.withSearchAppMoved(packageName, by) } },
        onRestore = { packageName, at -> onSettingsChange { current -> current.withSearchAppRestored(packageName, at) } },
        onMessage = onMessage,
    )
    CustomActionsSection(
        actions = settings.customIntentActions,
        onSave = { action -> onSettingsChange { current -> current.withCustomActionSaved(action) } },
        onDelete = { id -> onSettingsChange { current -> current.withoutCustomAction(id) } },
        onMove = { id, by -> onSettingsChange { current -> current.withCustomActionMoved(id, by) } },
    )
}

/**
 * Which quick actions Search offers and in what order, with a switch for the whole row of pills,
 * then the user's own web engines: add, edit, delete and reorder.
 */
@Composable
internal fun QuickActionsPage(
    enabled: Boolean,
    actions: List<QuickActionEntry>,
    engines: List<WebEngine>,
    onEnabledChange: (Boolean) -> Unit,
    onActionEnabledChange: (QuickActionKind, Boolean) -> Unit,
    onActionMove: (QuickActionKind, Int) -> Unit,
    onEngineSave: (WebEngine) -> Unit,
    onEngineDelete: (String) -> Unit,
    onEngineMove: (String, Int) -> Unit,
) {
    // The engine being edited by id, or NEW_ENGINE for one being added; null while no dialog shows.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    SettingsCard {
        SwitchRow(
            label = stringResource(R.string.settings_quick_actions_show),
            about = RowAbout.QuickActionsShown,
            description = stringResource(R.string.settings_quick_actions_show_description),
            checked = enabled,
            onCheckedChange = onEnabledChange,
            leading = { SettingsRowIcon(SettingRow.QuickActions) },
        )
    }

    SettingsSectionLabel(title = stringResource(R.string.settings_quick_actions_actions))
    SettingsRowList(
        items = actions,
        key = { entry -> entry.kind },
        onMove = { entry, move -> onActionMove(entry.kind, move.by) },
    ) { entry ->
        SettingsRow(
            title = stringResource(quickActionLabel(entry.kind)),
            about = RowAbout.of(entry.kind),
            subtitle = stringResource(quickActionWhen(entry.kind)),
            trailing = V2SettingsTrailing.Switch,
            checked = entry.enabled,
            onCheckedChange = { on -> onActionEnabledChange(entry.kind, on) },
            leading = { V2Icon(quickActionGlyph(entry.kind), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
            waiting = !enabled,
            moves = moves,
            action = { Handle() },
        )
    }
    SettingsNote(text = stringResource(R.string.settings_quick_actions_enter_note))

    SettingsSectionLabel(title = stringResource(R.string.settings_web_engines))
    SettingsRowList(
        items = engines,
        key = { engine -> engine.id },
        onMove = { engine, move -> onEngineMove(engine.id, move.by) },
        footer = {
            AddRow(
                label = stringResource(R.string.settings_web_engine_add),
                about = RowAbout.AddWebEngine,
                onClick = { editing = NEW_ENGINE },
            )
        },
    ) { engine ->
        SettingsRow(
            title = engine.name,
            about = RowAbout.WebEngine,
            subtitle = engineDetail(engine),
            trailing = V2SettingsTrailing.None,
            onClick = { editing = engine.id },
            leading = { V2Icon(V2Glyphs.Globe, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
            moves = moves,
            action = { Handle() },
        )
    }
    SettingsNote(text = stringResource(R.string.settings_web_engines_note))

    // Keeps what was typed while the delete question stands in the edit dialog's place.
    val drafts = rememberSaveableStateHolder()
    val editingId = editing
    if (editingId != null) {
        val existing = engines.firstOrNull { engine -> engine.id == editingId }
        val close: () -> Unit = {
            drafts.removeState(editingId)
            confirmingDelete = false
            editing = null
        }
        if (confirmingDelete && existing != null) {
            ConfirmDeleteDialog(
                name = existing.name,
                onConfirm = {
                    onEngineDelete(existing.id)
                    close()
                },
                onDismiss = { confirmingDelete = false },
            )
        } else {
            drafts.SaveableStateProvider(editingId) {
                WebEngineDialog(
                    engine = existing,
                    otherPrefixes = engines.filter { engine -> engine.id != editingId }.map { engine -> engine.prefix }.filter(String::isNotBlank).toSet(),
                    onSave = { engine ->
                        onEngineSave(engine)
                        close()
                    },
                    onDelete = existing?.let { { confirmingDelete = true } },
                    onDismiss = close,
                )
            }
        }
    }
}

/** The row under a list that adds to it. */
@Composable
internal fun AddRow(label: String, about: RowAbout, onClick: () -> Unit) {
    NavigationRow(
        label = label,
        about = about,
        onClick = onClick,
        showChevron = false,
        leading = { V2Icon(V2Glyphs.Plus, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
    )
}

/** Asks before deleting an engine or a custom action called [name]; it was typed in, so it cannot be picked again. */
@Composable
internal fun ConfirmDeleteDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.settings_quick_actions_delete_title, name),
        message = stringResource(R.string.settings_quick_actions_delete_message),
        confirmLabel = stringResource(R.string.settings_delete_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

private const val NEW_ENGINE = "new"

/**
 * Focus for a dialog's first field, taken as it opens when the thing [isNew] and there is nothing
 * to do but type. Editing leaves the keyboard down, so every field and Delete stay in view.
 */
@Composable
internal fun rememberFirstFieldFocus(isNew: Boolean): FocusRequester {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { if (isNew) focus.requestFocus() }
    return focus
}

@Composable
private fun engineDetail(engine: WebEngine): String {
    val prefix = engine.prefix.ifBlank { stringResource(R.string.settings_web_engine_no_prefix) }
    val host = engine.urlTemplate.substringAfter("://").substringBefore('/').removePrefix("www.")
    return stringResource(R.string.settings_web_engine_detail, prefix, host)
}

/**
 * Adds or edits one engine: a name, the search address with `%s` where the terms go, and an
 * optional one-word prefix. Problems show under their field once the user tries to save.
 */
@Composable
private fun WebEngineDialog(
    engine: WebEngine?,
    otherPrefixes: Set<String>,
    onSave: (WebEngine) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(engine?.name.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(engine?.urlTemplate?.let(::engineTemplateForEditing).orEmpty()) }
    var prefix by rememberSaveable { mutableStateOf(engine?.prefix.orEmpty()) }
    var triedSave by rememberSaveable { mutableStateOf(false) }
    // Leaving to ask about a delete is not a dismissal: the draft stays for when the answer is no.
    val answer = rememberDialogAnswer(onDismiss)

    val template = engineTemplateFrom(address)
    val storedPrefix = enginePrefixFrom(prefix)
    val nameError = if (name.isBlank()) stringResource(R.string.settings_web_engine_error_name) else null
    val addressError = if (template == null) stringResource(R.string.settings_web_engine_error_address) else null
    val prefixError = when {
        storedPrefix == null -> stringResource(R.string.settings_web_engine_error_prefix)
        storedPrefix.isNotEmpty() && storedPrefix in otherPrefixes -> stringResource(R.string.settings_web_engine_error_prefix_taken)
        else -> null
    }
    val valid = nameError == null && addressError == null && prefixError == null

    SettingsDialog(
        onDismissRequest = answer::leave,
        title = stringResource(if (engine == null) R.string.settings_web_engine_add else R.string.settings_web_engine_edit),
        confirmButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_web_engine_save),
                onClick = {
                    triedSave = true
                    if (valid && template != null && storedPrefix != null) {
                        val saved = WebEngine(
                            id = engine?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            urlTemplate = template,
                            prefix = storedPrefix,
                            enabled = engine?.enabled ?: true,
                        )
                        closeThen { answer.give { onSave(saved) } }
                    }
                },
            )
        },
        dismissButton = {
            if (onDelete != null) {
                V2ActionButton(
                    label = stringResource(R.string.settings_web_engine_delete),
                    onClick = { closeThen { answer.give(onDelete) } },
                    style = V2ActionStyle.Secondary,
                    destructive = true,
                )
            }
            CancelButton()
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
                V2TextField(
                    value = name,
                    onValueChange = { typed ->
                        name = typed
                        triedSave = false
                    },
                    modifier = Modifier.focusRequester(rememberFirstFieldFocus(isNew = engine == null)),
                    label = stringResource(R.string.settings_web_engine_name),
                    placeholder = stringResource(R.string.settings_web_engine_name_hint),
                    supportingText = nameError.takeIf { triedSave },
                    isError = triedSave && nameError != null,
                )
                V2TextField(
                    value = address,
                    onValueChange = { typed ->
                        address = typed
                        triedSave = false
                    },
                    label = stringResource(R.string.settings_web_engine_address),
                    placeholder = stringResource(R.string.settings_web_engine_address_hint),
                    supportingText = if (triedSave && addressError != null) addressError else stringResource(R.string.settings_web_engine_address_help),
                    isError = triedSave && addressError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = prefix,
                    onValueChange = { typed ->
                        prefix = typed
                        triedSave = false
                    },
                    label = stringResource(R.string.settings_web_engine_prefix),
                    placeholder = stringResource(R.string.settings_web_engine_prefix_hint),
                    supportingText = prefixError.takeIf { triedSave },
                    isError = triedSave && prefixError != null,
                )
            }
        },
    )
}

private fun quickActionWhen(kind: QuickActionKind): Int = when (kind) {
    QuickActionKind.OpenLink -> R.string.quick_action_when_open_link
    QuickActionKind.Call -> R.string.quick_action_when_call
    QuickActionKind.Message -> R.string.quick_action_when_message
    QuickActionKind.Email -> R.string.quick_action_when_email
    QuickActionKind.AddContact -> R.string.quick_action_when_add_contact
    QuickActionKind.SetAlarm -> R.string.quick_action_when_set_alarm
    QuickActionKind.StartTimer -> R.string.quick_action_when_start_timer
    QuickActionKind.ScheduleEvent -> R.string.quick_action_when_schedule_event
    QuickActionKind.SearchWeb -> R.string.quick_action_when_search_web
    QuickActionKind.ShowOnMap -> R.string.quick_action_when_show_on_map
    QuickActionKind.Share -> R.string.quick_action_when_share
    QuickActionKind.SearchInApp -> R.string.quick_action_when_search_in_app
    QuickActionKind.CustomIntent -> R.string.quick_action_when_custom_intent
    QuickActionKind.NewNote -> R.string.quick_action_when_share
}
