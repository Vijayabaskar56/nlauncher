package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.ui.AddToHomeOutcome
import com.vijayabaskar.nlauncher.ui.AllAppsScreenV2
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.ResultActionPanel
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SearchTagsScreenV2
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.V2SearchNavState
import com.vijayabaskar.nlauncher.ui.V2SearchSurfaceStack

private fun iconBitmap(color: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.drawCircle(12f, 12f, 11f, fill)
    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFFFFFFF.toInt() }
    canvas.drawRoundRect(7f, 7f, 17f, 17f, 3f, 3f, mark)
    return bitmap.asImageBitmap()
}

private class ProductionApps {
    private val entries = linkedMapOf<String, Pair<AppResult, ImageBitmap>>()

    fun app(id: String, label: String, color: Int): AppResult {
        val installed = InstalledApp(
            component = ComponentName("com.example.$id", ".MainActivity"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = label,
        )
        val result = AppResult(installed)
        entries[result.id] = result to iconBitmap(color)
        return result
    }

    fun icons(): RowIcons = RowIcons(
        cached = { result, _ -> (result as? AppResult)?.let { entries[it.id]?.second } },
        lastShown = { null },
        load = { _, _ -> null },
    )

    /** The same apps with themed icons on, which the painter plates in the theme's colours. */
    fun themedIcons(style: IconStyle, cardStyle: IconStyle): RowIcons {
        fun drawnIn(style: IconStyle, onCard: RowIcons? = null) = RowIcons(
            cached = { result, sizePx -> prodIcon(result.title, style, sizePx) },
            lastShown = { null },
            load = { _, _ -> null },
            onCard = onCard,
        )
        return drawnIn(style, onCard = drawnIn(cardStyle))
    }
}

private fun setting(id: String, title: String, category: SettingCategory): SettingResult = SettingResult(
    SettingDestination(
        id = "setting:$id",
        title = title,
        keywords = emptyList(),
        target = SettingTarget.Launcher(LauncherSettingsSection.Search),
        category = category,
    ),
)

private fun webSearch(terms: String) = CommandResult(
    WebSearch(engineName = "Google", terms = terms, url = "https://www.google.com/search?q=$terms"),
)

private fun calc(expression: String, answer: String) = CommandResult(Calculation(expression, answer))

/** Search's production theme, in [LocalFixtureThemeMode]: dark unless a test asks for light. */
@Composable
private fun LauncherTheme(content: @Composable () -> Unit) {
    NLauncherSearchTheme(ThemeSettings(mode = LocalFixtureThemeMode.current), content = content)
}

private fun productionApps(): ProductionApps = ProductionApps().apply {
    app("chrome", "Chrome", 0xFF4285F4.toInt())
    app("clock", "Clock", 0xFF202124.toInt())
    app("contacts", "Contacts", 0xFF34A853.toInt())
    app("files", "Files", 0xFFFBBC04.toInt())
    app("gallery", "Gallery", 0xFFEA4335.toInt())
    app("gmail", "Gmail", 0xFFEA4335.toInt())
    app("maps", "Maps", 0xFF34A853.toInt())
    app("messages", "Messages", 0xFF1A73E8.toInt())
    app("phone", "Phone", 0xFF34A853.toInt())
    app("photos", "Photos", 0xFFEA4335.toInt())
    app("play", "Play Store", 0xFF018786.toInt())
    app("settings", "Settings", 0xFF5F6368.toInt())
    app("youtube", "YouTube", 0xFFFF0000.toInt())
}

@Composable
fun SearchEmptyProductionFixture(themedIcons: Boolean = false) {
    val apps = productionApps()
    val chrome = apps.app("chrome", "Chrome", 0xFF4285F4.toInt())
    val maps = apps.app("maps", "Maps", 0xFF34A853.toInt())
    val messages = apps.app("messages", "Messages", 0xFF1A73E8.toInt())
    val clock = apps.app("clock", "Clock", 0xFF202124.toInt())
    val phone = apps.app("phone", "Phone", 0xFF34A853.toInt())
    val settings = apps.app("settings", "Settings", 0xFF5F6368.toInt())
    val files = apps.app("files", "Files", 0xFFFBBC04.toInt())
    val gallery = apps.app("gallery", "Gallery", 0xFFEA4335.toInt())
    val gmail = apps.app("gmail", "Gmail", 0xFFEA4335.toInt())
    val photos = apps.app("photos", "Photos", 0xFFEA4335.toInt())
    val play = apps.app("play", "Play Store", 0xFF018786.toInt())
    val youtube = apps.app("youtube", "YouTube", 0xFFFF0000.toInt())
    val contacts = apps.app("contacts", "Contacts", 0xFF34A853.toInt())
    val sections = listOf(
        ResultSection(ResultSectionKind.Favorites, listOf(phone, messages)),
        ResultSection(ResultSectionKind.Recent, listOf(chrome)),
        ResultSection(ResultSectionKind.Suggested, listOf(maps, clock, gallery, files)),
        ResultSection(
            ResultSectionKind.Applications,
            listOf(chrome, clock, contacts, files, gallery, gmail, maps, messages, phone, photos, play, settings, youtube)
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, LauncherResult::title)),
        ),
    )
    LauncherTheme {
        val style = fixtureIconStyle()
        val cardStyle = fixtureIconStyle(onCard = true)
        LauncherScreen(
            query = "",
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = remember(style) { if (themedIcons) apps.themedIcons(style, cardStyle) else apps.icons() },
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            onOpenWallpaper = {},
            onOpenHiddenApps = {},
            onOpenTags = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 230.dp,
        )
    }
}

