package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.ui.SettingRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.ui.FilterGlyphs
import com.vijayabaskar.nlauncher.ui.filterLabel
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.defaultSearchEngines
import com.vijayabaskar.nlauncher.plugins.SiblingApps
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.providerState
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.ui.commandSourceIds
import com.vijayabaskar.nlauncher.ui.providerRegistry
import com.vijayabaskar.nlauncher.ui.rememberAccessRequester
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.accessTitle
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/**
 * The engine an unprefixed web search uses, how the app list is ordered and how usage is learned,
 * then a card per kind of source: a switch per registered provider with what it still needs, and
 * for online ones the online-results switch that gates them all.
 */
@Composable
internal fun SearchSection(
    searchEngine: SearchEngine,
    appListOrder: AppListOrder,
    learnFromUsage: Boolean,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onAppListOrderChange: (AppListOrder) -> Unit,
    onLearnFromUsageChange: (Boolean) -> Unit,
    onClearUsageHistory: () -> Unit,
    showTitle: Boolean = true,
    allAppsLayout: AllAppsLayout = AllAppsLayout.List,
    onAllAppsLayoutChange: (AllAppsLayout) -> Unit = {},
    /** Each registered provider and where it stands, in the order to list them. */
    providers: List<Pair<SearchProviderId, ProviderState>> = emptyList(),
    onlineResults: Boolean = false,
    onProviderEnabledChange: (SearchProviderId, Boolean) -> Unit = { _, _ -> },
    onOnlineResultsChange: (Boolean) -> Unit = {},
    onAllowAccess: (RequiredAccess) -> Unit = {},
    /** The user's own wiki for Wikipedia search; blank for their language's Wikipedia. */
    wikipediaUrl: String = "",
    onWikipediaUrlChange: (String) -> Unit = {},
    /** Opens the Quick actions page; null leaves its row out. */
    onOpenQuickActions: (() -> Unit)? = null,
    /** Whether Search shows its one row asking for access; null leaves the switch out. */
    accessRowShown: Boolean? = null,
    onAccessRowShownChange: (Boolean) -> Unit = {},
    gridColumns: Int = LauncherSettings.DEFAULT_APP_GRID_COLUMNS,
    onGridColumnsChange: (Int) -> Unit = {},
    /** `ResultFilter.token`s the default filters leave out; null leaves the card out. */
    filtersOff: Set<String>? = null,
    onFiltersOffChange: (Set<String>) -> Unit = {},
    /** Whether the default filters offer Notes: only while its app is installed. */
    hasNotes: Boolean = false,
    /** Whether the keyboard comes up as Search opens; null leaves the switch out. */
    opensKeyboard: Boolean? = null,
    onOpensKeyboardChange: (Boolean) -> Unit = {},
    /** How to add the Search tile, above the last card; null leaves it out. */
    searchTile: (@Composable () -> Unit)? = null,
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    var isConfirmingClear by rememberSaveable { mutableStateOf(false) }
    val colors = LauncherTheme.colors

    SettingsSection(title = stringResource(R.string.settings_section_search), showTitle = showTitle) {
        NavigationRow(
            label = stringResource(R.string.settings_search_engine),
            about = RowAbout.SearchEngine,
            description = searchEngine.displayName,
            onClick = { isChoosing = true },
            // It opens a sheet, not a page.
            showChevron = false,
            leading = { SettingsRowIcon(SettingRow.SearchEngine) },
        )
        if (onOpenQuickActions != null) {
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_quick_actions_title),
                about = RowAbout.QuickActions,
                description = stringResource(R.string.settings_quick_actions_summary),
                onClick = onOpenQuickActions,
                leading = { SettingsRowIcon(SettingRow.QuickActions) },
            )
        }
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_app_order),
            about = RowAbout.AppOrder,
            options = AppListOrder.entries,
            selected = appListOrder,
            optionLabel = { order -> appListOrderLabel(order) },
            onSelect = onAppListOrderChange,
            leading = { SettingsRowIcon(SettingRow.AppOrder) },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_all_apps_layout),
            about = RowAbout.AllAppsLayout,
            options = AllAppsLayout.entries,
            selected = allAppsLayout,
            optionLabel = { layout -> allAppsLayoutLabel(layout) },
            onSelect = onAllAppsLayoutChange,
            leading = { SettingsRowIcon(SettingRow.AllAppsLayout) },
        )
        DependentRows(visible = allAppsLayout == AllAppsLayout.Grid) {
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_app_grid_columns),
                about = RowAbout.AppGridColumns,
                options = GridColumnChoices,
                selected = gridColumns,
                optionLabel = { columns -> columns.toString() },
                onSelect = onGridColumnsChange,
                // No glyph of its own: it belongs to the layout row above, and lines up under its label.
                leading = { Spacer(Modifier.size(V2Spacing.pageGlyph)) },
            )
        }
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_learn_usage),
            about = RowAbout.LearnFromUsage,
            description = stringResource(R.string.settings_learn_usage_description),
            checked = learnFromUsage,
            onCheckedChange = onLearnFromUsageChange,
            leading = { SettingsRowIcon(SettingRow.LearnFromUsage) },
        )
        if (opensKeyboard != null) {
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_search_opens_keyboard),
                about = RowAbout.SearchKeyboard,
                description = stringResource(R.string.settings_search_opens_keyboard_description),
                checked = opensKeyboard,
                onCheckedChange = onOpensKeyboardChange,
                leading = { SettingsRowIcon(SettingRow.SearchKeyboard) },
            )
        }
    }

    if (filtersOff != null) DefaultFiltersCard(filtersOff, hasNotes, onFiltersOffChange)

    val (online, local) = providers.partition { (id, _) -> id.online }
    if (local.isNotEmpty()) {
        SettingsSectionLabel(title = stringResource(R.string.settings_search_sources))
        SettingsCard {
            local.forEachIndexed { index, (id, state) ->
                if (index > 0) SettingsDivider()
                ProviderRow(id = id, state = state, onEnabledChange = onProviderEnabledChange, onAllowAccess = onAllowAccess)
            }
            if (accessRowShown != null) {
                SettingsDivider()
                SwitchRow(
                    label = stringResource(R.string.settings_search_access_row),
                    about = RowAbout.SearchAccessRow,
                    description = stringResource(R.string.settings_search_access_row_description),
                    checked = accessRowShown,
                    onCheckedChange = onAccessRowShownChange,
                    leading = { SettingsRowIcon(SettingRow.SearchAccessRow) },
                )
            }
        }
    }
    if (online.isNotEmpty()) {
        SettingsSectionLabel(title = stringResource(R.string.settings_search_online))
        SettingsCard {
            SwitchRow(
                label = stringResource(R.string.settings_online_results),
                about = RowAbout.OnlineResults,
                description = stringResource(R.string.settings_online_results_description),
                checked = onlineResults,
                onCheckedChange = onOnlineResultsChange,
                leading = { SettingsRowIcon(SettingRow.OnlineResults) },
            )
            online.forEach { (id, state) ->
                SettingsDivider()
                ProviderRow(id = id, state = state, onEnabledChange = onProviderEnabledChange, onAllowAccess = onAllowAccess)
                if (id == SearchProviderId.Wikipedia) {
                    SettingsDivider()
                    WikiAddressRow(url = wikipediaUrl, waiting = state != ProviderState.Ready, onChange = onWikipediaUrlChange)
                }
            }
        }
    }
    searchTile?.invoke()
    // Last and alone: it destroys something, so it does not sit among the switches.
    SettingsCardGap()
    SettingsCard {
        NavigationRow(
            label = stringResource(R.string.settings_clear_usage),
            about = RowAbout.ClearUsage,
            onClick = { isConfirmingClear = true },
            showChevron = false,
            labelColor = colors.accent,
            leading = { SettingsRowIcon(SettingRow.ClearUsage, colors.accent) },
        )
    }

    if (isChoosing) {
        SettingsPickerSheet(
            title = stringResource(R.string.settings_search_engine),
            choices = defaultSearchEngines.map { engine ->
                SettingsChoice(
                    title = engine.displayName,
                    selected = engine == searchEngine,
                    onPick = { onSearchEngineChange(engine) },
                )
            },
            onDismiss = { isChoosing = false },
        )
    }

    if (isConfirmingClear) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_usage_title),
            message = stringResource(R.string.settings_clear_usage_message),
            confirmLabel = stringResource(R.string.settings_clear_usage_confirm),
            destructive = true,
            onConfirm = {
                isConfirmingClear = false
                onClearUsageHistory()
            },
            onDismiss = { isConfirmingClear = false },
        )
    }
}

