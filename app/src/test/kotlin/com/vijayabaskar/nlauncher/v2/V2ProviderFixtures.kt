package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.AddToHomeOutcome
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.PlaceResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.ResultActionPanel
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.WebsiteResult

// Search with what each provider kind draws, for the foundation batch's screenshots.

private fun appIcon(color: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(12f, 12f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap.asImageBitmap()
}

private val maps = AppResult(
    InstalledApp(
        component = ComponentName("com.example.maps", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Maps",
    ),
    titleHighlights = listOf(0..1),
)

private val mapsIcon = appIcon(0xFF34A853.toInt())

/** A square "photo" with a corner mark, so the row's round crop shows. */
private val photo: ImageBitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also { bitmap ->
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFFB07A57.toInt())
    canvas.drawCircle(24f, 20f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF2D6C2.toInt() })
    canvas.drawRect(0f, 34f, 48f, 48f, Paint().apply { color = 0xFF3B4A6B.toInt() })
}.asImageBitmap()

private val withPhoto = ContactResult(
    ContactItem(lookupKey = "k2", lookupUri = "content://contacts/k2", name = "Marco Rossi", emails = listOf("marco@example.com"), photoUri = "content://contacts/k2/photo"),
    titleHighlights = listOf(0..1),
)

/** A photo file, whose row shows the system's thumbnail. */
private val beachPhoto = FileResult(
    FileItem(contentUri = "content://media/external/images/media/2", name = "Maldives sunset.jpg", mimeType = "image/jpeg", detail = "3.4 MB · Yesterday 18:00"),
    titleHighlights = listOf(0..1),
)

/** A landscape "thumbnail", cropped square by the loader before the row crops it round. */
private val thumbnail: ImageBitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also { bitmap ->
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFF2E6FA8.toInt())
    canvas.drawRect(0f, 30f, 48f, 48f, Paint().apply { color = 0xFFE3C68E.toInt() })
    canvas.drawCircle(30f, 22f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5A04A.toInt() })
}.asImageBitmap()

private val icons = RowIcons(
    cached = { result, _ ->
        when (result.id) {
            maps.id -> mapsIcon
            withPhoto.id -> photo
            beachPhoto.id -> thumbnail
            else -> null
        }
    },
    lastShown = { null },
    load = { _, _ -> null },
)

private val contact = ContactResult(
    ContactItem(lookupKey = "k1", lookupUri = "content://contacts/k1", name = "Maya Patel", phones = listOf("+44 20 7946 0958")),
    titleHighlights = listOf(0..1),
)
private val event = EventResult(
    EventItem(eventId = 1, title = "Maya's birthday dinner", beginMs = 0, endMs = 0, detail = "Sat 21 Dec 19:30 · Dishoom, Covent Garden"),
    titleHighlights = listOf(0..1),
)
private val allDay = EventResult(EventItem(eventId = 2, title = "Market day", beginMs = 1, endMs = 1, allDay = true, detail = "Tomorrow"), titleHighlights = listOf(0..1))
private val file = FileResult(
    FileItem(contentUri = "content://media/1", name = "maya-passport-scan.pdf", mimeType = "application/pdf", detail = "1.2 MB · Today 09:05"),
    titleHighlights = listOf(0..1),
)
private val call = QuickActionResult(QuickAction.Call("+44 20 7946 0958"), display = "+44 20 7946 0958")
private val alarm = QuickActionResult(QuickAction.SetAlarm(hour = 6, minute = 30), display = "06:30")
private val place = PlaceResult(PlaceItem(placeId = "osm:1", name = "Marylebone Station", latitude = 51.52, longitude = -0.16, detail = "Railway station · 1.4 km"))
private val article = ArticleResult(
    ArticleItem(title = "Maya civilization", summary = "A Mesoamerican civilization of the Yucatán", url = "https://en.wikipedia.org/wiki/Maya_civilization", source = "Wikipedia"),
)
private val website = WebsiteResult(WebsiteItem(url = "https://maya.app", title = "Maya — notes that think with you", description = "maya.app"))
private val web = CommandResult(WebSearch(engineName = "Google", terms = "ma", url = "https://www.google.com/search?q=ma"))

