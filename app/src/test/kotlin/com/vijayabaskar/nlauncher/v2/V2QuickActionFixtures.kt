package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.WebEngine
import com.vijayabaskar.nlauncher.settings.withQuickActionEnabled
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.settings.QuickActionsSettingsContent
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import com.vijayabaskar.nlauncher.ui.settings.SearchSection
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.commandsFor
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.QuickActionContext
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.quickActionSection
import java.time.LocalDate
import java.time.ZoneOffset

// Search with the quick-action pills above the field, built by the real rules from a typed query.

private val quickActionContext = QuickActionContext(
    order = defaultQuickActionOrder,
    engine = SearchEngine.Google,
    customEngines = emptyList(),
    today = LocalDate.of(2026, 12, 20),
    zone = ZoneOffset.UTC,
    dayFirst = true,
)

/** The sections the view model builds for [query] when no app matches it: answer, quick actions, web. */
internal fun quickActionQuerySections(query: String, extra: List<ResultSection> = emptyList()): List<ResultSection> {
    val commands = commandsFor(query)
    return listOfNotNull(
        commands.answer?.let { answer -> ResultSection(ResultSectionKind.Answer, listOf(CommandResult(answer))) },
        quickActionSection(query, quickActionContext),
        ResultSection(ResultSectionKind.Web, commands.web.map(::CommandResult)),
    ) + extra
}

private val noIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

@Composable
internal fun QuickActionSearch(query: String, sections: List<ResultSection> = quickActionQuerySections(query), imeInset: Int = 230) {
    // Search is a launcher surface, drawn dark in either theme.
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        LauncherScreen(
            query = query,
            sections = sections,
            onQueryChange = {},
            onLaunch = {},
            icons = noIcons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = imeInset.dp,
        )
    }
}

/** A fresh install typing a name no app starts with: one row asks for contacts, events and files. */
@Composable
internal fun AccessRowSearch() = QuickActionSearch(
    query = "dinner",
    sections = quickActionQuerySections(
        "dinner",
        extra = listOf(
            ResultSection(
                ResultSectionKind.Contacts,
                listOf(AccessResult(listOf(RequiredAccess.Contacts, RequiredAccess.Calendar, RequiredAccess.Media))),
            ),
        ),
    ).sortedBy { section -> section.kind.ordinal },
)

private val kagi = WebEngine(id = "a", name = "Kagi", urlTemplate = "https://kagi.com/search?q={terms}", prefix = "kg")
private val mdn = WebEngine(id = "b", name = "MDN", urlTemplate = "https://developer.mozilla.org/en-US/search?q={terms}", prefix = "")

/** The Quick actions page with two of the user's engines and Share switched off. */
@Composable
internal fun QuickActionsSettingsPage(dark: Boolean) {
    val settings = LauncherSettings(webEngines = listOf(kagi, mdn))
        .withQuickActionEnabled(QuickActionKind.Share, enabled = false)
    NLauncherTheme(ThemeSettings(mode = if (dark) ThemeMode.Dark else ThemeMode.Light), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SettingsSectionPage(title = stringResource(R.string.settings_quick_actions_title), onBack = {}) {
                    QuickActionsSettingsContent(settings = settings, onSettingsChange = {})
                }
            }
        }
    }
}

/** Settings → Search with the Quick actions row and the switch that brings the access row back. */
@Composable
internal fun SearchSettingsWithQuickActions(dark: Boolean) {
    val settings = LauncherSettings()
    NLauncherTheme(ThemeSettings(mode = if (dark) ThemeMode.Dark else ThemeMode.Light), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SettingsSectionPage(title = stringResource(R.string.settings_section_search), onBack = {}) {
                    SearchSection(
                        searchEngine = settings.searchEngine,
                        appListOrder = settings.appListOrder,
                        learnFromUsage = settings.learnFromUsage,
                        onSearchEngineChange = {},
                        onAppListOrderChange = {},
                        onLearnFromUsageChange = {},
                        onClearUsageHistory = {},
                        showTitle = false,
                        providers = listOf(
                            SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts),
                            SearchProviderId.Calendar to ProviderState.Ready,
                            SearchProviderId.Files to ProviderState.Ready,
                        ),
                        onOpenQuickActions = {},
                        accessRowShown = false,
                    )
                }
            }
        }
    }
}