/**
 * The Search page's content from the stored settings: [SearchSection] with a row for each
 * registered provider, its permission state read live, and Allow wired to the system dialog.
 */
@Composable
internal fun SearchSettingsContent(
    settings: LauncherSettings,
    onSettingsChange: (transform: (LauncherSettings) -> LauncherSettings) -> Unit,
    onClearUsageHistory: () -> Unit,
    onOpenQuickActions: (() -> Unit)? = null,
    searchTile: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val permissions = remember(context) { Permissions.getInstance(context) }
    val granted by permissions.granted.collectAsStateWithLifecycle()
    val requestAccess = rememberAccessRequester()
    val siblings by remember(context) { SiblingApps.getInstance(context) }.installed.collectAsStateWithLifecycle()
    val offered = (providerRegistry.map { registration -> registration.id } + commandSourceIds)
        .filter { id -> id != SearchProviderId.Notes || siblings.hasNotes }
    val providers = offered.map { id ->
        id to providerState(id, settings.isProviderEnabled(id), settings.onlineResults, granted)
    }
    SearchSection(
        searchEngine = settings.searchEngine,
        appListOrder = settings.appListOrder,
        learnFromUsage = settings.learnFromUsage,
        onSearchEngineChange = { engine -> onSettingsChange { current -> current.copy(searchEngine = engine) } },
        onAppListOrderChange = { order -> onSettingsChange { current -> current.copy(appListOrder = order) } },
        onLearnFromUsageChange = { learn -> onSettingsChange { current -> current.copy(learnFromUsage = learn) } },
        onClearUsageHistory = onClearUsageHistory,
        showTitle = false,
        allAppsLayout = settings.allAppsLayout,
        onAllAppsLayoutChange = { layout -> onSettingsChange { current -> current.copy(allAppsLayout = layout) } },
        providers = providers,
        onlineResults = settings.onlineResults,
        onProviderEnabledChange = { id, enabled -> onSettingsChange { current -> current.withProviderEnabled(id, enabled) } },
        onOnlineResultsChange = { online -> onSettingsChange { current -> current.copy(onlineResults = online) } },
        onAllowAccess = requestAccess,
        wikipediaUrl = settings.wikipediaUrl,
        onWikipediaUrlChange = { url -> onSettingsChange { current -> current.copy(wikipediaUrl = url) } },
        onOpenQuickActions = onOpenQuickActions,
        accessRowShown = settings.searchAccessRow,
        onAccessRowShownChange = { shown -> onSettingsChange { current -> current.copy(searchAccessRow = shown) } },
        gridColumns = settings.appGridColumns,
        onGridColumnsChange = { columns -> onSettingsChange { current -> current.copy(appGridColumns = columns) } },
        filtersOff = settings.searchFiltersOff,
        onFiltersOffChange = { off -> onSettingsChange { current -> current.copy(searchFiltersOff = off) } },
        hasNotes = siblings.hasNotes,
        opensKeyboard = settings.searchOpensKeyboard,
        onOpensKeyboardChange = { opens -> onSettingsChange { current -> current.copy(searchOpensKeyboard = opens) } },
        searchTile = searchTile,
    )
}

