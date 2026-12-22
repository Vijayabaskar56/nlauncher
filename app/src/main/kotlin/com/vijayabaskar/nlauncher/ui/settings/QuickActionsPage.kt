package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.engineTemplateForEditing
import com.vijayabaskar.nlauncher.commands.engineTemplateFrom
import com.vijayabaskar.nlauncher.commands.enginePrefixFrom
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
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.quickActionGlyph
import com.vijayabaskar.nlauncher.ui.quickActionLabel
import java.util.UUID

/** The Quick actions page from the stored settings, every change written straight back. */
@Composable
internal fun QuickActionsSettingsContent(
    settings: LauncherSettings,
    onSettingsChange: (transform: (LauncherSettings) -> LauncherSettings) -> Unit,
    searchApps: SearchAppChoices = SearchAppChoices.None,
) {
    QuickActionsPage(
        enabled = settings.isProviderEnabled(SearchProviderId.QuickActions),
        actions = settings.effectiveQuickActions(),
        engines = settings.webEngines,
        onEnabledChange = { on -> onSettingsChange { current -> current.withProviderEnabled(SearchProviderId.QuickActions, on) } },
        onActionEnabledChange = { kind, on -> onSettingsChange { current -> current.withQuickActionEnabled(kind, on) } },
        onActionMove = { kind, by -> onSettingsChange { current -> current.withQuickActionMoved(kind, by) } },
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
 * then the user's own web engines: add, edit, delete and reorder. Arrows move a row; TalkBack
 * offers the same moves as actions on the row.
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
            description = stringResource(R.string.settings_quick_actions_show_description),
            checked = enabled,
            onCheckedChange = onEnabledChange,
            leading = { SettingsRowIcon(SettingRow.QuickActions) },
        )
    }

    SettingsSectionLabel(title = stringResource(R.string.settings_quick_actions_actions))
    // Dimmed, not disabled, while the pills are off: the user can still arrange them for later.
    SettingsCard(modifier = Modifier.alpha(if (enabled) 1f else OFF_ALPHA)) {
        actions.forEachIndexed { index, entry ->
            if (index > 0) SettingsDivider()
            val label = stringResource(quickActionLabel(entry.kind))
            ReorderableRow(
                label = label,
                canMoveUp = index > 0,
                canMoveDown = index < actions.lastIndex,
                onMove = { by -> onActionMove(entry.kind, by) },
            ) { modifier ->
                V2SettingsRow(
                    title = label,
                    subtitle = stringResource(quickActionWhen(entry.kind)),
                    trailing = V2SettingsTrailing.Switch,
                    checked = entry.enabled,
                    onCheckedChange = { on -> onActionEnabledChange(entry.kind, on) },
                    leading = { V2Icon(quickActionGlyph(entry.kind), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    modifier = modifier,
                )
            }
        }
        SettingsNote(text = stringResource(R.string.settings_quick_actions_enter_note))
    }

    SettingsSectionLabel(title = stringResource(R.string.settings_web_engines))
    SettingsCard {
        engines.forEachIndexed { index, engine ->
            if (index > 0) SettingsDivider()
            ReorderableRow(
                label = engine.name,
                canMoveUp = index > 0,
                canMoveDown = index < engines.lastIndex,
                onMove = { by -> onEngineMove(engine.id, by) },
            ) { modifier ->
                V2SettingsRow(
                    title = engine.name,
                    subtitle = engineDetail(engine),
                    trailing = V2SettingsTrailing.Chevron,
                    onClick = { editing = engine.id },
                    leading = { V2Icon(V2Glyphs.Globe, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    modifier = modifier,
                )
            }
        }
        if (engines.isNotEmpty()) SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_web_engine_add),
            onClick = { editing = NEW_ENGINE },
            showChevron = false,
            leading = { V2Icon(V2Glyphs.Plus, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
        SettingsNote(text = stringResource(R.string.settings_web_engines_note))
    }

    val editingId = editing
    if (editingId != null) {
        val existing = engines.firstOrNull { engine -> engine.id == editingId }
        if (confirmingDelete && existing != null) {
            ConfirmDeleteDialog(
                name = existing.name,
                onConfirm = {
                    onEngineDelete(existing.id)
                    confirmingDelete = false
                    editing = null
                },
                onDismiss = { confirmingDelete = false },
            )
        } else {
            WebEngineDialog(
                engine = existing,
                otherPrefixes = engines.filter { engine -> engine.id != editingId }.map { engine -> engine.prefix }.filter(String::isNotBlank).toSet(),
                onSave = { engine ->
                    onEngineSave(engine)
                    editing = null
                },
                onDelete = existing?.let { { confirmingDelete = true } },
                onDismiss = { editing = null },
            )
        }
    }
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

/** Rows the user can arrange dim this much while the whole feature is off. */
private const val OFF_ALPHA = 0.5f

private val ArrowColumnWidth = 48.dp
private val ArrowHeight = 26.dp
private val ArrowGlyph = 16.dp

/**
 * A settings row with up and down arrows at its end. The arrows are for the eye and the finger;
 * TalkBack reads them as actions on the row, so moving a row is one gesture away and adds no stops.
 */
@Composable
internal fun ReorderableRow(
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    row: @Composable (Modifier) -> Unit,
) {
    val moveUp = stringResource(R.string.settings_quick_actions_move_up, label)
    val moveDown = stringResource(R.string.settings_quick_actions_move_down, label)
    // On the row's own node, which holds its switch or click, so TalkBack offers the moves there.
    val moves = Modifier.semantics {
        customActions = listOfNotNull(
            CustomAccessibilityAction(moveUp) { onMove(-1); true }.takeIf { canMoveUp },
            CustomAccessibilityAction(moveDown) { onMove(1); true }.takeIf { canMoveDown },
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) { row(Modifier.fillMaxWidth().then(moves)) }
        Column(modifier = Modifier.width(ArrowColumnWidth).clearAndSetSemantics {}) {
            MoveArrow(up = true, enabled = canMoveUp, onClick = { onMove(-1) })
            MoveArrow(up = false, enabled = canMoveDown, onClick = { onMove(1) })
        }
    }
}

@Composable
private fun MoveArrow(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ArrowHeight)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(
            vector = V2Glyphs.ChevronRight,
            size = ArrowGlyph,
            tint = if (enabled) colors.text2 else colors.text3.copy(alpha = DISABLED_ARROW_ALPHA),
            modifier = Modifier.rotate(if (up) -90f else 90f),
        )
    }
}

private const val DISABLED_ARROW_ALPHA = 0.4f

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
        onDismissRequest = onDismiss,
        title = stringResource(if (engine == null) R.string.settings_web_engine_add else R.string.settings_web_engine_edit),
        confirmButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_web_engine_save),
                onClick = {
                    triedSave = true
                    if (valid && template != null && storedPrefix != null) {
                        onSave(
                            WebEngine(
                                id = engine?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                urlTemplate = template,
                                prefix = storedPrefix,
                                enabled = engine?.enabled ?: true,
                            ),
                        )
                    }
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
                V2ActionButton(
                    label = stringResource(R.string.settings_cancel),
                    onClick = onDismiss,
                    style = V2ActionStyle.Secondary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
                V2TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.settings_web_engine_name),
                    placeholder = stringResource(R.string.settings_web_engine_name_hint),
                    supportingText = nameError.takeIf { triedSave },
                    isError = triedSave && nameError != null,
                )
                V2TextField(
                    value = address,
                    onValueChange = { address = it },
                    label = stringResource(R.string.settings_web_engine_address),
                    placeholder = stringResource(R.string.settings_web_engine_address_hint),
                    supportingText = if (triedSave && addressError != null) addressError else stringResource(R.string.settings_web_engine_address_help),
                    isError = triedSave && addressError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                V2TextField(
                    value = prefix,
                    onValueChange = { prefix = it },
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
}