@Composable
private fun ProviderSearch(
    query: String,
    sections: List<ResultSection>,
    imeInset: Int,
    overlay: @Composable () -> Unit = {},
) {
    // Search is a launcher surface, drawn dark in either theme, so there is no light variant to render.
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        LauncherScreen(
            query = query,
            sections = sections,
            onQueryChange = {},
            onLaunch = {},
            icons = icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = imeInset.dp,
        )
        overlay()
    }
}

/** The local sources as they ship: contacts with their quick buttons, events and files, with the keyboard down. */
private val localSections = listOf(
    ResultSection(ResultSectionKind.Results, listOf(maps)),
    ResultSection(ResultSectionKind.QuickActions, listOf(call, alarm)),
    ResultSection(ResultSectionKind.Contacts, listOf(contact, withPhoto)),
    ResultSection(ResultSectionKind.Events, listOf(event, allDay)),
    ResultSection(ResultSectionKind.Files, listOf(file, beachPhoto)),
)

@Composable
fun SearchLocalProvidersFixture() = ProviderSearch(query = "ma", sections = localSections, imeInset = 0)

/** A name that matches no app: the contact leads the list and is the Enter target, beside its buttons. */
@Composable
fun SearchContactTopHitFixture() = ProviderSearch(
    query = "maya",
    sections = listOf(
        ResultSection(ResultSectionKind.Contacts, listOf(contact, withPhoto)),
        ResultSection(ResultSectionKind.Events, listOf(event)),
        ResultSection(ResultSectionKind.Web, listOf(CommandResult(WebSearch(engineName = "Google", terms = "maya", url = "https://www.google.com/search?q=maya")))),
    ),
    imeInset = 230,
)

/** The online kinds: places, an article and a website preview, under the web search. */
@Composable
fun SearchOnlineProvidersFixture() = ProviderSearch(
    query = "ma",
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf(maps)),
        ResultSection(ResultSectionKind.Places, listOf(place)),
        ResultSection(ResultSectionKind.Articles, listOf(article)),
        ResultSection(ResultSectionKind.Websites, listOf(website)),
        ResultSection(ResultSectionKind.Web, listOf(web)),
    ),
    imeInset = 0,
)

/** Contacts and files are on but not yet allowed: their sections hold the row that asks, with the keyboard up. */
private val accessSections = listOf(
    ResultSection(ResultSectionKind.Results, listOf(maps)),
    ResultSection(ResultSectionKind.Contacts, listOf(AccessResult(SearchProviderId.Contacts, RequiredAccess.Contacts))),
    ResultSection(ResultSectionKind.Events, listOf(event)),
    ResultSection(ResultSectionKind.Files, listOf(AccessResult(SearchProviderId.Files, RequiredAccess.Media))),
    ResultSection(ResultSectionKind.Web, listOf(web)),
)

@Composable
fun SearchAccessRowFixture() = ProviderSearch(query = "ma", sections = accessSections, imeInset = 230)

/** A contact's long press: Open, then Call, Message and Email for a contact with a number and an address. */
@Composable
fun ContactActionPanelFixture() = ProviderSearch(query = "ma", sections = localSections, imeInset = 0) {
    ResultActionPanel(
        result = ContactResult(contact.contact.copy(emails = listOf("maya@example.com"))),
        isFavorite = false,
        isOnHome = false,
        tags = emptyList(),
        loadSystemFlags = { null },
        icons = icons,
        iconStyleKey = 0,
        onOpen = {},
        onSetFavorite = { _, _ -> },
        onAddToHome = { AddToHomeOutcome.Added },
        onSaveTags = { _, _ -> },
        onCustomize = {},
        onHide = {},
        onAppInfo = { true },
        onUninstall = { true },
        onDismiss = {},
    )
}
