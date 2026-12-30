package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.AudioPreview
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.LocalAudioPreview
import com.vijayabaskar.nlauncher.ui.NoteResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SearchFilterActions
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.ShortcutResult
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import java.time.LocalDateTime
import java.time.ZoneId

// The typed list's cards, one kind each, for the screenshots of every state they have.

private val iconColors = listOf(0xFF34A853, 0xFFE94235, 0xFF4285F4, 0xFFFBBC04, 0xFF7B61FF, 0xFF00A3A3, 0xFFEE6C4D)

private fun disc(color: Long): ImageBitmap = Bitmap.createBitmap(56, 56, Bitmap.Config.ARGB_8888).also { bitmap ->
    Canvas(bitmap).drawCircle(28f, 28f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() })
}.asImageBitmap()

/** A made-up landscape: sky, ground and a sun. */
private fun landscape(sky: Long, ground: Long): ImageBitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).also { bitmap ->
    val canvas = Canvas(bitmap)
    canvas.drawColor(sky.toInt())
    canvas.drawRect(0f, 76f, 120f, 120f, Paint().apply { color = ground.toInt() })
    canvas.drawCircle(82f, 44f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7E3B0.toInt() })
}.asImageBitmap()

private val images = HashMap<String, ImageBitmap>()

private fun <T : LauncherResult> T.pictured(image: ImageBitmap): T = also { result -> images[result.id] = image }

private fun app(name: String, index: Int): AppResult = AppResult(
    InstalledApp(ComponentName("com.example.${name.filter(Char::isLetter).lowercase()}", ".Main"), UserHandle.getUserHandleForUid(0), 0L, name),
    titleHighlights = listOf(0..1),
).pictured(disc(iconColors[index % iconColors.size]))

private val apps = listOf("Maps", "Mail", "Manga Reader", "Market", "Magnifier", "Mahjong", "Mastodon").mapIndexed { index, name -> app(name, index) }

private fun setting(name: String) = SettingResult(
    SettingDestination("setting:$name", name, emptyList(), SettingTarget.Launcher(LauncherSettingsSection.Search), SettingCategory.System),
    titleHighlights = listOf(0..1),
)

private fun shortcut(owner: AppResult, name: String) = ShortcutResult(
    AppShortcut(owner.app.component.packageName, name, owner.app.user, 0L, name, owner.app.component),
    owner.app,
).pictured(disc(iconColors[0]))

private val contacts = listOf(
    ContactResult(
        ContactItem(
            lookupKey = "maya", lookupUri = "content://contacts/maya", name = "Maya Patel",
            phones = listOf("+44 20 7946 0958", "+44 20 7946 0321"),
            numbers = listOf(ContactNumber("+44 20 7946 0958", "Mobile"), ContactNumber("+44 20 7946 0321", "Work")),
        ),
        titleHighlights = listOf(0..1),
    ),
    ContactResult(
        ContactItem(lookupKey = "marco", lookupUri = "content://contacts/marco", name = "Marco Rossi", phones = listOf("+44 20 7946 0112"), photoUri = "content://contacts/marco/photo"),
        titleHighlights = listOf(0..1),
    ).pictured(landscape(0xFFB07A57, 0xFF3B4A6B)),
)

