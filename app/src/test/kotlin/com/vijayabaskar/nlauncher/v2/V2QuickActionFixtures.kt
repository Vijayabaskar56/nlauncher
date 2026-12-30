package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.SearchableApp
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.settings.SearchAppChoices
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
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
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
internal fun quickActionQuerySections(
    query: String,
    extra: List<ResultSection> = emptyList(),
    context: QuickActionContext = quickActionContext,
): List<ResultSection> {
    val commands = commandsFor(query)
    return listOfNotNull(
        commands.answer?.let { answer -> ResultSection(ResultSectionKind.Answer, listOf(CommandResult(answer))) },
        quickActionSection(query, context),
        ResultSection(ResultSectionKind.Web, commands.web.map(::CommandResult)),
    ) + extra
}

private val noIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

@Composable
internal fun QuickActionSearch(
    query: String,
    sections: List<ResultSection> = quickActionQuerySections(query),
    imeInset: Int = 230,
    mode: ThemeMode = ThemeMode.Dark,
    icons: RowIcons = noIcons,
) {
    NLauncherSearchTheme(ThemeSettings(mode = mode)) {
        LauncherScreen(
            query = query,
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = icons,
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

/** The apps the fixtures search inside: YouTube and the Play Store, with round coloured icons. */
private val youTubeApp = fixtureApp("com.google.android.youtube", "YouTube")
private val playApp = fixtureApp("com.android.vending", "Play Store")
private val spotifyApp = fixtureApp("com.spotify.music", "Spotify")
private val contactsApp = fixtureApp("com.google.android.contacts", "Contacts")

private fun fixtureApp(packageName: String, label: String) = InstalledApp(
    component = ComponentName(packageName, ".Main"),
    user = UserHandle.getUserHandleForUid(0),
    userSerial = 0L,
    label = label,
)

private val appIconColors = mapOf(
    youTubeApp.component.packageName to 0xFFE53935.toInt(),
    playApp.component.packageName to 0xFF0F9D58.toInt(),
    spotifyApp.component.packageName to 0xFF1DB954.toInt(),
    contactsApp.component.packageName to 0xFF3D7BD9.toInt(),
)

private fun appIcon(packageName: String): ImageBitmap? {
    val color = appIconColors[packageName] ?: return null
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(size / 2f, size / 2f, size / 2f - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap.asImageBitmap()
}

internal val searchAppChoices =SearchAppChoices(
    installed = listOf(youTubeApp, playApp, spotifyApp, contactsApp),
    // The picker leaves out the two already added, so it lists Contacts and Spotify.
    loadSearchable = { listOf(contactsApp, playApp, spotifyApp, youTubeApp) },
    loadIcon = { app, _ -> appIcon(app.component.packageName) },
    cachedIcon = { app, _ -> appIcon(app.component.packageName) },
)

private val duckDuckGo = CustomIntentAction(id = "c1", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}")
private val mapsAction = CustomIntentAction(
    id = "c2",
    label = "Maps",
    uriTemplate = "geo:0,0?q={query}",
    packageName = "com.google.android.apps.maps",
)

/** Search for plain text with an app to search in and a custom action, moved ahead so both pills show. */
private val appAndCustomContext = quickActionContext.copy(
    order = listOf(QuickActionKind.SearchInApp, QuickActionKind.CustomIntent) +
        (defaultQuickActionOrder - setOf(QuickActionKind.SearchInApp, QuickActionKind.CustomIntent)),
    searchApps = listOf(SearchableApp(youTubeApp.component.packageName, youTubeApp.label)),
    customActions = listOf(duckDuckGo),
)

private val appIcons = RowIcons(
    cached = { result, _ -> ((result as? QuickActionResult)?.action as? QuickAction.SearchInApp)?.let { action -> appIcon(action.packageName) } },
    lastShown = { null },
    load = { _, _ -> null },
)

/** The pills for "lofi beats" with a search in YouTube and a DuckDuckGo custom action. */
@Composable
internal fun AppAndCustomActionSearch(mode: ThemeMode) = QuickActionSearch(
    query = "lofi beats",
    sections = quickActionQuerySections("lofi beats", context = appAndCustomContext),
    mode = mode,
    icons = appIcons,
)

/** The Quick actions page with two of the user's engines and Share switched off. */
@Composable
internal fun QuickActionsSettingsPage(dark: Boolean) {
    val settings = LauncherSettings(
        webEngines = listOf(kagi, mdn),
        searchInApps = listOf(youTubeApp.component.packageName, playApp.component.packageName),
        customIntentActions = listOf(duckDuckGo, mapsAction),
    )
        .withQuickActionEnabled(QuickActionKind.Share, enabled = false)
    NLauncherTheme(ThemeSettings(mode = if (dark) ThemeMode.Dark else ThemeMode.Light), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SettingsSectionPage(title = stringResource(R.string.settings_quick_actions_title), onBack = {}) {
                    QuickActionsSettingsContent(settings = settings, onSettingsChange = {}, searchApps = searchAppChoices)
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
