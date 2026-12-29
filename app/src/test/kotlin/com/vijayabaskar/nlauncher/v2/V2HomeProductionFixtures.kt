package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.os.UserHandle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.ui.home.EditCardScale
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.icons.IconPainter
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.iconStyleFor
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.pinning.PinConfirmSheet
import com.vijayabaskar.nlauncher.pinning.PinKind
import com.vijayabaskar.nlauncher.pinning.PinOffer
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.theme.V2BackdropLayer
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.Surface
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.home.HomeIcons
import com.vijayabaskar.nlauncher.ui.home.HomeNotices
import com.vijayabaskar.nlauncher.ui.home.HomeScreen
import com.vijayabaskar.nlauncher.ui.home.LocalPinnedClock
import com.vijayabaskar.nlauncher.ui.home.WallpaperDimLayer
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.activeGestureActions
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

private val FolderLabels = listOf(
    "Mail", "Calendar", "Notes", "Drive", "Docs", "Sheets", "Slack", "Zoom", "Maps", "Keep",
)
private val ExtraLabels = listOf("Chrome", "Files", "Messages", "Phone", "Camera")
private val AllLabels = FolderLabels + ExtraLabels

internal val ProdApps: Map<String, InstalledApp> = AllLabels.associateWith { label ->
    val packageName = "com.android." + label.lowercase()
    InstalledApp(
        component = ComponentName(packageName, packageName + ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = label,
    )
}.mapValues { (_, app) -> app }.let { byLabel ->
    byLabel.values.associateBy { app -> app.id }
}

private fun app(label: String): InstalledApp = ProdApps.values.first { it.label == label }

/** Themed icons as a real device draws them, through the launcher's own painter. */
private fun prodIcons(style: IconStyle, onCard: HomeIcons? = null): HomeIcons = HomeIcons(
    cached = { app, sizePx -> prodIcon(app.label, style, sizePx) },
    lastShown = { null },
    load = { _, _ -> null },
    onCard = onCard,
)

/** The themed icon style the launcher derives from the theme it draws in. */
@Composable
internal fun fixtureIconStyle(onCard: Boolean = false): IconStyle =
    iconStyleFor(IconSettings(themedIcons = true), LauncherTheme.colors, onCard)

private val iconCache = HashMap<Triple<String, IconStyle, Int>, ImageBitmap>()

/** An app's themed icon, painted from a glyph like an icon pack's, since the test has no installed apps. */
internal fun prodIcon(label: String, style: IconStyle, sizePx: Int): ImageBitmap = iconCache.getOrPut(Triple(label, style, sizePx)) {
    val glyph = BitmapDrawable(null, prodGlyph(label))
    IconPainter.render(IconPainter.glyphArt(glyph, style), sizePx, style.settings.shape).asImageBitmap()
}

/** Packs draw some marks small in their box and some to its edges, so the fixtures do too. */
private val GlyphReach = mapOf("Camera" to 1.5f, "Maps" to 1.1f, "Calendar" to 0.8f, "Notes" to 1.5f, "Chrome" to 1.9f, "Files" to 1f, "Messages" to 1.5f)

/** Marks drawn filled, which read heavier than the outlines beside them. */
private val SolidGlyphs = setOf("Camera", "Messages", "Mail")

internal fun prodGlyph(label: String): Bitmap {
    val size = 288
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val reach = GlyphReach[label] ?: 1.3f
    canvas.scale(reach, reach, size / 2f, size / 2f)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF000000.toInt()
        style = if (label in SolidGlyphs) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
        strokeWidth = 21f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val s = size.toFloat()
    fun draw(paint: Paint) {
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(s * x1, s * y1, s * x2, s * y2, paint)
        fun circle(cx: Float, cy: Float, r: Float) = canvas.drawCircle(s * cx, s * cy, s * r, paint)
        fun rect(l: Float, t: Float, r: Float, b: Float) = canvas.drawRect(s * l, s * t, s * r, s * b, paint)
        when (label) {
            "Maps" -> canvas.drawPath(Path().apply {
                moveTo(s * 0.28f, s * 0.22f); lineTo(s * 0.58f, s * 0.36f)
                lineTo(s * 0.42f, s * 0.56f); lineTo(s * 0.72f, s * 0.76f)
            }, paint)
            "Calendar" -> {
                rect(0.2f, 0.25f, 0.8f, 0.8f); line(0.2f, 0.42f, 0.8f, 0.42f)
                line(0.36f, 0.18f, 0.36f, 0.3f); line(0.64f, 0.18f, 0.64f, 0.3f)
            }
            "Notes" -> {
                rect(0.24f, 0.2f, 0.76f, 0.8f); line(0.34f, 0.38f, 0.66f, 0.38f)
                line(0.34f, 0.52f, 0.66f, 0.52f); line(0.34f, 0.66f, 0.56f, 0.66f)
            }
            "Camera" -> {
                rect(0.18f, 0.3f, 0.82f, 0.76f); circle(0.5f, 0.53f, 0.14f)
                line(0.36f, 0.3f, 0.42f, 0.22f); line(0.42f, 0.22f, 0.58f, 0.22f); line(0.58f, 0.22f, 0.64f, 0.3f)
            }
            "Mail" -> {
                rect(0.18f, 0.28f, 0.82f, 0.72f); line(0.18f, 0.3f, 0.5f, 0.54f); line(0.82f, 0.3f, 0.5f, 0.54f)
            }
            "Drive" -> {
                line(0.5f, 0.24f, 0.78f, 0.72f); line(0.78f, 0.72f, 0.22f, 0.72f); line(0.22f, 0.72f, 0.5f, 0.24f)
            }
            "Docs" -> {
                rect(0.28f, 0.18f, 0.72f, 0.82f); line(0.28f, 0.36f, 0.72f, 0.36f)
                line(0.38f, 0.5f, 0.62f, 0.5f); line(0.38f, 0.64f, 0.62f, 0.64f)
            }
            "Sheets" -> {
                rect(0.22f, 0.22f, 0.78f, 0.78f); line(0.22f, 0.4f, 0.78f, 0.4f)
                line(0.22f, 0.6f, 0.78f, 0.6f); line(0.5f, 0.22f, 0.5f, 0.78f)
            }
            "Slack" -> {
                line(0.36f, 0.2f, 0.36f, 0.56f); line(0.64f, 0.44f, 0.64f, 0.8f)
                line(0.2f, 0.36f, 0.56f, 0.36f); line(0.44f, 0.64f, 0.8f, 0.64f)
            }
            "Zoom" -> {
                rect(0.18f, 0.3f, 0.62f, 0.7f); line(0.62f, 0.5f, 0.82f, 0.34f); line(0.82f, 0.34f, 0.82f, 0.66f); line(0.82f, 0.66f, 0.62f, 0.5f)
            }
            "Keep" -> {
                circle(0.5f, 0.42f, 0.18f); line(0.42f, 0.62f, 0.42f, 0.78f); line(0.58f, 0.62f, 0.58f, 0.78f)
            }
            "Chrome" -> { circle(0.5f, 0.5f, 0.24f); circle(0.5f, 0.5f, 0.08f) }
            "Files" -> {
                canvas.drawPath(Path().apply {
                    moveTo(s * 0.2f, s * 0.32f); lineTo(s * 0.44f, s * 0.32f); lineTo(s * 0.52f, s * 0.42f)
                    lineTo(s * 0.8f, s * 0.42f); lineTo(s * 0.8f, s * 0.74f); lineTo(s * 0.2f, s * 0.74f); close()
                }, paint)
            }
            "Messages" -> {
                canvas.drawPath(Path().apply {
                    addRoundRect(s * 0.18f, s * 0.24f, s * 0.82f, s * 0.68f, 36f, 36f, Path.Direction.CW)
                }, paint)
                line(0.34f, 0.68f, 0.28f, 0.8f); line(0.28f, 0.8f, 0.48f, 0.68f)
            }
            "Phone" -> {
                canvas.drawPath(Path().apply {
                    moveTo(s * 0.26f, s * 0.24f); lineTo(s * 0.42f, s * 0.24f); lineTo(s * 0.46f, s * 0.42f)
                    lineTo(s * 0.38f, s * 0.5f); cubicTo(s * 0.44f, s * 0.62f, s * 0.56f, s * 0.68f, s * 0.66f, s * 0.72f)
                    lineTo(s * 0.78f, s * 0.62f); lineTo(s * 0.78f, s * 0.78f); lineTo(s * 0.26f, s * 0.76f); close()
                }, paint)
            }
            else -> circle(0.5f, 0.5f, 0.22f)
        }
    }
    draw(fill)
    return bitmap
}

private fun appTile(label: String, page: Int = 0, x: Int = 0, y: Int = 0) = HomeTile(
    kind = TileKind.App,
    page = page,
    x = x,
    y = y,
    appId = app(label).id,
)

private fun folderTile(id: String, title: String, page: Int, x: Int, y: Int, labels: List<String>) = HomeTile(
    kind = TileKind.Folder,
    page = page,
    x = x,
    y = y,
    folder = HomeFolder(id = id, title = title, appIds = labels.map { label -> app(label).id }),
)

private val ProductionLayout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false)