private val GridColumnChoices = (LauncherSettings.MIN_APP_GRID_COLUMNS..LauncherSettings.MAX_APP_GRID_COLUMNS).toList()

/**
 * Settings → Search → Default filters: a chip per kind, filled while Search shows it when it
 * opens. Turning off the last kind is refused and says why, since Search would show nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultFiltersCard(filtersOff: Set<String>, hasNotes: Boolean, onChange: (Set<String>) -> Unit) {
    val filters = SearchFilters.fromDefaults(filtersOff, hasNotes)
    val shown = filters.defaults
    val total = filters.kinds.size
    val messages = LocalSettingsMessages.current
    val haptic = LocalHapticFeedback.current
    val lastKind = stringResource(R.string.settings_default_filters_last)
    val title = stringResource(R.string.settings_default_filters)
    val hold = rememberRowHold(title, RowAbout.DefaultFilters, textStart = V2Spacing.pageRowPadding)
    SettingsSectionLabel(title = title, modifier = Modifier.rowActions(hold))
    SettingsCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heldOverControls(hold)
                .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageRowVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
        ) {
            Text(
                text = if (shown.size == total) {
                    stringResource(R.string.settings_default_filters_all)
                } else {
                    stringResource(R.string.settings_default_filters_some, shown.size, total)
                },
                style = LauncherTheme.typography.title,
                color = LauncherTheme.colors.text,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                filters.kinds.forEach { filter ->
                    val on = filter in shown
                    V2Chip(
                        label = stringResource(filterLabel(filter)),
                        selected = on,
                        leading = { V2Icon(FilterGlyphs.of(filter), V2Spacing.iconSmall, LocalContentColor.current) },
                        isCheckbox = true,
                        onClick = {
                            val next = if (on) filtersOff + filter.token else filtersOff - filter.token
                            val leavesAKind = filters.kinds.any { kind -> kind.token !in next }
                            if (leavesAKind) {
                                onChange(next)
                            } else {
                                haptic.performV2Haptic(V2HapticType.Reject)
                                messages.show(lastKind)
                            }
                        },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_default_filters_note),
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.text2,
            )
        }
    }
}

@Composable
private fun appListOrderLabel(order: AppListOrder): String = stringResource(
    when (order) {
        AppListOrder.Alphabetical -> R.string.settings_app_order_az
        AppListOrder.ReverseAlphabetical -> R.string.settings_app_order_za
        AppListOrder.MostUsed -> R.string.settings_app_order_most_used
    },
)

@Composable
private fun allAppsLayoutLabel(layout: AllAppsLayout): String = stringResource(
    when (layout) {
        AllAppsLayout.List -> R.string.settings_all_apps_layout_list
        AllAppsLayout.Grid -> R.string.settings_all_apps_layout_grid
    },
)

/**
 * One provider's switch. Its second line says what it searches, or what it still needs: access, with
 * an Allow button before the switch, or the online-results switch above.
 */
