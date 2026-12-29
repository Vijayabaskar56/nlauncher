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
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AddToHomeOutcome
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.ResultActionPanel
import com.vijayabaskar.nlauncher.ui.ResultIcon
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.TagShelf
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.HiddenApps
import com.vijayabaskar.nlauncher.ui.settings.HiddenAppsPage
import com.vijayabaskar.nlauncher.ui.settings.HiddenResult
import com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage
import com.vijayabaskar.nlauncher.ui.resultKey
import com.vijayabaskar.nlauncher.ui.tags.MarkedEntry
import com.vijayabaskar.nlauncher.ui.tags.TagManagerContent
import com.vijayabaskar.nlauncher.ui.tags.TagManagerScreen

// Tags, favourites and hidden items, for batch 5's screenshots. Every name here is made up.

private fun tagsIcon(color: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(24f, 24f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap.asImageBitmap()
}

private class TagsApps {
    val bitmaps = HashMap<String, ImageBitmap>()
    val installed = HashMap<String, InstalledApp>()

    fun app(id: String, label: String, color: Int): AppResult {
        val app = InstalledApp(
            component = ComponentName("com.example.$id", ".MainActivity"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = label,
        )
        bitmaps[app.id] = tagsIcon(color)
        installed[app.id] = app
        return AppResult(app)
    }

    fun icons(): RowIcons = RowIcons(
        cached = { result, _ -> bitmaps[result.id] },
        lastShown = { null },
        load = { _, _ -> null },
    )
}

private class TagsWorld {
    val apps = TagsApps()
    val phone = apps.app("phone", "Phone", 0xFF34A853.toInt())
    val messages = apps.app("messages", "Messages", 0xFF1A73E8.toInt())
    val slack = apps.app("chat", "Team Chat", 0xFF7E57C2.toInt())
    val mail = apps.app("mail", "Mail", 0xFFEA4335.toInt())
    val maps = apps.app("maps", "Maps", 0xFF34A853.toInt())
    val files = apps.app("files", "Files", 0xFFFBBC04.toInt())
    val camera = apps.app("camera", "Camera", 0xFF5F6368.toInt())
    val clock = apps.app("clock", "Clock", 0xFF202124.toInt())
    val trains = apps.app("trains", "Rail Planner", 0xFFFF7043.toInt())
    val maya = ContactResult(ContactItem("k1", "content://contacts/k1", "Maya Patel", phones = listOf("+44 20 7946 0102")))
    val sam = ContactResult(ContactItem("k2", "content://contacts/k2", "Sam Okafor", emails = listOf("sam@example.com")))
    val itinerary = FileResult(FileItem("content://media/external/file/7", "Lisbon itinerary.pdf", "application/pdf", "Downloads · 1.2 MB"))
    val standUp = EventResult(EventItem(42, "Team stand-up", beginMs = 0, endMs = 1, detail = "Tomorrow 09:30"))
    val wifi = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )
    val mapsSetting = SettingResult(
        SettingDestination(
            id = "setting:maps",
            title = "Map previews",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )
    val marathon = FileResult(FileItem("content://media/external/file/12", "Marathon training plan.pdf", "application/pdf", "Documents · 240 KB"))
    val marketDay = EventResult(EventItem(77, "Market day", beginMs = 0, endMs = 1, detail = "Sat 08:00 · Town square"))
    val icons = apps.icons()
    val tags = listOf(TagEntry("Work"), TagEntry("People"), TagEntry("Travel"), TagEntry("Someday", pinned = false))
    val itemsByTag: Map<String, List<LauncherResult>> = mapOf(
        "Work" to listOf(slack, mail, standUp),
        "People" to listOf(maya, sam, messages),
        "Travel" to listOf(maps, trains, itinerary),
        "Someday" to emptyList(),
    )
    val favorites: List<LauncherResult> = listOf(phone, maya, itinerary, wifi)
}

/** Search's own theme, as LauncherActivity gives it: a Launcher-surface NLauncherTheme is always dark. */
@Composable
private fun LauncherSurface(mode: ThemeMode, content: @Composable () -> Unit) {
    NLauncherSearchTheme(ThemeSettings(mode = mode), content = content)
}

/** Tags migrated from an older build start pinned, so a long-time user can have this many chips. */
private val ManyTags = listOf("Work", "People", "Travel", "Groceries", "Reading", "Fitness", "Finance", "Photos", "Kids", "Side project", "Music", "Someday")

/** The empty Search screen: the chips row, favourites of four kinds, then recents and apps. */
@Composable
fun SearchTagChipsFixture(mode: ThemeMode, manyTags: Boolean = false) {
    val world = TagsWorld()
    val sections = listOf(
        ResultSection(ResultSectionKind.Favorites, world.favorites),
        ResultSection(ResultSectionKind.Recent, listOf(world.maps)),
        ResultSection(
            ResultSectionKind.Applications,
            listOf(world.camera, world.clock, world.files, world.mail, world.maps, world.messages, world.phone, world.trains, world.slack),
        ),
    )
    LauncherSurface(mode) {
        LauncherScreen(
            query = "",
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = world.icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 0.dp,
            focusReady = false,
            tagShelf = TagShelf(tags = if (manyTags) ManyTags else listOf("Work", "People", "Travel"), items = world.itemsByTag),
        )
    }
}

@Composable
private fun PageSurface(mode: ThemeMode, content: @Composable () -> Unit) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            V2GestureBar()
        }
    }
}