private fun productionHome(
    widgets: List<PlacedWidget> = emptyList(),
    layout: HomeLayout = ProductionLayout,
    extraTiles: List<HomeTile> = emptyList(),
): HomeSettings = HomeSettings(
    showClock = false,
    showMedia = true,
    mediaRow = 1,
    pageCount = 3,
    layout = layout,
    widgets = widgets + PlacedWidget(
        appWidgetId = -100,
        provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Clock),
        page = 0,
        x = 0,
        y = 0,
        spanX = layout.columns,
        spanY = 1,
    ),
    tiles = listOf(
        folderTile("work", "Work", page = 0, x = 0, y = 2, labels = FolderLabels),
        appTile("Chrome", page = 0, x = 1, y = 2),
        appTile("Files", page = 0, x = 2, y = 2),
        appTile("Messages", page = 0, x = 3, y = 2),
        appTile("Maps", page = HomeTile.DOCK_PAGE, x = 0, y = 0),
        appTile("Calendar", page = HomeTile.DOCK_PAGE, x = 1, y = 0),
        appTile("Notes", page = HomeTile.DOCK_PAGE, x = 2, y = 0),
        appTile("Camera", page = HomeTile.DOCK_PAGE, x = 3, y = 0),
    ) + extraTiles,
)

/** The app theme the production fixtures draw Home in; screenshot tests set it per run. */
internal val LocalFixtureThemeMode = staticCompositionLocalOf { ThemeMode.Dark }