/** The action sheet over the Search list, as the stack hosts it, so the list behind blurs. */
@Composable
fun SearchActionSheetProductionFixture() {
    val apps = productionApps()
    val chrome = apps.app("chrome", "Chrome", 0xFF4285F4.toInt())
    val clock = apps.app("clock", "Clock", 0xFF202124.toInt())
    val files = apps.app("files", "Files", 0xFFFBBC04.toInt())
    val maps = apps.app("maps", "Maps", 0xFF34A853.toInt())
    val sections = listOf(
        ResultSection(ResultSectionKind.Favorites, listOf(maps)),
        ResultSection(ResultSectionKind.Applications, listOf(chrome, clock, files, maps)),
    )
    val icons = apps.icons()
    LauncherTheme {
        V2SearchSurfaceStack(
            state = remember { V2SearchNavState(initialSearch = true) },
            fromTop = false,
            home = {},
            search = {
                LauncherScreen(
                    query = "",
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
                    imeInset = 0.dp,
                    focusReady = false,
                )
                ResultActionPanel(
                    result = chrome,
                    isFavorite = false,
                    isHidden = false,
                    isOnHome = false,
                    tags = emptyList(),
                    icons = icons,
                    iconStyleKey = 0,
                    onOpen = {},
                    onSetFavorite = { _, _ -> },
                    onAddToHome = { AddToHomeOutcome.Added },
                    onSaveTags = { _, _ -> },
                    onCustomize = {},
                    onSetHidden = { _, _ -> },
                    onAppInfo = { true },
                    onUninstall = { true },
                    onDismiss = {},
                )
            },
        )
    }
}

/** How tall the on-screen keyboard is drawn in the fixtures that reserve room for it. */
private val FixtureKeyboardHeight = 280.dp

/**
 * The owner's reported case: "calc" typed, the Calculator row's sheet switched to its tag editor
 * (the test taps Edit tags), with the keyboard up. Robolectric has no IME inset, so the keyboard
 * is a drawn band and both the Search pill and the sheet sit on top of it, as on a phone.
 */