private fun at(day: Int, hour: Int): Long = LocalDateTime.of(2026, 12, day, hour, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private val events = listOf(
    EventResult(EventItem(1, "Maya's birthday dinner", at(21, 19), at(21, 22), detail = "Mon 21 Dec 19:30 · The Olive Tree"), titleHighlights = listOf(0..1)),
    EventResult(EventItem(2, "Market day", at(23, 9), at(23, 12), detail = "Wed 23 Dec 09:30"), titleHighlights = listOf(0..1)),
)

private fun file(name: String, mime: String, kind: FileKind, size: String, date: String) = FileResult(
    FileItem("content://media/$name", name, mime, detail = "$size · $date", kind = kind, sizeLabel = size, dateLabel = date),
    titleHighlights = listOf(0..1),
)

private val photos = listOf(
    file("Maldives sunset.jpg", "image/jpeg", FileKind.Image, "3.4 MB", "Yesterday 18:00").pictured(landscape(0xFF2E6FA8, 0xFFE3C68E)),
    file("Market walk.mp4", "video/mp4", FileKind.Video, "48 MB", "12 Dec").pictured(landscape(0xFF6C8F5B, 0xFF39492F)),
    file("Maple tree.jpg", "image/jpeg", FileKind.Image, "2.1 MB", "2 Nov").pictured(landscape(0xFFC75B39, 0xFF54301F)),
    file("Marina.jpg", "image/jpeg", FileKind.Image, "2.8 MB", "19 Oct").pictured(landscape(0xFF7FB6C9, 0xFF26495A)),
    file("Mandarin plate.jpg", "image/jpeg", FileKind.Image, "1.9 MB", "3 Oct").pictured(landscape(0xFFE9A23B, 0xFF7A4A12)),
)

private val documents = listOf(
    file("Manual for the oven.pdf", "application/pdf", FileKind.Document, "1.2 MB", "Today 09:05"),
    file("March budget.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", FileKind.Spreadsheet, "84 kB", "3 Mar"),
)

private val recordings = listOf(
    file("Marimba practice.m4a", "audio/mp4", FileKind.Audio, "5.6 MB", "8 Dec"),
    file("Matinee.mp3", "audio/mpeg", FileKind.Audio, "7.1 MB", "1 Dec"),
)

private val article = ArticleResult(
    ArticleItem(
        title = "Maple",
        summary = "Maples are trees and shrubs of the genus Acer, known for their winged seeds and for the colour of their leaves in autumn.",
        url = "https://en.wikipedia.org/wiki/Maple",
        imageUrl = "https://upload.wikimedia.org/maple.jpg",
        source = "Wikipedia",
    ),
).pictured(landscape(0xFFC75B39, 0xFF54301F))

private val website = WebsiteResult(WebsiteItem("https://example.com", "Example Market", "Fruit and vegetables from farms nearby, brought to the door."))

private fun web(query: String) = CommandResult(WebSearch("Google", query, "https://www.google.com/search?q=$query"))

private val icons = RowIcons(cached = { result, _ -> images[result.id] }, lastShown = { null }, load = { result, _ -> images[result.id] })

/** The same, before any picture has loaded. */
private val noIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

private fun picked(filter: ResultFilter) = SearchFilters.fromDefaults(emptySet()).toggled(filter)

@Composable
private fun CardSearch(
    query: String,
    sections: List<ResultSection>,
    dark: Boolean = true,
    grid: Boolean = false,
    filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    rowIcons: RowIcons = icons,
    onShareMorePhotos: (() -> Unit)? = null,
) = NLauncherSearchTheme(ThemeSettings(mode = if (dark) ThemeMode.Dark else ThemeMode.Light)) {
    LauncherScreen(
        query = query,
        sections = sections,
        onQueryChange = {},
        onLaunch = { _, _ -> },
        icons = rowIcons,
        iconStyleKey = 0,
        onOpenSettings = {},
        onShowActions = {},
        onClose = {},
        statusBarInset = 36.dp,
        navigationBarInset = 26.dp,
        imeInset = 0.dp,
        filters = filters,
        filterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = {}),
        appsLayout = if (grid) AllAppsLayout.Grid else AllAppsLayout.List,
        onShareMorePhotos = onShareMorePhotos,
    )
}

/** Every kind the phone holds, ranked together as the matches are; the photos have more than the strip shows. */
@Composable
fun CardsMixedFixture(dark: Boolean, grid: Boolean = false) = CardSearch(
    query = "ma",
    dark = dark,
    grid = grid,
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf<LauncherResult>(apps[0], setting("Magnification"), apps[1])),
        ResultSection(ResultSectionKind.Contacts, contacts, total = 14),
        ResultSection(ResultSectionKind.Events, events.take(1)),
        ResultSection(ResultSectionKind.Photos, photos, total = 48),
        ResultSection(ResultSectionKind.Files, documents.take(1)),
        ResultSection(ResultSectionKind.Web, listOf(web("ma"))),
    ),
)

/** More apps than one line of tiles, or five rows. */
@Composable
fun CardsManyAppsFixture(grid: Boolean) = CardSearch(
    query = "ma",
    grid = grid,
    sections = listOf(ResultSection(ResultSectionKind.Results, apps), ResultSection(ResultSectionKind.Web, listOf(web("ma")))),
)

/** One app, with two of its shortcuts side by side. */
@Composable
fun CardsOneAppFixture() = CardSearch(
    query = "maps",
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf(apps[0], shortcut(apps[0], "Home"), shortcut(apps[0], "Work"))),
        ResultSection(ResultSectionKind.Web, listOf(web("maps"))),
    ),
)

private val phone = app("Phone", 0)
private val addressBook = app("Contacts", 2)

/** A person two apps have a shortcut to, over their own contact: Enter opens the first shortcut, the lit row. */
@Composable
fun CardsLitShortcutFixture(dark: Boolean) = CardSearch(
    query = "maya",
    dark = dark,
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf(shortcut(phone, "Maya Patel"), shortcut(addressBook, "Maya at work"))),
        ResultSection(ResultSectionKind.Contacts, contacts.take(1)),
        ResultSection(ResultSectionKind.Web, listOf(web("maya"))),
    ),
)