@Composable
private fun ProviderRow(
    id: SearchProviderId,
    state: ProviderState,
    onEnabledChange: (SearchProviderId, Boolean) -> Unit,
    onAllowAccess: (RequiredAccess) -> Unit,
) {
    val description = when (state) {
        is ProviderState.NeedsAccess -> stringResource(R.string.settings_provider_needs_access)
        ProviderState.NeedsOnline -> stringResource(R.string.settings_provider_needs_online)
        ProviderState.Ready, ProviderState.Off -> stringResource(providerDescription(id))
    }
    SettingsRow(
        title = stringResource(providerLabel(id)),
        about = RowAbout.of(id),
        subtitle = description,
        trailing = V2SettingsTrailing.Switch,
        checked = state != ProviderState.Off,
        onCheckedChange = { enabled -> onEnabledChange(id, enabled) },
        waiting = state == ProviderState.NeedsOnline,
        leading = { SettingsRowIcon(providerRow(id)) },
        actionLeads = true,
        action = if (state is ProviderState.NeedsAccess) {
            {
                NamedActionButton(
                    label = stringResource(R.string.access_allow),
                    spokenLabel = stringResource(accessTitle(state.access)),
                    onClick = { onAllowAccess(state.access) },
                    compact = true,
                )
            }
        } else {
            null
        },
    )
}

private fun providerRow(id: SearchProviderId): SettingRow = when (id) {
    SearchProviderId.Contacts -> SettingRow.ContactsSearch
    SearchProviderId.Calendar -> SettingRow.CalendarSearch
    SearchProviderId.Files -> SettingRow.FilesSearch
    SearchProviderId.QuickActions -> SettingRow.QuickActions
    SearchProviderId.Wikipedia -> SettingRow.WikipediaSearch
    SearchProviderId.Websites -> SettingRow.WebsitePreviews
    SearchProviderId.Currency -> SettingRow.CurrencyRates
    SearchProviderId.Notes -> SettingRow.NotesSearch
}

private fun providerLabel(id: SearchProviderId): Int = when (id) {
    SearchProviderId.Contacts -> R.string.settings_provider_contacts
    SearchProviderId.Calendar -> R.string.settings_provider_calendar
    SearchProviderId.Files -> R.string.settings_provider_files
    SearchProviderId.QuickActions -> R.string.settings_provider_quick_actions
    SearchProviderId.Wikipedia -> R.string.settings_provider_wikipedia
    SearchProviderId.Websites -> R.string.settings_provider_websites
    SearchProviderId.Currency -> R.string.settings_provider_currency
    SearchProviderId.Notes -> R.string.filter_notes
}

private fun providerDescription(id: SearchProviderId): Int = when (id) {
    SearchProviderId.Contacts -> R.string.settings_provider_contacts_description
    SearchProviderId.Calendar -> R.string.settings_provider_calendar_description
    SearchProviderId.Files -> R.string.settings_provider_files_description
    SearchProviderId.QuickActions -> R.string.settings_provider_quick_actions_description
    SearchProviderId.Wikipedia -> R.string.settings_provider_wikipedia_description
    SearchProviderId.Websites -> R.string.settings_provider_websites_description
    SearchProviderId.Currency -> R.string.settings_provider_currency_description
    SearchProviderId.Notes -> R.string.settings_provider_notes_description
}