/** The moment [WidestClock] shows, for screens that read the date themselves (see `LocalPinnedNow`). */
internal val FixtureNow: Instant = ZonedDateTime.of(2026, 12, 20, 12, 58, 0, 0, ZoneId.systemDefault()).toInstant()

/** The widest time the dot face draws, with an alarm set: the case that once clipped. */
private val WidestClock = ClockModel(
    time = "12:58",
    hour = 12,
    minute = 58,
    shortDate = "SUN 20 DEC",
    weekday = "Sunday",
    dayMonth = "20 December",
    alarm = "7:00",
    description = "12:58, Sunday 20 December",
)

/** Ten past ten, so the analog hands stand apart. */
private val AnalogClock = WidestClock.copy(time = "10:10", hour = 10, minute = 10, description = "10:10, Sunday 20 December")

@Composable
private fun ProductionLauncherFrame(clock: ClockModel, content: @Composable () -> Unit) {
    val dimPercent = LocalFixtureWallpaperDim.current
    val tone = fixtureTone(LocalLightWallpaper.current, LocalMixedWallpaper.current, dimPercent)
    CompositionLocalProvider(LocalPinnedClock provides clock) { HomeFrame(tone, dimPercent, content) }
}

@Composable
private fun HomeFrame(tone: WallpaperTone, dimPercent: Int, content: @Composable () -> Unit) {
    NLauncherHomeTheme(ThemeSettings(mode = LocalFixtureThemeMode.current), tone) {
        Box(Modifier.fillMaxSize()) {
            FixtureWallpaper()
            WallpaperDimLayer(dimPercent)
            Column(Modifier.fillMaxSize()) {
                V2StatusBar(modifier = Modifier.fillMaxWidth())
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                V2GestureBar(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun ProductionHome(
    openFolderId: String? = null,
    onOpenFolder: (String?) -> Unit = {},
    widgets: List<PlacedWidget> = emptyList(),
    layout: HomeLayout = ProductionLayout,
    clockFace: ClockFace = ClockFace.DotDigital,
    onHomeChanged: ((HomeSettings) -> Unit)? = null,
    notices: HomeNotices? = null,
    extraTiles: List<HomeTile> = emptyList(),
    badgeCount: (InstalledApp) -> Int = { 0 },
    shortcutLabels: List<String> = emptyList(),
    arrange: (HomeSettings) -> HomeSettings = { it },
) {
    var home by remember(widgets, layout, clockFace) {
        mutableStateOf(arrange(productionHome(widgets, layout, extraTiles).copy(clockFace = clockFace)))
    }
    val pinnedClock = if (clockFace == ClockFace.DotAnalog) AnalogClock else WidestClock
    ProductionLauncherFrame(pinnedClock) {
        val style = fixtureIconStyle()
        val cardStyle = fixtureIconStyle(onCard = true)
        val icons = remember(style, cardStyle) { prodIcons(style, onCard = prodIcons(cardStyle)) }
        HomeScreen(
            home = home,
            apps = ProdApps,
            hiddenApps = emptySet(),
            icons = icons,
            iconStyleKey = style,
            badgeCount = badgeCount,
            initialPage = 0,
            resets = 0,
            resetToFirstPage = false,
            openFolderId = openFolderId,
            gestureActions = home.activeGestureActions(Surface.Home),
            onGesture = { _, _ -> },
            onPageSettled = {},
            onOpenFolder = onOpenFolder,
            onLaunch = { _, _ -> },
            onOpenSearch = {},
            onHomeChange = { change ->
                if (onHomeChanged != null) {
                    home = change(home)
                    onHomeChanged(home)
                }
            },
            onAppInfo = {},
            onUninstall = {},
            onAddWidget = {},
            onOpenSettings = {},
            onDeleteWidget = {},
            notices = notices,
            shortcutsFor = { app ->
                shortcutLabels.map { label ->
                    AppShortcut(app.component.packageName, label, app.user, userSerial = 0L, label = label, activity = null)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The shipped Home with its clock moved from the top to the row under the apps, or resized there. */
@Composable
fun ProductionHomeClockAtFixture(x: Int, y: Int, spanX: Int, spanY: Int) {
    ProductionHome(
        arrange = { home -> home.copy(widgets = home.widgets.map { it.copy(x = x, y = y, spanX = spanX, spanY = spanY) }) },
    )
}

/** The shipped Home for the menu of an app that offers four shortcuts, one of them long. */
@Composable
fun ProductionHomeShortcutsFixture() {
    ProductionHome(shortcutLabels = listOf("Home", "Work", "Nearby restaurants open now", "Share location"))
}

/** The shipped Home with badges of one digit, of the last one and of more, on the page, a folder and the dock. */
@Composable
fun ProductionHomeBadgesFixture() {
    val counts = mapOf("Chrome" to 3, "Files" to 9, "Messages" to 120, "Maps" to 1)
    ProductionHome(badgeCount = { app -> counts[app.label] ?: 0 })
}

/** The shipped Home just after a shortcut was pinned: "Added to Home" in the Undo pill's place. */
@Composable
fun ProductionHomeNoticeFixture(fullLastRow: Boolean = false) {
    val notices = remember { HomeNotices().apply { show("Added to Home") } }
    val lastRow = ProductionLayout.rows - 1
    val tiles = if (fullLastRow) {
        listOf("Drive", "Docs", "Slack", "Phone").mapIndexed { x, label -> appTile(label, page = 0, x = x, y = lastRow) }
    } else {
        emptyList()
    }
    ProductionHome(notices = notices, extraTiles = tiles, layout = ProductionLayout.copy(showLabels = fullLastRow))
}

/**
 * The pin request's confirm sheet over the shipped Home, put together as the activity does: Home
 * in a layer that blurs while the sheet covers it, the sheet in the page theme beside it.
 */
@Composable
fun ProductionPinSheetFixture() {
    val backdrop = rememberV2BackdropState()
    val theme = ThemeSettings(mode = LocalFixtureThemeMode.current)
    // The activity's own theme, whose page scrim the backdrop dims with.
    NLauncherTheme(theme) {
    Box(Modifier.fillMaxSize()) {
        V2BackdropLayer(state = backdrop, modifier = Modifier.fillMaxSize()) { ProductionHome() }
        CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
            NLauncherTheme(theme, surface = V2Surface.Page) {
                PinConfirmSheet(
                    offer = PinOffer(
                        kind = PinKind.Shortcut,
                        label = "phos - Google Search",
                        appLabel = "Chrome Beta",
                        icon = null,
                    ),
                    onAdd = {},
                    onDismiss = {},
                )
            }
        }
    }
    }
}

/** The shipped Home composable with realistic app data: clock, grid, dock, dots and pill. */
@Composable
fun ProductionHomeFixture(clockFace: ClockFace = ClockFace.DotDigital, layout: HomeLayout = ProductionLayout) {
    ProductionHome(clockFace = clockFace, layout = layout)
}

/** The shipped Home after long-pressing empty space and choosing Edit Home, with a tile selected. */
@Composable
fun ProductionHomeEditFixture(clockFace: ClockFace = ClockFace.DotDigital) {
    ProductionHome(clockFace = clockFace)
}

/** The shipped Home with the app menu opened by long-pressing the dock's Maps tile. */
@Composable
fun ProductionHomeLongPressFixture() {
    ProductionHome()
}

/** The shipped Home with the Work folder opened by tapping its tile. */
@Composable
fun ProductionFolderOpenFixture() {
    var openFolderId by remember { mutableStateOf<String?>(null) }
    ProductionHome(openFolderId = openFolderId, onOpenFolder = { openFolderId = it })
}

/** The shipped Home with the Work folder two cells each way, apps beside it and a small folder below them. */
@Composable
fun ProductionLargeFolderFixture(showLabels: Boolean = true) {
    var openFolderId by remember { mutableStateOf<String?>(null) }
    ProductionHome(
        openFolderId = openFolderId,
        onOpenFolder = { openFolderId = it },
        layout = ProductionLayout.copy(showLabels = showLabels),
        onHomeChanged = {},
        arrange = { home -> home.copy(tiles = home.tiles.orEmpty().filter { tile -> tile.page == HomeTile.DOCK_PAGE } + LargeFolderTiles) },
    )
}

private val LargeFolderTiles = listOf(
    folderTile("work", "Work", page = 0, x = 0, y = 2, labels = FolderLabels)
        .copy(spanX = HomeTile.LARGE_FOLDER_SPAN, spanY = HomeTile.LARGE_FOLDER_SPAN),
    appTile("Chrome", page = 0, x = 2, y = 2),
    appTile("Files", page = 0, x = 3, y = 2),
    appTile("Messages", page = 0, x = 2, y = 3),
    folderTile("tools", "Tools", page = 0, x = 3, y = 3, labels = listOf("Phone", "Docs", "Sheets", "Keep")),
)

/** The shipped Home with a large 2x2 "Google" folder holding [count] apps. */
@Composable
fun ProductionLargeFolderAppsFixture(count: Int) {
    var openFolderId by remember { mutableStateOf<String?>(null) }
    ProductionHome(
        openFolderId = openFolderId,
        onOpenFolder = { openFolderId = it },
        layout = ProductionLayout.copy(showLabels = true),
        onHomeChanged = {},
        arrange = { home ->
            home.copy(
                tiles = home.tiles.orEmpty().filter { tile -> tile.page == HomeTile.DOCK_PAGE } + listOf(
                    folderTile("google", "Google", page = 0, x = 0, y = 2, labels = AllLabels.take(count))
                        .copy(spanX = HomeTile.LARGE_FOLDER_SPAN, spanY = HomeTile.LARGE_FOLDER_SPAN),
                    appTile("Chrome", page = 0, x = 2, y = 2),
                    appTile("Files", page = 0, x = 3, y = 2),
                    appTile("Messages", page = 0, x = 2, y = 3),
                    folderTile("tools", "Tools", page = 0, x = 3, y = 3, labels = listOf("Phone", "Docs", "Sheets", "Keep")),
                ),
            )
        },
    )
}

/** The shipped Home with one widget placed on page 0, for its long-press menu. */
@Composable
fun ProductionHomeWidgetFixture() {
    ProductionHome(widgets = listOf(ProductionWidget))
}

/** The shipped Home with a widget, page-0 apps and a page 1 to peek from, for a drag in flight. */
@Composable
fun ProductionHomeDragFixture() {
    ProductionHome(
        widgets = listOf(ProductionWidget),
        extraTiles = listOf(
            appTile("Camera", page = 1, x = 0, y = 0),
            appTile("Phone", page = 1, x = 0, y = 1),
        ),
    )
}

/**
 * Long-presses [fromLabel] and drags it onto [toLabel], leaving the finger down with the drag
 * and its reflow settled, for a screenshot of the held state.
 */
fun holdWidgetDrag(rule: ComposeContentTestRule, fromLabel: String, toLabel: String) {
    val from = rule.onNodeWithContentDescription(fromLabel).fetchSemanticsNode().boundsInRoot
    val press = from.topLeft + Offset(from.width * 0.15f, from.height * 0.15f)
    val start = press + Offset(30f, 30f)
    val grab = start - from.center
    rule.mainClock.autoAdvance = false
    rule.onRoot().performTouchInput { down(press) }
    repeat(50) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(16)
    }
    rule.onRoot().performTouchInput { moveTo(start) }
    repeat(30) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(16)
    }
    val target = rule.onNodeWithContentDescription(toLabel).fetchSemanticsNode().boundsInRoot
    // Slightly past the cell's middle picks the 2x2 spot with the tile as its top-left.
    rule.onRoot().performTouchInput { moveTo(target.center + grab * EditCardScale + Offset(16f, 16f)) }
    Snapshot.sendApplyNotifications()
    rule.mainClock.advanceTimeBy(16)
    // Let the reflow preview settle while the finger stays down.
    rule.mainClock.autoAdvance = true
    rule.waitForIdle()
    repeat(40) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(16)
    }
    rule.waitForIdle()
}

private val ProductionWidget = PlacedWidget(
    appWidgetId = 99,
    provider = "com.example.widget/.ClockWidget",
    heightDp = 176,
    page = 0,
    x = 1,
    y = 3,
    spanX = 2,
    spanY = 2,
)

/**
 * The shipped Home whose edits land: [onHomeChanged] sees every written settings document, so a
 * test can tell whether a tap removed anything.
 */
@Composable
fun ProductionEditableHomeFixture(
    withWidget: Boolean = false,
    layout: HomeLayout = ProductionLayout,
    widgetSpan: Int = 2,
    extraWidgets: List<PlacedWidget> = emptyList(),
    onHomeChanged: (HomeSettings) -> Unit,
) {
    ProductionHome(
        widgets = (if (withWidget) listOf(ProductionWidget.copy(spanX = widgetSpan, spanY = widgetSpan)) else emptyList()) + extraWidgets,
        layout = layout,
        onHomeChanged = onHomeChanged,
    )
}

/** Long-presses empty Home space and enters edit mode through the Home menu, selecting nothing. */
fun enterEditMode(rule: ComposeContentTestRule, emptyPoint: Offset = Offset(206f, 600f)) {
    rule.onRoot().performTouchInput { longClick(emptyPoint) }
    rule.waitForIdle()
    rule.onNodeWithText("Edit Home").performClick()
    rule.waitForIdle()
}

/** The folder tile or app tile named [label]; folders also name their app count. */
fun nodeLabel(rule: ComposeContentTestRule, label: String): SemanticsNodeInteraction {
    val exact = rule.onAllNodesWithContentDescription(label).fetchSemanticsNodes()
    if (exact.size == 1) return rule.onNodeWithContentDescription(label)
    return rule.onNodeWithContentDescription("Folder $label,", substring = true)
}

/** Taps the page's Work folder tile to open it. */
fun openWorkFolder(rule: ComposeContentTestRule) {
    nodeLabel(rule, "Work").performTouchInput { click() }
    rule.waitForIdle()
}

/** Taps the Work folder and stops its card [ms] into its way out of the tile. */
fun openWorkFolderPartWay(rule: ComposeContentTestRule, ms: Long) {
    rule.mainClock.autoAdvance = false
    nodeLabel(rule, "Work").performTouchInput { click() }
    rule.mainClock.advanceTimeBy(ms)
}

/** Taps a large folder's plate outside its icon slots, opening the folder. */
fun openLargeFolder(rule: ComposeContentTestRule, label: String) {
    nodeLabel(rule, label).performTouchInput { click(Offset(4f, 4f)) }
    rule.waitForIdle()
}

/** Taps a large Work folder's plate outside its icon slots, opening the folder. */
fun openLargeWorkFolder(rule: ComposeContentTestRule) = openLargeFolder(rule, "Work")

/** Opens a large Work folder and stops its card [ms] into its way out of the tile. */
fun openLargeWorkFolderPartWay(rule: ComposeContentTestRule, ms: Long) {
    rule.mainClock.autoAdvance = false
    nodeLabel(rule, "Work").performTouchInput { click(Offset(4f, 4f)) }
    rule.mainClock.advanceTimeBy(ms)
}

/** Opens the Work folder's resize frame through its long-press menu. */
fun openFolderResize(rule: ComposeContentTestRule) {
    openTileMenu(rule, "Work")
    rule.onNodeWithText("Resize").performClick()
    rule.waitForIdle()
}

/** Pulls the page about halfway to the next one and holds it there. */
fun holdBetweenPages(rule: ComposeContentTestRule) {
    rule.mainClock.autoAdvance = false
    rule.onRoot().performTouchInput {
        down(Offset(380f, 700f))
        repeat(8) { moveBy(Offset(-25f, 0f)) }
    }
    rule.mainClock.advanceTimeBy(300)
}

/** Long-presses empty Home space and enters edit mode through the Home menu. */
fun openEditMode(rule: ComposeContentTestRule) {
    enterEditMode(rule)
    nodeLabel(rule, "Work").performClick()
    rule.waitForIdle()
}

/** Long-presses the page's widget to open its raised menu beside it. */
fun openWidgetMenu(rule: ComposeContentTestRule) {
    rule.onNodeWithContentDescription("Widget").performTouchInput { longClick() }
    rule.waitForIdle()
}

/** Opens the page widget's resize frame through its long-press menu. */
fun openWidgetResize(rule: ComposeContentTestRule) {
    openWidgetMenu(rule)
    rule.onNodeWithText("Resize").performClick()
    rule.waitForIdle()
}

/** Opens the clock's resize frame through its long-press menu. The clock names itself with the time and date. */
fun openClockResize(rule: ComposeContentTestRule) {
    rule.onNodeWithContentDescription("20 December", substring = true).performTouchInput { longClick() }
    rule.waitForIdle()
    rule.onNodeWithText("Resize").performClick()
    rule.waitForIdle()
}

/** Long-presses the app called [label], by default the dock's Maps, to open its menu. */
fun openTileMenu(rule: ComposeContentTestRule, label: String = "Maps") {
    nodeLabel(rule, label).performTouchInput {
        down(center)
        advanceEventTime(1_000)
        // The drag detector reports its end after a tiny move; under slop it is still a long press.
        moveBy(Offset(2f, 0f), delayMillis = 50)
        up()
    }
    rule.waitForIdle()
}

/** Long-presses empty Home space at [point] to open the Home menu there. */
fun openHomeMenu(rule: ComposeContentTestRule, point: Offset = Offset(206f, 600f)) {
    rule.onRoot().performTouchInput { longClick(point) }
    rule.waitForIdle()
}

/** Enters edit mode and removes the Chrome tile with its badge, so the Undo pill shows. */
fun removeTileForUndo(rule: ComposeContentTestRule) {
    enterEditMode(rule)
    rule.onAllNodesWithContentDescription("Remove ", substring = true)[1].performClick()
    rule.waitForIdle()
}