private fun entryOf(row: LauncherResult): MarkedEntry = MarkedEntry(requireNotNull(row.resultKey), row.title, row)

private val offFile = MarkedEntry(ResultKey(ResultKind.File, "content://media/external/file/9"), "Boarding pass.pdf", result = null)

/** A contact named only by a number saves no name, so its placeholder names its kind. */
private val offContact = MarkedEntry(ResultKey(ResultKind.Contact, "k9"), title = null, result = null)

/** The tag manager at its list, or opened at one tag, or at that tag's item picker. */
@Composable
fun TagManagerFixture(mode: ThemeMode, openTag: String? = null, picking: Boolean = false, pickQuery: String = "") {
    val world = TagsWorld()
    PageSurface(mode) {
        TagManagerScreen(
            content = TagManagerContent(
                tags = world.tags,
                // Two marked items whose provider is off: a placeholder each, still removable.
                itemsByTag = world.itemsByTag.mapValues { (_, rows) -> rows.map(::entryOf) } +
                    ("Travel" to world.itemsByTag.getValue("Travel").map(::entryOf) + offFile),
                favorites = world.favorites.map(::entryOf) + offContact,
                pickable = if (pickQuery.isEmpty()) {
                    listOf(world.camera, world.clock, world.files, world.mail, world.maps, world.trains, world.slack)
                } else {
                    // What Search finds for "ma": apps and a setting, then contacts, events and files.
                    listOf(world.maps, world.mail, world.mapsSetting, world.maya, world.marketDay, world.marathon)
                },
                pickQuery = pickQuery,
            ),
            icons = world.icons,
            iconStyleKey = 0,
            onEdit = {},
            onBack = {},
            initialTag = openTag,
            initialPick = picking,
        )
    }
}

/** The long-press sheet on a contact, which the test switches to its tag editor. */
@Composable
fun ContactTagEditorFixture(mode: ThemeMode) {
    val world = TagsWorld()
    LauncherSurface(mode) {
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            ResultActionPanel(
                result = world.maya,
                isFavorite = true,
                isHidden = false,
                isOnHome = false,
                tags = listOf("People", "Family"),
                icons = world.icons,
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
    }
}

/** Settings › Hidden items with an app, a contact, a file and a setting hidden. */
@Composable
fun HiddenItemsFixture(mode: ThemeMode) {
    val world = TagsWorld()
    val hidden = listOf<LauncherResult>(world.sam, world.itinerary, world.wifi).map { row ->
        val key = when (row) {
            is ContactResult -> row.key
            is FileResult -> row.key
            else -> ResultKey(ResultKind.Setting, (row as SettingResult).setting.id)
        }
        HiddenResult(key = key, label = row.title, result = row)
    }
    PageSurface(mode) {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        SettingsDetailPage(title = "Hidden items", onBack = {}, state = listState) { bigTitle ->
            HiddenAppsPage(
                listState = listState,
                bigTitle = bigTitle,
                hiddenApps = HiddenApps(
                    apps = listOf(world.camera.app, world.clock.app),
                    loadIcon = { app, _ -> world.apps.bitmaps[app.id] },
                    cachedIcon = { app, _ -> world.apps.bitmaps[app.id] },
                    onUnhide = {},
                    others = hidden,
                    resultIcon = { entry ->
                        entry.result?.let { row -> ResultIcon(result = row, size = V2Spacing.leadingPlate, icons = world.icons, iconStyleKey = 0) }
                    },
                ),
            )
        }
    }
}