@Composable
fun CardsPersonFixture() = CardSearch(
    query = "maya",
    sections = listOf(
        ResultSection(ResultSectionKind.Contacts, contacts.take(1)),
        ResultSection(ResultSectionKind.Events, events),
        ResultSection(ResultSectionKind.Web, listOf(web("maya"))),
    ),
)

/** Notes from the sibling app, one of them a title alone, and the action that starts another. */
@Composable
fun CardsNotesFixture(dark: Boolean) = CardSearch(
    query = "market",
    dark = dark,
    filters = SearchFilters.fromDefaults(emptySet(), hasNotes = true),
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf(apps[3])),
        ResultSection(
            ResultSectionKind.Notes,
            listOf(
                NoteResult("com.example.notes", "1", "Market list", "Bread, tomatoes and a bunch of coriander"),
                NoteResult("com.example.notes", "2", "Weekend", "Walk to the farmers' market before ten"),
                NoteResult("com.example.notes", "3", "Marketing ideas", null),
            ),
        ),
        ResultSection(
            ResultSectionKind.QuickActions,
            listOf(QuickActionResult(QuickAction.NewNote("com.example.notes", "market"), "market"), QuickActionResult(QuickAction.ShowOnMap("market"), "market")),
        ),
        ResultSection(ResultSectionKind.Web, listOf(web("market"))),
    ),
)

/** Photos lead, so one of them is what Enter opens; [loaded] false is before any thumbnail came. */
@Composable
fun CardsPhotosFixture(count: Int = 5, loaded: Boolean = true, shareMore: Boolean = false) = CardSearch(
    query = "ma",
    rowIcons = if (loaded) icons else noIcons,
    onShareMorePhotos = if (shareMore) ({}) else null,
    sections = listOf(ResultSection(ResultSectionKind.Photos, photos.take(count)), ResultSection(ResultSectionKind.Web, listOf(web("ma")))),
)

/** Only the Files filter on. */
@Composable
fun CardsFilesOnlyFixture() = CardSearch(
    query = "ma",
    filters = picked(ResultFilter.Files),
    sections = listOf(ResultSection(ResultSectionKind.Photos, photos), ResultSection(ResultSectionKind.Files, documents + recordings)),
)

@Composable
fun CardsDocumentsFixture() = CardSearch(
    query = "ma",
    sections = listOf(ResultSection(ResultSectionKind.Files, documents, total = 6), ResultSection(ResultSectionKind.Web, listOf(web("ma")))),
)

/** Playing its first recording, the lit one. */
private object PlayingPreview : AudioPreview {
    override val playingUri: String? get() = recordings.first().file.contentUri
    override val positionMs: Long get() = 72_000
    override val durationMs: Long get() = 184_000
    override fun toggle(uri: String) = Unit
    override fun stop() = Unit
}

@Composable
fun CardsAudioFixture() = CompositionLocalProvider(LocalAudioPreview provides PlayingPreview) {
    CardSearch(
        query = "ma",
        sections = listOf(ResultSection(ResultSectionKind.Files, recordings), ResultSection(ResultSectionKind.Web, listOf(web("ma")))),
    )
}

@Composable
fun CardsOnlineFixture() = CardSearch(
    query = "maple",
    sections = listOf(
        ResultSection(ResultSectionKind.Articles, listOf(article)),
        ResultSection(ResultSectionKind.Websites, listOf(website)),
        ResultSection(ResultSectionKind.Web, listOf(web("maple"))),
    ),
)

@Composable
fun CardsAccessFixture() = CardSearch(
    query = "ma",
    sections = listOf(
        ResultSection(ResultSectionKind.Results, apps.take(2)),
        ResultSection(ResultSectionKind.Contacts, listOf(AccessResult(listOf(RequiredAccess.Contacts, RequiredAccess.Media)))),
        ResultSection(ResultSectionKind.Web, listOf(web("ma"))),
    ),
)

/** Nothing on the phone matches; [filtered] with only the Files filter on. */
@Composable
fun CardsNoMatchFixture(filtered: Boolean) = CardSearch(
    query = "zzz",
    filters = if (filtered) picked(ResultFilter.Files) else SearchFilters.fromDefaults(emptySet()),
    sections = listOf(
        ResultSection(
            ResultSectionKind.Web,
            listOf(
                web("zzz"),
                QuickActionResult(QuickAction.ShowOnMap("zzz"), "zzz"),
                QuickActionResult(QuickAction.SearchInApp("com.example.store", "Play Store", "zzz"), "zzz"),
            ),
        ),
    ),
)