@Composable
fun SearchTagEditorProductionFixture() {
    val apps = productionApps()
    val calendar = apps.app("calendar", "Calendar", 0xFF1A73E8.toInt())
    val calculator = apps.app("calculator", "Calculator", 0xFF5F6368.toInt())
    val sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf(calculator, calendar)),
        ResultSection(ResultSectionKind.Web, listOf(webSearch("calc"))),
    )
    val icons = apps.icons()
    LauncherTheme {
        Box(Modifier.fillMaxSize()) {
            V2SearchSurfaceStack(
                state = remember { V2SearchNavState(initialSearch = true) },
                fromTop = false,
                home = {},
                search = {
                    LauncherScreen(
                        query = "calc",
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
                        imeInset = FixtureKeyboardHeight,
                        focusReady = false,
                    )
                    Box(Modifier.fillMaxSize().padding(bottom = FixtureKeyboardHeight)) {
                        ResultActionPanel(
                            result = calculator,
                            isFavorite = false,
                            isHidden = false,
                            isOnHome = false,
                            tags = emptyList(),
                            icons = icons,
                            iconStyleKey = 0,
                            onOpen = {},
                            onSetFavorite = { _, _ -> },
                            onAddToHome = { AddToHomeOutcome.Added },
                            onSaveTags = { _, _ -> },
                            onCustomize = {},
                            onSetHidden = { _, _ -> },
                            onAppInfo = { true },
                            onUninstall = { true },
                            onDismiss = {},
                        )
                    }
                },
            )
            FixtureKeyboard(Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** A flat stand-in for the on-screen keyboard: the keyboard's own colour over its height. */
@Composable
private fun FixtureKeyboard(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(FixtureKeyboardHeight)
            .background(com.vijayabaskar.nlauncher.theme.LauncherTheme.colors.kbd),
    )
}

@Composable
fun SearchResultsProductionFixture(resultCount: Int = Int.MAX_VALUE, themedIcons: Boolean = false) {
    val apps = productionApps()
    val chrome = apps.app("chrome", "Chrome", 0xFF4285F4.toInt())
    val clock = apps.app("clock", "Clock", 0xFF202124.toInt())
    val contacts = apps.app("contacts", "Contacts", 0xFF34A853.toInt())
    val results = listOf(
        ResultSection(
            ResultSectionKind.Results,
            listOf(
                chrome,
                clock,
                contacts,
                setting("battery", "Battery", SettingCategory.Battery),
                setting("wifi", "Wi-Fi", SettingCategory.Network),
                setting("cast", "Cast", SettingCategory.Connections),
            ).take(resultCount),
        ),
        ResultSection(ResultSectionKind.Web, listOf(webSearch("ch"))),
    )
    LauncherTheme {
        val style = fixtureIconStyle()
        val cardStyle = fixtureIconStyle(onCard = true)
        LauncherScreen(
            query = "ch",
            sections = results,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = remember(style) { if (themedIcons) apps.themedIcons(style, cardStyle) else apps.icons() },
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 230.dp,
        )
    }
}

@Composable
fun SearchCalculatorProductionFixture() {
    val apps = productionApps()
    val sections = listOf(
        ResultSection(ResultSectionKind.Answer, listOf(calc("12 × 4", "48"))),
        ResultSection(ResultSectionKind.Web, listOf(webSearch("12*4"))),
    )
    LauncherTheme {
        LauncherScreen(
            query = "12*4",
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = apps.icons(),
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 279.dp,
        )
    }
}

@Composable
fun SearchActionProductionFixture() {
    val apps = productionApps()
    val sections = listOf(
        ResultSection(ResultSectionKind.Web, listOf(webSearch("text maya 10 min late"))),
    )
    LauncherTheme {
        LauncherScreen(
            query = "text maya 10 min late",
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = apps.icons(),
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 230.dp,
        )
    }
}

private fun favourites(AppIds: ProductionApps): Pair<List<AppResult>, Map<String, List<AppResult>>> {
    val favourites = listOf(
        "phone", "messages", "chrome", "gallery", "gmail",
        "clock", "files", "maps", "photos", "play",
        "contacts", "photos2", "maps2", "settings", "youtube",
        "gmail2", "files2", "photos3", "clock2", "messages2",
    ).mapIndexed { index, label ->
        val id = "fav$index"
        AppIds.app(id, label.replaceFirstChar { it.uppercase() }, 0xFF4285F4.toInt() + index * 0x101010)
    }
    val work = listOf(
        AppIds.app("work1", "Slack", 0xFF4A154B.toInt()),
        AppIds.app("work2", "Drive", 0xFF0F9D58.toInt()),
        AppIds.app("work3", "Meet", 0xFF00897B.toInt()),
    )
    val games = listOf(
        AppIds.app("game1", "Chess", 0xFF795548.toInt()),
        AppIds.app("game2", "Sudoku", 0xFF3F51B5.toInt()),
    )
    val media = listOf(
        AppIds.app("media1", "Music", 0xFFFB8C00.toInt()),
        AppIds.app("media2", "Podcasts", 0xFF8E24AA.toInt()),
        AppIds.app("media3", "YouTube", 0xFFFF0000.toInt()),
    )
    return favourites to mapOf("Work" to work, "Games" to games, "Media" to media)
}

@Composable
fun SearchTagsProductionFixture() {
    val apps = productionApps()
    val (favourites, tags) = favourites(apps)
    LauncherTheme {
        SearchTagsScreenV2(
            favorites = favourites,
            tagApps = tags,
            icons = apps.icons(),
            iconStyleKey = 0,
            badgeCount = { 0 },
            onLaunch = { _, _ -> },
            onEditTags = {},
            showEditTags = false,
            query = "",
            onQueryChange = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 230.dp,
        )
    }
}

@Composable
fun AllAppsProductionFixture(layout: AllAppsLayout = AllAppsLayout.List, themedIcons: Boolean = false) {
    val apps = productionApps()
    val (_, tags) = favourites(apps)
    val all = listOf(
        apps.app("authenticator", "Authenticator", 0xFF009688.toInt()),
        apps.app("bank", "Bank", 0xFF1E88E5.toInt()),
        apps.app("books", "Books", 0xFF6D4C41.toInt()),
        apps.app("calculator", "Calculator", 0xFF455A64.toInt()),
        apps.app("calendar", "Calendar", 0xFF4285F4.toInt()),
        apps.app("camera", "Camera", 0xFF5F6368.toInt()),
        apps.app("chrome", "Chrome", 0xFF4285F4.toInt()),
        apps.app("clock", "Clock", 0xFF202124.toInt()),
        apps.app("contacts", "Contacts", 0xFF34A853.toInt()),
        apps.app("documents", "Documents", 0xFFFBBC04.toInt()),
    )
    val appTags = mapOf(
        all[0].app.id to listOf("Work"),
        all[3].app.id to listOf("Work"),
        all[4].app.id to listOf("Work", "Games"),
        all[1].app.id to listOf("Media"),
    )
    LauncherTheme {
        val style = fixtureIconStyle()
        val cardStyle = fixtureIconStyle(onCard = true)
        AllAppsScreenV2(
            apps = all,
            tags = listOf("Work", "Games", "Media"),
            appTags = appTags,
            icons = remember(style) { if (themedIcons) apps.themedIcons(style, cardStyle) else apps.icons() },
            iconStyleKey = 0,
            badgeCount = { 0 },
            onLaunch = { _, _ -> },
            onShowActions = {},
            onEditTags = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            layout = layout,
        )
    }
}

@Composable
fun AllAppsGridProductionFixture() = AllAppsProductionFixture(AllAppsLayout.Grid)
