package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SearchFilterActions
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.TagShelf
import com.vijayabaskar.nlauncher.ui.components.V2Keyboard
import com.vijayabaskar.nlauncher.ui.filteredSections
import com.vijayabaskar.nlauncher.ui.profileTabs
import com.vijayabaskar.nlauncher.ui.settings.SearchSection

// Batch 8's filters, grid and profile tabs. Every name here is made up.

/** A themed-icon stand-in: a grey disc with the label's initial, as monochrome icons draw. */
private fun monoIcon(label: String): ImageBitmap {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3A3A3A.toInt() })
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE8E8E8.toInt()
        textSize = size * 0.42f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    canvas.drawText(label.take(1).uppercase(), size / 2f, size / 2f - (text.descent() + text.ascent()) / 2f, text)
    return bitmap.asImageBitmap()
}

private class FilterWorld {
    private val bitmaps = HashMap<String, ImageBitmap>()

    fun app(label: String, profile: ProfileKind = ProfileKind.Personal): AppResult {
        val serial = when (profile) {
            ProfileKind.Personal -> 0L
            ProfileKind.Work -> 10L
            ProfileKind.Private -> 11L
        }
        val app = InstalledApp(
            component = ComponentName("com.example.${label.lowercase().replace(" ", "")}", ".Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = serial,
            label = label,
            profile = profile,
        )
        bitmaps[app.id] = monoIcon(label)
        return AppResult(app)
    }

    val personal = listOf(
        "AirSync", "Aloha", "Authenticator", "Bank", "Beeper", "BitChord", "Bitwarden", "Calculator", "Calendar",
        "Camera", "Chats", "Chrome", "Clock", "Contacts", "Drive", "Files", "Fit", "Gallery", "Keep Notes",
        "Maps", "Messages", "Music", "Phone", "Rail Planner", "Settings", "Weather",
    ).map { label -> app(label) }
    val work = listOf("Mail", "Meet", "Sheets", "Slides", "Team Chat").map { label -> app(label, ProfileKind.Work) }
    val apps = (personal + work).sortedBy { result -> result.title.lowercase() }

    val maya = ContactResult(ContactItem("k1", "content://contacts/k1", "Maya Patel", phones = listOf("+44 20 7946 0102")))
    val marco = ContactResult(ContactItem("k2", "content://contacts/k2", "Marco Rossi", emails = listOf("marco@example.com")))
    val manual = FileResult(FileItem("content://media/external/file/7", "Mac setup manual.pdf", "application/pdf", "Downloads · 1.2 MB"))
    val mapsSetting = SettingResult(
        SettingDestination(
            id = "setting:maps",
            title = "Map previews",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )
    val icons = RowIcons(cached = { result, _ -> bitmaps[result.id] }, lastShown = { null }, load = { _, _ -> null })

    fun named(label: String): AppResult = apps.first { result -> result.title == label }

    val favorites: List<LauncherResult> get() = listOf(named("Phone"), named("Beeper"), maya, named("Chats"))
}

private val owner = LauncherProfile(serial = 0, kind = ProfileKind.Personal, isLocked = false)
private val office = LauncherProfile(serial = 10, kind = ProfileKind.Work, isLocked = false)
private val space = LauncherProfile(serial = 11, kind = ProfileKind.Private, isLocked = true)

private val noFilterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = {})

/** The browse view as it opens: favourites as chips' neighbours, then every app, as rows or tiles. */
@Composable
internal fun FilterBrowseFixture(
    layout: AllAppsLayout,
    withTabs: Boolean = false,
    profileTab: ProfileKind? = null,
    filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    sheetOpen: Boolean = false,
    columns: Int = LauncherSettings.DEFAULT_APP_GRID_COLUMNS,
    keyboardUp: Boolean = false,
    withRecents: Boolean = false,
    mode: ThemeMode = ThemeMode.Dark,
    counts: Map<String, Int> = emptyMap(),
) {
    val world = FilterWorld()
    val hidden = listOf(world.app("Old Game"), world.app("Carrier Tools"))
    val sections = listOfNotNull(
        ResultSection(ResultSectionKind.Hidden, hidden).takeIf { filters.showHidden },
        ResultSection(ResultSectionKind.Favorites, world.favorites),
        ResultSection(ResultSectionKind.Recent, listOf(world.named("Maps"), world.named("Gallery"))).takeIf { withRecents },
        ResultSection(ResultSectionKind.Suggested, listOf("Chrome", "Music", "Drive", "Fit", "Clock").map(world::named)).takeIf { withRecents },
        ResultSection(ResultSectionKind.Applications, world.apps),
    )
    NLauncherSearchTheme(ThemeSettings(mode = mode)) {
        Box(Modifier.fillMaxSize()) {
        LauncherScreen(
            query = "",
            sections = filteredSections(sections, filters),
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = world.icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = if (keyboardUp) KeyboardHeight.dp else 0.dp,
            focusReady = false,
            tagShelf = TagShelf(tags = listOf("Work", "People"), items = emptyMap()),
            filters = filters,
            filterActions = noFilterActions,
            onlineAvailable = true,
            appsLayout = layout,
            gridColumns = columns,
            onToggleAppsLayout = {},
            profileTabs = if (withTabs) profileTabs(listOf(owner, office, space), emptySet()) else emptyList(),
            initialProfileTab = profileTab,
            initialFilterSheetOpen = sheetOpen,
            badgeCount = { result -> counts[result.title] ?: 0 },
        )
        if (keyboardUp) V2Keyboard(Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Typing "ma" with the keyboard up: matches of four kinds, the chip line and the pill above the keys. */
@Composable
internal fun FilterTypedFixture(
    filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    withPills: Boolean = false,
    counts: Map<String, Int> = emptyMap(),
) {
    val world = FilterWorld()
    val web = CommandResult(WebSearch("Google", "ma", "https://www.google.com/search?q=ma"))
    val pills = listOf(
        QuickActionResult(QuickAction.SearchWeb(url = "https://www.google.com/search?q=ma", engineName = "Google"), display = "ma"),
        QuickActionResult(QuickAction.ShowOnMap(query = "ma"), display = "ma"),
    )
    val sections = listOfNotNull(
        ResultSection(ResultSectionKind.Results, listOf(world.named("Maps"), world.named("Mail"), world.named("Messages"), world.mapsSetting)),
        ResultSection(ResultSectionKind.QuickActions, pills).takeIf { withPills },
        ResultSection(ResultSectionKind.Contacts, listOf(world.maya, world.marco)),
        ResultSection(ResultSectionKind.Files, listOf(world.manual)),
        ResultSection(ResultSectionKind.Web, listOf(web)),
    )
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Box(Modifier.fillMaxSize()) {
            LauncherScreen(
                query = "ma",
                sections = filteredSections(sections, filters),
                onQueryChange = {},
                onLaunch = { _, _ -> },
                icons = world.icons,
                iconStyleKey = 0,
                onOpenSettings = {},
                onShowActions = {},
                onClose = {},
                statusBarInset = 36.dp,
                navigationBarInset = 26.dp,
                imeInset = KeyboardHeight.dp,
                focusReady = false,
                filters = filters,
                filterActions = noFilterActions,
                onlineAvailable = true,
                badgeCount = { result -> counts[result.title] ?: 0 },
            )
            V2Keyboard(Modifier.align(Alignment.BottomCenter))
        }
    }
}

private const val KeyboardHeight = 262

/** Apps only, from the chip line: the contacts and the file drop out, Enter goes to Maps. */
internal val AppsOnly: SearchFilters = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Apps)

/** Settings → Search with files and Wikipedia left out of the defaults, in the grid layout. */
@Composable
internal fun DefaultFiltersSettingsFixture() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
        Column(
            Modifier
                .fillMaxSize()
                .background(LauncherTheme.colors.bg)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            SearchSection(
                searchEngine = SearchEngine.Google,
                appListOrder = AppListOrder.Alphabetical,
                learnFromUsage = true,
                onSearchEngineChange = {},
                onAppListOrderChange = {},
                onLearnFromUsageChange = {},
                onClearUsageHistory = {},
                showTitle = false,
                allAppsLayout = AllAppsLayout.Grid,
                gridColumns = 5,
                filtersOff = setOf(ResultFilter.Files.token, ResultFilter.Articles.token),
            )
        }
    }
}
