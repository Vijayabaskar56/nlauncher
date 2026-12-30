package com.vijayabaskar.nlauncher.ui.home

import android.content.ComponentName
import android.os.UserHandle
import android.provider.Settings
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalWidgetLanding
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetLanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.math.abs

/** Picking up, moving, dropping and removing real items on the whole Home screen, with a real finger. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeDragTest {
    @get:Rule
    val rule = createComposeRule()

    private val chrome = app("Chrome")
    private val maps = app("Maps")
    private val files = app("Files")
    private val mail = app("Mail")
    private val notes = app("Notes")

    /** An icon on a round plate of its own, as the painter draws one. */
    private val icon = ImageBitmap(64, 64).also { bitmap ->
        Canvas(bitmap).drawCircle(Offset(32f, 32f), 32f, Paint().apply { color = Color.Magenta })
    }

    private var home by mutableStateOf(HomeSettings())
    private var openFolder by mutableStateOf<String?>(null)
    private var shown by mutableStateOf(true)
    private var wallpaper = Color.White
    private var changes = 0
    private var homePresses by mutableStateOf(0)
    private lateinit var inputMode: InputModeManager
    private lateinit var back: OnBackPressedDispatcher
    private val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private val haptics = mutableListOf<HapticFeedbackType>()
    private val launched = mutableListOf<String>()
    private var launchedFrom: Rect? = null
    private val uninstalled = mutableListOf<String>()
    private var chromeOnHome by mutableStateOf(chrome)

    /** While true a change waits in [unstored], as it does while the settings file is written. */
    private var storeIsSlow = false
    private val unstored = mutableListOf<(HomeSettings) -> HomeSettings>()
    private val landing = WidgetLanding()

    /** Every widget id given back to the system, and whether Home still kept the widget then. */
    private val freed = mutableListOf<Pair<Int, Boolean>>()

    private fun app(label: String): InstalledApp = InstalledApp(
        component = ComponentName("com.example." + label.lowercase(), "com.example." + label.lowercase() + ".Main"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = label,
    )

    private fun tile(app: InstalledApp, x: Int, y: Int = 0, page: Int = 0) =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = app.id)

    /** Chrome and a Tools folder on the page, a 2 x 2 widget below them, Maps and Files in the dock. */
    private fun homeWithEverything() = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = true),
        tiles = listOf(
            tile(chrome, x = 0),
            HomeTile(
                kind = TileKind.Folder,
                page = 0,
                x = 2,
                y = 0,
                folder = HomeFolder(id = "f", title = "Tools", appIds = listOf(mail.id, notes.id)),
            ),
            tile(maps, x = 0, page = HomeTile.DOCK_PAGE),
            tile(files, x = 1, page = HomeTile.DOCK_PAGE),
        ),
        widgets = listOf(
            PlacedWidget(
                appWidgetId = 7,
                provider = "com.example.widget/.ClockWidget",
                heightDp = 176,
                page = 0,
                x = 0,
                y = 2,
                spanX = 2,
                spanY = 2,
            ),
        ),
    )

    private fun showHome(initial: HomeSettings = homeWithEverything()) {
        home = initial
        rule.mainClock.autoAdvance = false
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                inputMode = LocalInputModeManager.current
                back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                CompositionLocalProvider(
                    LocalHapticFeedback provides feedback,
                    LocalLifecycleOwner provides owner,
                    LocalWidgetLanding provides landing,
                ) {
                    Box(Modifier.fillMaxSize().background(wallpaper))
                    if (shown) {
                        HomeScreen(
                            home = home,
                            apps = listOf(chromeOnHome, maps, files, mail, notes).associateBy { app -> app.id },
                            hiddenApps = emptySet(),
                            icons = HomeIcons(cached = { _, _ -> icon }, lastShown = { icon }, load = { _, _ -> icon }),
                            iconStyleKey = 0,
                            badgeCount = { 0 },
                            initialPage = 0,
                            resets = homePresses,
                            resetToFirstPage = homePresses > 0,
                            openFolderId = openFolder,
                            gestureActions = mapOf(HomeGesture.LongPress to GestureAction.HomeMenu),
                            onGesture = { _, _ -> },
                            onPageSettled = {},
                            onOpenFolder = { id -> openFolder = id },
                            onLaunch = { app, icon ->
                                launched += app.label
                                launchedFrom = icon
                            },
                            onOpenSearch = {},
                            onHomeChange = { transform ->
                                changes++
                                if (storeIsSlow) unstored += transform else home = transform(home)
                            },
                            onAppInfo = {},
                            onUninstall = { app -> uninstalled += app.label },
                            onAddWidget = {},
                            onOpenSettings = {},
                            onDeleteWidget = { id -> freed += id to home.widgets.any { placed -> placed.appWidgetId == id } },
                        )
                    }
                }
            }
        }
        step(100)
    }

    /** Shows what the last touch or write changed, then lets [ms] pass. */
    private fun step(ms: Long) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(ms)
    }

    private fun frame() = step(16)

    private fun boundsOf(name: String): Rect {
        val exact = rule.onAllNodesWithContentDescription(name).fetchSemanticsNodes()
        if (exact.size == 1) return exact.single().boundsInRoot
        val folder = rule.onAllNodesWithContentDescription("Folder $name, ", substring = true).fetchSemanticsNodes()
        if (folder.size == 1) return folder.single().boundsInRoot
        return rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
    }

    private fun replica(): Rect? = rule.onAllNodesWithTag("home_drag_replica", useUnmergedTree = true)
        .fetchSemanticsNodes().singleOrNull()?.boundsInRoot

    private fun press(at: Offset) {
        rule.onRoot().performTouchInput { down(at) }
    }

    private fun moveTo(at: Offset) {
        rule.onRoot().performTouchInput { moveTo(at) }
        frame()
    }

    private fun release() {
        rule.onRoot().performTouchInput { up() }
    }

    /** Holds the finger down until the long press lifts the item, and returns the first frame of its copy. */
    private fun firstLiftedFrame(): Rect {
        repeat(80) {
            frame()
            replica()?.let { bounds -> return bounds }
        }
        error("nothing was lifted")
    }

    /** Runs the settle to its end and returns where the copy was last drawn. */
    private fun lastReplica(): Rect {
        var last: Rect? = null
        repeat(120) {
            frame()
            last = replica() ?: return checkNotNull(last) { "the item cut straight to its place" }
        }
        error("the copy never landed")
    }

    private fun assertSamePlace(message: String, expected: Rect, actual: Rect, tolerance: Float = 3f) {
        assertEquals("$message: x", expected.center.x, actual.center.x, tolerance)
        assertEquals("$message: y", expected.center.y, actual.center.y, tolerance)
        assertEquals("$message: width", expected.width, actual.width, tolerance)
    }

    /** Where the finger is on the item, as a share of the item's size. */
    private fun grabShare(finger: Offset, item: Rect) =
        Offset((finger.x - item.left) / item.width, (finger.y - item.top) / item.height)

    @Test
    fun aLiftedTileStartsOnItsOwnPlaceAndTheFingerKeepsItsGrip() {
        showHome()
        val rest = boundsOf("Chrome")
        val finger = rest.topLeft + Offset(rest.width * 0.2f, rest.height * 0.3f)
        press(finger)
        val lifted = firstLiftedFrame()
        assertSamePlace("the copy starts where the tile is", rest, lifted)

        val moved = finger + Offset(70f, 160f)
        moveTo(moved)
        step(300)
        val held = checkNotNull(replica())
        val grip = grabShare(moved, held)
        assertEquals(0.2f, grip.x, 0.03f)
        assertEquals(0.3f, grip.y, 0.03f)
        assertEquals(
            "lifted by the token, on the page card's zoom",
            rest.width * EditCardScale * V2Motion.dragLiftScale,
            held.width,
            1.5f,
        )
        release()
    }

    @Test
    fun aStillLongPressOpensThePopupAndNeverTheApp() {
        showHome()
        val rest = boundsOf("Chrome")
        press(rest.center)
        firstLiftedFrame()
        release()
        assertSamePlace("the tile comes down where it was", rest, lastReplica())
        step(400)
        assertEquals("a long press is not a tap", emptyList<String>(), launched)
        rule.onNodeWithText("Edit Home").assertExists()
        assertEquals(0, changes)
    }

    @Test
    fun aTileLiftedInEditModeStartsAtThePagesZoom() {
        showHome()
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        release()
        step(400)
        rule.onNodeWithText("Edit Home").performClick()
        // Past the popup's own exit: until it is gone it takes every touch.
        step(1500)
        val zoomed = boundsOf("Chrome")
        press(zoomed.center + Offset(10f, 10f))
        assertSamePlace("the copy matches the zoomed page", zoomed, firstLiftedFrame())
        release()
    }

    @Test
    fun aRefusedWidgetGoesBackToItsOwnPlace() {
        showHome()
        val before = home
        val rest = boundsOf("Widget")
        press(rest.topLeft + Offset(20f, 20f))
        step(700)
        moveTo(rest.topLeft + Offset(60f, 60f))
        moveTo(boundsOf("Maps").center)
        release()
        assertSamePlace("a widget the dock refused", rest, lastReplica())
        assertEquals(before, home)
    }

    @Test
    fun aDockItemPutBackLandsInItsOwnSlot() {
        showHome()
        val before = home
        val rest = boundsOf("Maps")
        press(rest.center)
        firstLiftedFrame()
        moveTo(rest.center - Offset(0f, 200f))
        // Occupied: the dock takes no second item in one slot.
        moveTo(boundsOf("Files").center)
        release()
        assertSamePlace("a dock item the next slot refused", rest, lastReplica())
        assertEquals(before, home)
    }

    @Test
    fun aDroppedTileLandsOnItsNewCell() {
        showHome()
        val from = boundsOf("Chrome")
        press(from.topLeft + Offset(15f, 15f))
        firstLiftedFrame()
        moveTo(from.topLeft + Offset(60f, 60f))
        val target = boundsOf("Widget").center + Offset(200f, 0f)
        moveTo(target)
        release()
        val last = lastReplica()
        frame()
        assertSamePlace("the copy hands over to the tile", boundsOf("Chrome"), last)
        assertEquals("one write per drop", 1, changes)
    }

    @Test
    fun aMemberLetGoOverItsOpenFolderGoesBackToItsPlaceInTheCard() {
        openFolder = "f"
        showHome()
        step(800)
        val before = home
        val rest = boundsOf("Mail")
        press(rest.center)
        firstLiftedFrame()
        moveTo(rest.center + Offset(40f, 30f))
        release()
        assertSamePlace("the member goes home", rest, lastReplica())
        assertEquals(before, home)
        assertEquals("f", openFolder)
    }

    /** How many pixels in [area] show an app's icon, which this test draws in plain magenta. */
    private fun iconPixels(area: Rect): Int = countPixels(area) { color ->
        color.red > 0.9f && color.blue > 0.9f && color.green < 0.1f
    }

    private fun countPixels(area: Rect, matches: (Color) -> Boolean): Int {
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        var count = 0
        for (y in area.top.toInt().coerceAtLeast(0) until area.bottom.toInt().coerceAtMost(pixels.height)) {
            for (x in area.left.toInt().coerceAtLeast(0) until area.right.toInt().coerceAtMost(pixels.width)) {
                if (matches(pixels[x, y])) count++
            }
        }
        return count
    }

    /** Lifts the item called [name], holds it over the page's empty middle and returns its copy's bounds. */
    private fun holdInTheMiddle(name: String): Rect {
        press(boundsOf(name).center)
        firstLiftedFrame()
        moveTo(Offset(320f, 400f))
        step(400)
        return checkNotNull(replica())
    }

    @Test
    fun aLiftedFolderStillShowsItsApps() {
        showHome()
        val rest = boundsOf("Tools")
        val atRest = iconPixels(rest)
        assertTrue("the folder shows its apps at rest", atRest > 50)
        val held = holdInTheMiddle("Tools")
        val lifted = iconPixels(held)
        assertTrue("the held folder shows them too at the page card's zoom: $lifted of $atRest", lifted >= atRest * 0.7f)
        assertEquals("and its place on the page is empty", 0, iconPixels(rest))
        release()
    }

    @Test
    fun aHeldFolderMemberIsDrawnOnce() {
        openFolder = "f"
        showHome()
        step(800)
        val rest = boundsOf("Mail")
        val whole = Rect(0f, 0f, 412f, 915f)
        val before = iconPixels(whole)
        press(rest.center)
        firstLiftedFrame()
        moveTo(rest.center - Offset(0f, 90f))
        step(100)
        assertEquals("no second copy stays in the card", 0, iconPixels(rest))
        val during = iconPixels(whole)
        assertTrue("$during icon pixels while held, $before at rest", during > before * 0.8f && during < before * 1.2f)
        release()
    }

    @Test
    fun aDockItemKeepsItsLabelWhenThePagesLabelsAreOff() {
        val labelled = homeWithEverything()
        showHome(labelled.copy(layout = labelled.layout.copy(showLabels = false)))
        val held = holdInTheMiddle("Maps")
        val label = held.copy(top = held.bottom - held.height * 0.2f)
        assertTrue("the label is drawn under the held icon", countPixels(label) { color -> color.luminance() > 0.4f } > 20)
        release()
    }

    /** Home with Maps on the page too, in the second row, clear of the drop bar. */
    private fun homeWithTwoApps(): HomeSettings {
        val base = homeWithEverything()
        return base.copy(
            tiles = base.tiles.orEmpty().filter { placed -> placed.appId != maps.id } + tile(maps, x = 1, y = 1),
        )
    }

    /** Where a folder's corner would show on the app at [tile]: just past its circle, at the top left. */
    private fun plateCorner(tile: Rect): Offset {
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        val middle = tile.center.x.toInt()
        val top = (tile.top.toInt()..tile.bottom.toInt()).first { y -> pixels[middle, y].luminance() < 0.5f }
        return Offset(tile.center.x - 25f, top + 6f)
    }

    private fun brightness(at: Offset): Float = rule.onRoot().captureToImage().toPixelMap()[at.x.toInt(), at.y.toInt()].luminance()

    private fun hasPreview(): Boolean =
        rule.onAllNodesWithTag("home_drop_preview", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aTileUnderAHeldAppStaysPutAndShowsTheFolderItWouldBecome() {
        showHome(homeWithTwoApps())
        val rest = boundsOf("Maps")
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(Offset(320f, 400f))
        step(300)
        assertTrue("an empty cell lights up", hasPreview())
        // The page card has shrunk: measure the tile where it is drawn while dragging.
        val drawn = boundsOf("Maps")
        val corner = plateCorner(drawn)
        val before = brightness(corner)

        // Held low on the tile, so the copy leaves the plate's corner in view.
        moveTo(drawn.center + Offset(28f, 40f))
        step(64)
        val midway = brightness(corner)
        step(400)
        val shown = brightness(corner)
        assertTrue("the plate fades in: $before, $midway, $shown", before > midway && midway > shown)
        assertEquals("the tile makes no room", drawn, boundsOf("Maps"))
        assertTrue("a tile is not an empty cell", !hasPreview())

        moveTo(Offset(320f, 400f))
        step(400)
        assertEquals("and the plate goes when the finger leaves", before, brightness(corner), 0.005f)
        release()
        step(600)
    }

    @Test
    fun aHeldWidgetPreviewsTheReflowAndCancelPutsItAllBack() {
        showHome()
        val before = home
        val widgetRest = boundsOf("Widget")
        val chromeRest = boundsOf("Chrome")
        val pressPoint = widgetRest.topLeft + Offset(20f, 20f)
        val grab = pressPoint - widgetRest.center
        press(pressPoint)
        step(700)
        moveTo(widgetRest.topLeft + Offset(40f, 40f))
        step(400)
        val chromeDuring = boundsOf("Chrome")
        // Put the widget's middle over Chrome's cell, wherever the page card now draws it.
        moveTo(chromeDuring.center + grab * EditCardScale)
        step(500)
        val chromeMoved = boundsOf("Chrome")
        assertTrue(
            "the app under the held widget makes room: $chromeDuring -> $chromeMoved",
            (chromeMoved.center - chromeDuring.center).getDistance() > 20f,
        )
        assertTrue("the placeholder shows the widget's cell", hasPreview())

        rule.runOnUiThread { back.onBackPressed() }
        release()
        step(1200)
        assertEquals("nothing is written on cancel", before, home)
        assertSamePlace("the reflowed app springs home", chromeRest, boundsOf("Chrome"))
        assertSamePlace("the page card returns to full size", widgetRest, boundsOf("Widget"))
    }

    @Test
    fun releasingAHeldWidgetCommitsTheArrangementItPreviewed() {
        showHome()
        val widgetRest = boundsOf("Widget")
        val chromeRest = boundsOf("Chrome")
        val pressPoint = widgetRest.topLeft + Offset(20f, 20f)
        val grab = pressPoint - widgetRest.center
        press(pressPoint)
        step(700)
        moveTo(widgetRest.topLeft + Offset(40f, 40f))
        step(400)
        moveTo(boundsOf("Chrome").center + grab * EditCardScale)
        step(500)
        val chromePreview = boundsOf("Chrome")
        assertTrue("Chrome was pushed out of its cell while the widget hovered there", chromePreview != chromeRest)
        release()
        step(1500)
        val placedWidget = home.widgets.first { it.appWidgetId == 7 }
        assertEquals("the widget took the cell it previewed", 0 to 0, placedWidget.x to placedWidget.y)
        val chromeTile = home.tiles.orEmpty().first { it.appId == chrome.id }
        assertEquals("Chrome landed where the preview drew it", 0 to 2, chromeTile.x to chromeTile.y)
        assertEquals("one write per drop", 1, changes)
    }

    @Test
    fun aDragShrinksThePageIntoACardAndLetsTheNeighbourPeek() {
        val base = homeWithEverything()
        showHome(base.copy(pageCount = 2, tiles = base.tiles.orEmpty() + tile(notes, x = 0, y = 0, page = 1)))
        val toolsRest = boundsOf("Tools")
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        step(500)
        val toolsDuring = boundsOf("Tools")
        assertTrue(
            "the page card shrinks: ${toolsDuring.width} against ${toolsRest.width}",
            toolsDuring.width < toolsRest.width * 0.92f,
        )
        val neighbourDuring = rule.onAllNodesWithContentDescription("Notes").fetchSemanticsNodes()
            .map { it.boundsInRoot }.maxByOrNull { it.left }!!
        assertTrue(
            "the neighbour page peeks in from the right: $neighbourDuring",
            neighbourDuring.width > 0f && neighbourDuring.left < 412f - 10f,
        )

        rule.runOnUiThread { back.onBackPressed() }
        release()
        step(1200)
        assertSamePlace("the page card returns to full size", toolsRest, boundsOf("Tools"))
    }

    @Test
    fun resizingPreviewsTheNeighbourReflowAndCommitsIt() {
        val base = homeWithEverything()
        showHome(base.copy(tiles = base.tiles.orEmpty().filter { placed -> placed.appId != files.id } + tile(files, x = 2, y = 2)))
        val filesRest = boundsOf("Files")
        startResize()
        val rest = outline()
        dragEndEdge(column())
        step(500)
        assertEquals("nothing is written under the finger", 0, changes)
        val filesDuring = boundsOf("Files")
        assertTrue(
            "the covered app is drawn in the free cell near the widget: $filesRest -> $filesDuring",
            (filesDuring.center - filesRest.center).getDistance() > 20f,
        )
        release()
        step(600)
        assertEquals(3, widget().spanX)
        assertEquals("the app moved where the preview drew it", 2 to 1, home.tiles.orEmpty().first { it.appId == files.id }.let { it.x to it.y })
        assertEquals("nothing left the preview's place", filesDuring.left, boundsOf("Files").left, 2f)
    }

    @Test
    fun droppingAnAppOnAnAppMakesOneFolderThatPopsUpInPlace() {
        showHome(homeWithTwoApps())
        val rest = boundsOf("Maps")
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(rest.center + Offset(0f, 10f))
        step(200)
        release()
        frame()
        frame()
        val first = boundsOf("Folder")
        assertEquals("starts a little small", rest.width * EditCardScale * V2Motion.startScale, first.width, 3f)
        step(64)
        assertTrue("grows from there", boundsOf("Folder").width > first.width)
        step(1500)
        assertSamePlace("in the cell of the app it was dropped on", rest, boundsOf("Folder"))
        assertEquals(rest.width, boundsOf("Folder").width, 0.5f)
        assertEquals("one write per drop", 1, changes)
        val made = home.tiles.orEmpty().mapNotNull { placed -> placed.folder }.single { folder -> folder.id != "f" }
        assertEquals(listOf(maps.id, chrome.id), made.appIds)
        assertEquals("the copy went into the folder", null, replica())
    }

    @Test
    fun aFolderHeldOverAnAppMakesRoomAndLandsThere() {
        showHome(homeWithTwoApps())
        val before = home
        val rest = boundsOf("Maps")
        val from = boundsOf("Tools")
        press(from.center)
        firstLiftedFrame()
        moveTo(rest.center + Offset(0f, 40f))
        step(400)
        assertTrue("an occupied cell takes the folder too", hasPreview())
        val drawn = boundsOf("Maps")
        assertTrue("the app it covers makes room", drawn != rest)
        release()
        step(1500)
        assertEquals("one write per drop", 1, changes)
        assertTrue("the folder landed on the app's cell", home.tiles.orEmpty().any { tile -> tile.folder?.id == "f" && tile.x == 1 && tile.y == 1 })
        assertTrue("the app moved out of the way", home.tiles.orEmpty().any { tile -> tile.appId == maps.id && (tile.x to tile.y) != (1 to 1) })
        assertTrue("everything stays", home.tiles.orEmpty().map { it.appId ?: it.folder?.id }.toSet() == before.tiles.orEmpty().map { it.appId ?: it.folder?.id }.toSet())
    }

    private fun previewBounds(): Rect =
        rule.onNodeWithTag("home_drop_preview", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Pixels of lit dots, on a black wallpaper, in the preview's lower edge, which the held copy never covers. */
    private fun edgeDots(): Int = previewBounds().let { cell ->
        countPixels(cell.copy(top = cell.bottom - cell.height * 0.08f)) { color -> color.luminance() > 0.03f }
    }

    private fun turnAnimationsOff() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    /** An empty cell under the Tools folder, and the one after it; held so the copy rides high in the cell. */
    private val emptyCell = Offset(254f, 195f)
    private val nextCell = Offset(346f, 195f)

    @Test
    fun aDropCellIsLitInItsFirstFrameAndMovesWithTheFinger() {
        wallpaper = Color.Black
        showHome()
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(emptyCell)
        val first = previewBounds()
        val lit = edgeDots()
        assertTrue("all of it at once", lit > 0)
        step(300)
        assertEquals("and it stays as it is", lit, edgeDots())

        moveTo(nextCell)
        step(300)
        val movedPreview = previewBounds()
        assertTrue(
            "the preview moved, springing to the next cell: first=$first moved=$movedPreview",
            movedPreview.center.x > first.center.x + 20f,
        )
        assertTrue("lit at once too", edgeDots() > 0)
        assertEquals("a tick for each", 2, ticks())
        release()
    }

    @Test
    fun withAnimationsOffADropCellIsLitAtOnceAndStillTicks() {
        wallpaper = Color.Black
        turnAnimationsOff()
        showHome()
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(emptyCell)
        assertTrue("all of it in the first frame", edgeDots() > 0)
        assertEquals(1, ticks())
        release()
        frame()
        val landed = replica()
        repeat(2) { frame() }
        assertEquals("gone as soon as the move is stored", null, replica())
        landed?.let { copy -> assertSamePlace("and it never travelled", copy, boundsOf("Chrome"), tolerance = 6f) }
    }

    /** The composables of Home that ran, not skipped, during [block]. */
    @OptIn(InternalComposeTracingApi::class)
    private fun composedDuring(block: () -> Unit): List<String> {
        val ran = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress(): Boolean = true
                override fun traceEventEnd() = Unit
                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                    ran += info.substringBefore(" (").substringAfterLast('.')
                }
            },
        )
        try {
            block()
        } finally {
            Composer.setTracer(null)
        }
        return ran.filter { name -> name in setOf("HomeScreen", "HomePage", "HomeTileCell", "HomeTileFace", "Dock", "WidgetCell") }
    }

    @Test
    fun movingAHeldTileRecomposesNeitherHomeNorAnyTile() {
        showHome()
        val relabelled = composedDuring {
            home = home.copy(layout = home.layout.copy(showLabels = false))
            step(100)
        }
        assertTrue("a change that must compose tiles is counted: $relabelled", "HomeTileCell" in relabelled && "HomeScreen" in relabelled)

        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(emptyCell)
        step(400)
        assertEquals(
            "moves within a cell",
            emptyList<String>(),
            composedDuring { repeat(10) { i -> moveTo(emptyCell + Offset(i * 2f, i * 2f)) } },
        )
        assertEquals("a new cell", emptyList<String>(), composedDuring { moveTo(nextCell); step(400) })
        release()
    }

    private fun ticks(): Int = haptics.count { kind -> kind == HapticFeedbackType.SegmentTick }

    @Test
    fun eachNewTargetTicksOnceAndARefusedOneNever() {
        showHome(homeWithTwoApps())
        press(boundsOf("Tools").center)
        firstLiftedFrame()
        moveTo(boundsOf("Tools").center + Offset(4f, 4f))
        assertEquals("its own place is no target", 0, ticks())
        repeat(6) { i -> moveTo(emptyCell + Offset(i * 3f, i * 2f)) }
        assertEquals("one cell, one tick", 1, ticks())
        moveTo(boundsOf("Maps").center)
        assertEquals("a folder on an app reflows it too", 2, ticks())
        moveTo(nextCell)
        assertEquals(3, ticks())
        release()
        step(1200)

        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(boundsOf("Maps").center)
        assertEquals("an app on an app makes a folder", 4, ticks())
        release()
    }

    /** The Tools folder with a third member, so taking one out leaves a folder, held open. */
    private fun showOpenFolder() {
        val base = homeWithEverything()
        openFolder = "f"
        showHome(
            base.copy(
                tiles = base.tiles.orEmpty().filter { placed -> placed.appId != maps.id }.map { placed ->
                    placed.folder?.let { folder -> placed.copy(folder = folder.copy(appIds = folder.appIds + maps.id)) } ?: placed
                },
            ),
        )
        step(800)
    }

    @Test
    fun aStillLongPressOnAFolderMemberOpensItsPopupBesideIt() {
        showOpenFolder()
        val rest = boundsOf("Mail")
        press(rest.center)
        firstLiftedFrame()
        release()
        step(600)
        assertEquals("a long press is not a tap", emptyList<String>(), launched)
        assertEquals("the folder stays open", "f", openFolder)
        val popup = rule.onNodeWithTag("home_item_popup").fetchSemanticsNode().boundsInRoot
        assertTrue("right above the member: $popup over $rest", popup.bottom <= rest.top && rest.top - popup.bottom < 24f)
        rule.onNodeWithText("App info").assertExists()
        rule.onNodeWithText("Edit Home").assertDoesNotExist()

        rule.onNodeWithText("Remove from folder").performClick()
        step(1500)
        rule.onNodeWithTag("home_item_popup").assertDoesNotExist()
        val folder = home.tiles.orEmpty().firstNotNullOf { placed -> placed.folder }
        assertEquals(listOf(notes.id, maps.id), folder.appIds)
        assertEquals("the folder stays open for the next one", "f", openFolder)
        rule.onNodeWithContentDescription("Mail").assertDoesNotExist()
    }

    @Test
    fun takingTheSecondLastMemberOutClosesTheFolderAndKeepsTheOther() {
        openFolder = "f"
        showHome()
        step(800)
        press(boundsOf("Mail").center)
        firstLiftedFrame()
        release()
        step(600)
        rule.onNodeWithText("Remove from folder").performClick()
        step(1500)
        assertEquals(null, openFolder)
        assertTrue("Notes takes the folder's cell", home.tiles.orEmpty().any { placed -> placed.appId == notes.id && placed.x == 2 })
        rule.onNodeWithTag("home_item_popup").assertDoesNotExist()
    }

    @Test
    fun aHeldWidgetsMenuSitsOffItsPlaceAndNotItsRisenSize() {
        showHome()
        val rest = boundsOf("Widget")
        press(rest.topLeft + Offset(20f, 20f))
        step(700)
        release()
        step(600)
        val popup = rule.onNodeWithTag("home_item_popup").fetchSemanticsNode().boundsInRoot
        assertEquals("one gap above the widget", 8f, rest.top - popup.bottom, 1f)
    }

    private fun count(kind: HapticFeedbackType): Int = haptics.count { played -> played == kind }

    @Test
    fun aRefusedDropRejectsAndAPutBackOneLands() {
        showHome()
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        // A taken dock slot takes nothing.
        moveTo(boundsOf("Maps").center)
        release()
        assertEquals("an app cannot go on a taken dock slot", 1, count(HapticFeedbackType.Reject))
        assertEquals(0, count(HapticFeedbackType.Confirm))
        lastReplica()

        val rest = boundsOf("Chrome")
        press(rest.center)
        firstLiftedFrame()
        moveTo(emptyCell)
        moveTo(rest.center + Offset(6f, 6f))
        release()
        assertEquals("back on its own place is no refusal", 1, count(HapticFeedbackType.Reject))
        assertEquals("it lands", 1, count(HapticFeedbackType.Confirm))
        assertEquals(0, changes)
    }

    @Test
    fun theDropBarWaitsForAMoveAndEveryTargetInItAnswers() {
        showHome()
        val rest = boundsOf("Chrome")
        press(rest.center)
        firstLiftedFrame()
        step(400)
        rule.onNodeWithText("Remove").assertDoesNotExist()
        moveTo(emptyCell)
        step(400)
        val remove = rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val info = rule.onNodeWithText("App info", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        moveTo(remove.center)
        assertEquals(1, count(HapticFeedbackType.GestureThresholdActivate))
        moveTo(info.center)
        assertEquals("App info answers like Remove", 2, count(HapticFeedbackType.GestureThresholdActivate))
        release()
        assertEquals("and letting go there refuses nothing", 0, count(HapticFeedbackType.Reject))
    }

    @Test
    fun aPillsLabelAndFillChangeTogether() {
        showHome()
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(emptyCell)
        step(400)
        val pill = rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        fun fill() = brightness(Offset(pill.left + 8f, pill.center.y))
        // The label is whatever in the pill differs most from its fill.
        fun contrast(): Float {
            val pixels = rule.onRoot().captureToImage().toPixelMap()
            val row = (pill.left.toInt() + 14 until pill.right.toInt() - 14).flatMap { x ->
                (pill.center.y.toInt() - 5..pill.center.y.toInt() + 5).map { y -> pixels[x, y].luminance() }
            }
            val base = fill()
            return row.maxBy { value -> abs(value - base) } - base
        }
        val fillAtRest = fill()
        assertTrue("light text on a dark pill", contrast() > 0.4f)
        // Straight up from below, so the held copy stays clear of the pill.
        moveTo(Offset(pill.center.x, pill.bottom - 2f))
        step(32)
        val midway = fill()
        step(300)
        val filled = fill()
        assertTrue("the fill fades: $fillAtRest, $midway, $filled", fillAtRest < midway && midway < filled)
        assertTrue("dark text on the filled pill", contrast() < -0.4f)
        release()
    }

    @Test
    fun holdingAnItemAtTheEdgeTurnsThePageWithOneThreshold() {
        showHome(homeWithEverything().copy(pageCount = 2))
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(Offset(320f, 400f))
        moveTo(Offset(408f, 400f))
        val before = count(HapticFeedbackType.GestureThresholdActivate)
        // The dwell is timed on the system clock, which the compose clock does not move.
        repeat(16) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(50))
            step(50)
        }
        rule.onNodeWithContentDescription("Page 2 of 2").assertExists()
        assertEquals(before + 1, count(HapticFeedbackType.GestureThresholdActivate))
        release()
    }

    @Test
    fun lettingGoWhileThePageTurnsDropsOnTheComingPage() {
        dropChromeOnTheTurningPage(homeWithEverything().copy(pageCount = 2))
    }

    @Test
    fun lettingGoWhileANewPageComesInKeepsThatPage() {
        dropChromeOnTheTurningPage(homeWithEverything())
    }

    /** Holds Chrome at the right edge of page 1 of [before] and lets go as soon as the page starts to turn. */
    private fun dropChromeOnTheTurningPage(before: HomeSettings) {
        showHome(before)
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        moveTo(Offset(320f, 400f))
        moveTo(Offset(408f, 400f))
        repeat(40) {
            if (count(HapticFeedbackType.GestureThresholdActivate) == 0) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(50))
                step(16)
            }
        }
        assertEquals("the page is on its way", 1, count(HapticFeedbackType.GestureThresholdActivate))
        release()
        step(2000)
        assertEquals("one write per drop", 1, changes)
        val landed = home.tiles.orEmpty().single { placed -> placed.appId == chrome.id }
        assertEquals("on the page that came in", 1, landed.page)
        assertEquals(2, home.pageCount)
        assertEquals("the rest stays", before.tiles.orEmpty().drop(1).toSet(), (home.tiles.orEmpty() - landed).toSet())
        assertEquals(before.widgets, home.widgets)
        assertEquals(null, replica())
        assertOnPage(2, of = 2)
    }

    @Test
    fun withAnimationsOffADroppedAppNeverShowsAtItsOldPlaceAgain() {
        turnAnimationsOff()
        showHome()
        val rest = boundsOf("Chrome")
        press(rest.center)
        firstLiftedFrame()
        moveTo(nextCell)
        step(100)
        storeIsSlow = true
        release()
        repeat(4) { frame() }
        assertEquals("the change is on its way", 1, unstored.size)
        val waiting = checkNotNull(replica()) { "the copy went before the move was stored" }
        assertTrue("it already lies in the new place", waiting.center.x > rest.center.x + rest.width / 2f)
        home = unstored.single()(home)
        repeat(3) { frame() }
        assertEquals(null, replica())
        assertSamePlace("the tile took over", waiting, boundsOf("Chrome"), tolerance = 6f)
    }

    /** Opens [name]'s popup with a still long press and picks [action], leaving the removal at its first frame. */
    private fun removeFromPopup(name: String, action: String = "Remove") {
        // Near the corner: the middle of a widget is its own content's to press.
        press(boundsOf(name).topLeft + Offset(20f, 20f))
        step(700)
        release()
        step(600)
        haptics.clear()
        rule.onNodeWithText(action).performClick()
        frame()
    }

    private fun tapUndo() {
        rule.onNodeWithText("Undo").performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun onHome(app: InstalledApp): Boolean = home.tiles.orEmpty().any { placed -> placed.appId == app.id }

    @Test
    fun aRemovedTileIsGoneOnTheTapWithUndoOffered() {
        showHome()
        removeFromPopup("Chrome")
        assertEquals("written on the tap", 1, changes)
        assertTrue(!onHome(chrome))
        rule.onNodeWithContentDescription("Chrome").assertDoesNotExist()
        rule.onNodeWithText("Removed Chrome").assertExists()
        step(1000)
        rule.onNodeWithText("Undo").assertExists()
        step(4000)
        rule.onNodeWithText("Undo").assertDoesNotExist()
        assertEquals(1, changes)
    }

    @Test
    fun aRemovedTileTakesNoTouchWhileItsWriteIsOnItsWay() {
        showHome()
        val before = home
        val rest = boundsOf("Chrome")
        storeIsSlow = true
        removeFromPopup("Chrome")
        rule.onNodeWithContentDescription("Chrome").assertIsNotDisplayed()
        // Past the popup's own exit, and well within the wait for the write.
        step(250)
        tap(rest.center)
        frame()
        assertEquals("nothing is there to launch", emptyList<String>(), launched)
        assertEquals("one removal", 1, unstored.size)

        // Undone before the removal has even landed: it comes back exactly where it was.
        tapUndo()
        frame()
        assertEquals(1, count(HapticFeedbackType.Confirm))
        for (write in unstored) home = write(home)
        step(1500)
        assertEquals(before.tiles.orEmpty().toSet(), home.tiles.orEmpty().toSet())
        assertEquals(rest, boundsOf("Chrome"))
    }

    @Test
    fun aSecondTapOnTheBadgeRemovesNothingMore() {
        showHome()
        enterEditMode()
        val badge = rule.onNodeWithContentDescription("Remove Chrome").fetchSemanticsNode().boundsInRoot.center
        storeIsSlow = true
        tap(badge)
        frame()
        tap(badge)
        frame()
        assertEquals("one removal", 1, unstored.size)
    }

    @Test
    fun undoBringsTheItemBackInItsPlace() {
        showHome()
        val before = home
        val rest = boundsOf("Chrome")
        removeFromPopup("Chrome")
        step(1000)
        tapUndo()
        frame()
        val first = boundsOf("Chrome")
        assertTrue("starts a little small, was ${first.width}", first.width < rest.width * 0.97f)
        assertEquals("in its own place", rest.center.x, first.center.x, 1f)
        assertEquals("it landed", 1, count(HapticFeedbackType.Confirm))
        step(1500)
        assertEquals(rest, boundsOf("Chrome"))
        assertEquals(before.tiles.orEmpty().toSet(), home.tiles.orEmpty().toSet())
    }

    @Test
    fun aSecondRemovalFinishesTheFirstBeforeItsWidgetIdIsFreed() {
        showHome()
        removeFromPopup("Widget")
        step(1000)
        assertEquals("Undo can still bring it back", emptyList<Pair<Int, Boolean>>(), freed)
        removeFromPopup("Chrome")
        assertEquals("freed once, and only after Home let go of it", listOf(7 to false), freed)
        step(48)
        tapUndo()
        step(1500)
        assertTrue("Undo is for the last one", onHome(chrome))
        assertEquals(emptyList<PlacedWidget>(), home.widgets)
    }

    @Test
    fun leavingHomeClosesTheUndoWindowAndFreesTheWidgetsId() {
        showHome()
        removeFromPopup("Widget")
        assertEquals(1, changes)
        assertEquals(emptyList<PlacedWidget>(), home.widgets)
        assertEquals("Undo can still bring it back", emptyList<Pair<Int, Boolean>>(), freed)
        shown = false
        step(200)
        assertEquals(1, changes)
        assertEquals(listOf(7 to false), freed)
    }

    @Test
    fun undoWithNoRoomLeftSaysSo() {
        showHome()
        removeFromPopup("Chrome")
        step(1000)
        // Something else took every cell meanwhile.
        home = home.copy(
            pageCount = HomeSettings.MAX_PAGES,
            tiles = emptyList(),
            widgets = List(HomeSettings.MAX_PAGES) { page ->
                home.widgets.first().copy(appWidgetId = 100 + page, page = page, x = 0, y = 0, spanX = 4, spanY = 5)
            },
        )
        val full = home
        step(100)
        tapUndo()
        step(400)
        rule.onNodeWithText("No room on Home").assertExists()
        rule.onNodeWithText("Undo").assertDoesNotExist()
        assertEquals(1, count(HapticFeedbackType.Reject))
        assertEquals(full, home)
        step(4000)
        rule.onNodeWithText("No room on Home").assertDoesNotExist()
    }

    @Test
    fun withAnimationsOffARemovalAndItsUndoAreInstant() {
        turnAnimationsOff()
        showHome()
        val rest = boundsOf("Chrome")
        removeFromPopup("Chrome")
        assertEquals(1, changes)
        rule.onNodeWithContentDescription("Chrome").assertDoesNotExist()
        tapUndo()
        frame()
        frame()
        assertEquals(rest, boundsOf("Chrome"))
        rule.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun aMemberTakenOutOfItsFolderIsGoneOnTheTapToo() {
        showOpenFolder()
        removeFromPopup("Mail", action = "Remove from folder")
        assertEquals(1, changes)
        rule.onNodeWithContentDescription("Mail").assertDoesNotExist()
        rule.onNodeWithText("Removed Mail").assertExists()
    }

    @Test
    fun undoPutsAMemberBackIntoItsOpenFolder() {
        showOpenFolder()
        val before = home
        val rest = boundsOf("Mail")
        removeFromPopup("Mail", action = "Remove from folder")
        rule.onNodeWithText("Removed Mail").assertExists()
        step(1000)
        assertTrue("it left", home != before)
        tapUndo()
        frame()
        val first = boundsOf("Mail")
        assertTrue("it starts a little small, was ${first.width}", first.width < rest.width * 0.97f)
        assertEquals("it landed", 1, count(HapticFeedbackType.Confirm))
        step(1500)
        assertEquals(before.tiles.orEmpty().toSet(), home.tiles.orEmpty().toSet())
        assertEquals(rest, boundsOf("Mail"))
        assertTrue("and shows its icon", iconPixels(rest) > 0)
    }

    @Test
    fun undoMakesAFolderThatDissolvedAgain() {
        openFolder = "f"
        showHome()
        step(800)
        val before = home
        removeFromPopup("Mail", action = "Remove from folder")
        step(1000)
        assertEquals("one app is no folder", null, openFolder)
        assertTrue(home.tiles.orEmpty().none { placed -> placed.folder != null })
        tapUndo()
        step(48)
        val midway = boundsOf("Tools").width
        step(1500)
        assertEquals(before.tiles.orEmpty().toSet(), home.tiles.orEmpty().toSet())
        assertTrue("the folder is what comes back: $midway", midway < boundsOf("Tools").width)
        rule.onNodeWithContentDescription("Notes").assertDoesNotExist()
    }

    /** Opens the Home menu over an empty cell and picks [action]. */
    private fun pickFromHomeMenu(action: String) {
        press(nextCell)
        step(700)
        release()
        step(600)
        rule.onNodeWithText(action).performClick()
        frame()
    }

    private fun tap(at: Offset) = rule.onRoot().performTouchInput { click(at) }

    private fun openPopup(name: String) {
        press(boundsOf(name).topLeft + Offset(20f, 20f))
        step(700)
        release()
        step(600)
    }

    private fun enterEditMode() {
        pickFromHomeMenu("Edit Home")
        step(1500)
    }

    @Test
    fun uninstallComesLastInThePopup() {
        showHome()
        openPopup("Chrome")
        fun left(action: String) = rule.onNodeWithText(action).fetchSemanticsNode().boundsInRoot.left
        val order = listOf("App info", "Edit Home", "Remove", "Uninstall").map(::left)
        assertEquals("in reading order", order.sorted(), order)
        rule.onNodeWithText("Uninstall").performClick()
        assertEquals(listOf("Chrome"), uninstalled)
        assertEquals("the system asks first, so Home keeps the tile", 0, changes)
    }

    @Test
    fun aSystemAppOffersOnlyWhatTheSystemAllows() {
        chromeOnHome = chrome.copy(isSystemApp = true)
        showHome()
        openPopup("Chrome")
        rule.onNodeWithText("Remove").assertExists()
        rule.onNodeWithText("Uninstall").assertDoesNotExist()
        tap(nextCell)
        step(600)
        chromeOnHome = chrome.copy(isSystemApp = true, isUpdatedSystemApp = true)
        openPopup("Chrome")
        rule.onNodeWithText("Uninstall updates").assertExists()
    }

    @Test
    fun homeAnswersAgainWhileThePopupLeaves() {
        showHome()
        openPopup("Chrome")
        val action = rule.onNodeWithText("Remove").fetchSemanticsNode().boundsInRoot.center
        tap(nextCell)
        frame()
        rule.onNodeWithTag("home_item_popup").assertExists()
        tap(action)
        step(16)
        assertEquals("a popup on its way out runs nothing", 0, changes)
        tap(boundsOf("Maps").center)
        assertEquals(listOf("Maps"), launched)
    }

    @Test
    fun inEditModeATapSelectsATileAndOpensItsPopupBesideIt() {
        showHome()
        enterEditMode()
        val tile = boundsOf("Chrome")
        tap(tile.center)
        step(600)
        val popup = rule.onNodeWithTag("home_item_popup").fetchSemanticsNode().boundsInRoot
        assertTrue("off the zoomed tile: $popup, $tile", popup.top >= tile.bottom || popup.bottom <= tile.top)
        rule.onNodeWithText("App info").assertExists()
        rule.onNodeWithText("Edit Home").assertDoesNotExist()
        assertEquals("a tap in edit mode launches nothing", emptyList<String>(), launched)
    }

    @Test
    fun inEditModeAStillLongPressOpensThePopupToo() {
        showHome()
        enterEditMode()
        // The middle: a corner holds the badge.
        press(boundsOf("Chrome").center)
        firstLiftedFrame()
        release()
        step(600)
        rule.onNodeWithTag("home_item_popup").assertExists()
        rule.onNodeWithText("Edit Home").assertDoesNotExist()
    }

    @Test
    fun theDockIsEditedLikeThePage() {
        showHome()
        enterEditMode()
        val maps = boundsOf("Maps")
        tap(maps.center)
        step(600)
        rule.onNodeWithTag("home_item_popup").assertExists()
        assertEquals(emptyList<String>(), launched)
        tap(nextCell)
        step(1500)

        val badges = rule.onAllNodesWithContentDescription("Remove ", substring = true)
        val nearest = badges.fetchSemanticsNodes().withIndex()
            .minBy { (_, badge) -> (badge.boundsInRoot.center - maps.topLeft).getDistance() }.index
        badges[nearest].performClick()
        step(1500)
        assertTrue("its badge takes it off the dock", home.tiles.orEmpty().none { placed -> placed.appId == this.maps.id })
        val undo = rule.onNodeWithText("Undo").fetchSemanticsNode().boundsInRoot
        val dockBadges = badges.fetchSemanticsNodes().map { badge -> badge.boundsInRoot }.filter { badge -> badge.top > undo.top }
        assertTrue("Files keeps its badge", dockBadges.isNotEmpty())
        assertTrue("the pill stands clear of the dock's badges", dockBadges.all { badge -> badge.top >= undo.bottom })
    }

    @Test
    fun inEditModeAWidgetIsPickedAndMovedButNeverUsed() {
        showHome()
        enterEditMode()
        val rest = boundsOf("Widget")
        tap(rest.center)
        step(600)
        rule.onNodeWithTag("home_item_popup").assertExists()
        tap(nextCell)
        step(1500)

        val finger = boundsOf("Widget").center
        press(finger)
        step(700)
        moveTo(finger + Offset(0f, 40f))
        moveTo(finger + Offset(0f, 80f))
        assertTrue("a long press still picks it up", replica() != null)
        release()
    }

    private fun cardShown(): Boolean = rule.onAllNodesWithTag("folder_card").fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aFolderGrowsOutOfItsTileAndItsAppsAnswerMeanwhile() {
        showHome()
        tap(boundsOf("Tools").center)
        frame()
        val first = boundsOf("Mail")
        val icon = Rect(first.center - Offset(4f, 20f), first.center + Offset(4f, 0f))
        step(32)
        assertEquals("still on its way", 0, iconPixels(icon))
        tap(first.center)
        assertEquals(listOf("Mail"), launched)

        frame()
        tap(boundsOf("Tools").center)
        step(600)
        assertEquals("laid out in its place from the first frame", first, boundsOf("Mail"))
        assertTrue("and all there", iconPixels(icon) > 0)
    }

    @Test
    fun aFoldersAppsLeaveItsTileAndComeBackToIt() {
        showHome()
        val tile = boundsOf("Tools")
        val atRest = iconPixels(tile)
        assertTrue("the tile shows its apps", atRest > 0)
        tap(tile.center)
        step(600)
        assertEquals("they are in the card, and nowhere else", 0, iconPixels(tile))

        rule.runOnUiThread { back.onBackPressed() }
        frame()
        var nearlyBack = 0
        repeat(120) {
            if (rule.onAllNodesWithTag("folder_card", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                nearlyBack = iconPixels(tile)
                frame()
            }
        }
        assertTrue("the card ends on the tile: $nearlyBack of $atRest", nearlyBack > atRest / 2)
        assertEquals("and the tile takes over", atRest, iconPixels(tile))
    }

    @Test
    fun aFolderLetsGoOfHomeInTheNextFrameHoweverItCloses() {
        showHome()
        fun open() {
            tap(boundsOf("Tools").center)
            step(300)
            assertTrue("open", cardShown())
        }
        open()
        rule.runOnUiThread { back.onBackPressed() }
        frame()
        assertTrue("on Back", !cardShown())
        open()
        tap(Offset(200f, 60f))
        frame()
        assertTrue("on a tap outside", !cardShown())
        open()
        val covered = boundsOf("Maps").center
        assertTrue("the card is over the dock", rule.onNodeWithTag("folder_card").fetchSemanticsNode().boundsInRoot.contains(covered))
        tap(boundsOf("Mail").center)
        frame()
        assertTrue("on a launch", !cardShown())
        tap(covered)
        frame()
        assertEquals("a second tap opens nothing, not even what the card covered", listOf("Mail"), launched)
        step(400)
        tap(covered)
        frame()
        assertEquals("a later tap does", listOf("Mail", "Maps"), launched)
    }

    @Test
    fun aDoubleTapOnAFoldersCloseButtonOpensNothingBehindTheCard() {
        showHome()
        tap(boundsOf("Tools").center)
        step(300)
        val card = rule.onNodeWithTag("folder_card").fetchSemanticsNode().boundsInRoot
        val dockItem = boundsOf("Maps").center
        val behind = if (card.contains(dockItem)) dockItem else boundsOf("Notes").center
        tap(boundsOf("Close").center)
        frame()
        assertTrue("closed", !cardShown())
        tap(behind)
        frame()
        assertEquals(emptyList<String>(), launched)
        step(400)
        tap(behind)
        assertEquals("Home answers there again", 1, launched.size)
    }

    /** Opens the Tools folder and pulls its card over the dock, leaving the finger down. */
    private fun pullFolderOverTheDock() {
        tap(boundsOf("Tools").center)
        step(300)
        val card = rule.onNodeWithTag("folder_card").fetchSemanticsNode().boundsInRoot
        val start = Offset(card.center.x, card.top + 12f)
        press(start)
        repeat(12) { i -> moveTo(start + Offset(0f, (i + 1) * 20f)) }
    }

    @Test
    fun aFolderPulledClosedLeavesFromWhereItWasLetGoAndTakesNoTouch() {
        showHome()
        val dockItem = boundsOf("Maps").center
        pullFolderOverTheDock()
        val card = rule.onNodeWithTag("folder_card").fetchSemanticsNode().boundsInRoot
        assertTrue("the card is over the dock: $card", card.contains(dockItem))
        val spot = card.topCenter + Offset(0f, 40f)
        release()
        assertEquals(null, openFolder)
        step(32)
        val leaving = rule.onRoot().captureToImage().toPixelMap()[spot.x.toInt(), spot.y.toInt()]
        tap(dockItem)
        assertEquals("the tap goes to what is under it", listOf("Maps"), launched)
        step(600)
        assertTrue("closed", !cardShown())
        val bare = rule.onRoot().captureToImage().toPixelMap()[spot.x.toInt(), spot.y.toInt()]
        assertTrue("it was still to be seen: $leaving, then $bare", leaving != bare)
    }

    @Test
    fun aFolderOpenedAgainWhileItClosesComesBackWhole() {
        showHome()
        tap(boundsOf("Tools").center)
        step(300)
        val rest = boundsOf("Mail")
        rule.runOnUiThread { back.onBackPressed() }
        frame()
        pullFolderOverTheDock()
        release()
        step(32)
        tap(boundsOf("Tools").center)
        step(600)
        assertEquals(rest, boundsOf("Mail"))
    }

    @Test
    fun aFolderStillClosingWhenAnAppCoversHomeIsGoneOnReturn() {
        showHome()
        pullFolderOverTheDock()
        release()
        frame()
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        frame()
        assertEquals("nothing is left of it", 0, rule.onAllNodesWithTag("folder_card", useUnmergedTree = true).fetchSemanticsNodes().size)
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        tap(boundsOf("Tools").center)
        step(600)
        assertTrue("and opens again", cardShown())
    }

    @Test
    fun aMemberHeldOutsideItsFolderDropsOnThePageAsSoonAsTheCardGoes() {
        showOpenFolder()
        press(boundsOf("Mail").center)
        firstLiftedFrame()
        moveTo(emptyCell)
        assertTrue("the card stays for the dwell", cardShown() && !hasPreview())
        repeat(40) {
            if (openFolder != null) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(50))
                frame()
            }
        }
        assertEquals("it closed", null, openFolder)
        frame()
        assertTrue("and the cell under the finger takes the app at once", hasPreview())
        release()
        step(600)
        assertTrue("dropped on the page", onHome(mail))
        assertEquals(1, changes)
    }

    @Test
    fun aFolderIsRenamedFromItsTitle() {
        showHome()
        tap(boundsOf("Tools").center)
        step(600)
        rule.onNodeWithText("Rename").assertDoesNotExist()
        rule.onNodeWithText("Tools").performClick()
        step(600)
        rule.onNodeWithContentDescription("Rename folder").performTextReplacement("Work")
        frame()
        rule.onNodeWithText("Done").performClick()
        step(600)
        assertEquals("Work", home.tiles.orEmpty().firstNotNullOf { placed -> placed.folder }.title)
    }

    @Test
    fun aTypedFolderNameIsKeptHoweverTheFolderCloses() {
        showHome()
        tap(boundsOf("Tools").center)
        step(600)
        rule.onNodeWithText("Tools").performClick()
        step(600)
        rule.onNodeWithContentDescription("Rename folder").performTextReplacement("Work")
        frame()
        tap(Offset(200f, 60f))
        step(1000)
        assertTrue("closed by the tap outside", !cardShown())
        assertEquals("Work", home.tiles.orEmpty().firstNotNullOf { placed -> placed.folder }.title)
        assertEquals("written once", 1, changes)

        tap(boundsOf("Work").center)
        step(600)
        rule.onNodeWithText("Work").performClick()
        step(600)
        rule.onNodeWithContentDescription("Rename folder").performTextReplacement("")
        frame()
        tap(Offset(200f, 60f))
        step(1000)
        assertEquals("an emptied field on the way out clears nothing", "Work", home.tiles.orEmpty().firstNotNullOf { it.folder }.title)
    }

    @Test
    fun aWidgetIsResizedWithoutDragging() {
        showHome()
        startResize()
        fun act(name: String) {
            val actions = rule.onNodeWithTag("home_resize_outline").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            actions.single { action -> action.label == name }.action()
            step(600)
        }
        act("Wider")
        assertEquals(3 to 2, widget().spanX to widget().spanY)
        act("Shorter")
        assertEquals(3 to 1, widget().spanX to widget().spanY)
        rule.onNodeWithTag("home_resize_outline").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithTag("home_resize_outline").performKeyInput { pressKey(Key.DirectionLeft) }
        step(600)
        assertEquals("the arrow keys step it too", 2 to 1, widget().spanX to widget().spanY)
        storeIsSlow = true
        rule.onNodeWithTag("home_resize_outline").performKeyInput {
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionDown)
        }
        storeIsSlow = false
        unstored.forEach { change -> home = change(home) }
        step(600)
        assertEquals("quick steps add up before the first is stored", 3 to 2, widget().spanX to widget().spanY)
        act("Shorter")
        act("Narrower")
        haptics.clear()
        act("Shorter")
        assertEquals("one row is the least", 2 to 1, widget().spanX to widget().spanY)
        assertEquals(1, count(HapticFeedbackType.Reject))
    }

    private fun folder(): HomeTile = home.tiles.orEmpty().single { placed -> placed.folder != null }

    /** Drags the frame's corner handle by [by], leaving the finger down. */
    private fun dragCorner(by: Offset) {
        val from = outline().bottomRight - Offset(8f, 8f)
        press(from)
        moveTo(from + Offset(30f, 30f))
        moveTo(from + by)
    }

    @Test
    fun aFolderIsMadeLargeByItsCornerAndSmallAgain() {
        showHome()
        val small = boundsOf("Tools")
        startResize("Tools")
        val rest = outline()
        dragCorner(Offset(column(), column()))
        assertEquals("one tick, though both ways grow", 1, count(HapticFeedbackType.SegmentTick))
        step(600)
        assertEquals("two columns across", rest.width + column(), outline().width, 2f)
        assertTrue("and two rows down", outline().height > rest.height * 1.9f)
        assertEquals("nothing is written under the finger", 0, changes)
        release()
        step(600)
        assertEquals(2 to 2, folder().spanX to folder().spanY)
        assertEquals("from its own cell", 2 to 0, folder().x to folder().y)
        assertTrue("its tile grew with it", boundsOf("Tools").width > small.width * 1.9f)

        dragCorner(Offset(-column(), -column()))
        release()
        step(600)
        assertEquals(1 to 1, folder().spanX to folder().spanY)
        rule.onNodeWithText("Done").performClick()
        step(600)
        rule.onNodeWithTag("home_resize_outline").assertDoesNotExist()
        assertEquals("as it was", small, boundsOf("Tools"))
    }

    @Test
    fun aFolderGrowsByMovingItsNeighbourIntoAFreeCell() {
        val base = homeWithEverything()
        val page = base.tiles.orEmpty().filter { placed -> placed.page != HomeTile.DOCK_PAGE }
        showHome(base.copy(tiles = page + tile(files, x = 3, y = 1) + tile(maps, x = 1, y = 1)))
        startResize("Tools")
        val rest = outline()
        dragCorner(Offset(column(), column()))
        step(600)
        assertEquals("the outline grows to the new span", rest.width + column(), outline().width, 2f)
        assertEquals("nothing is written under the finger", 0, changes)
        release()
        step(600)
        assertEquals(2 to 2, folder().spanX to folder().spanY)
        assertEquals("from its own cell", 2 to 0, folder().x to folder().y)
        assertEquals("one write", 1, changes)
        assertEquals(
            "the covered tile moved to the free cell below it",
            3 to 2,
            home.tiles.orEmpty().first { it.appId == files.id }.let { it.x to it.y },
        )
        assertEquals(0, count(HapticFeedbackType.Reject))
    }

    /** Fills every free page cell around [occupied] with plain tiles, so a resize has nowhere to move neighbours. */
    private fun fillPage(base: HomeSettings, occupied: Set<Pair<Int, Int>>): HomeSettings {
        val columns = base.layout.columns
        val rows = base.layout.rows
        val extras = buildList {
            for (y in 0 until rows) for (x in 0 until columns) {
                if ((x to y) in occupied) continue
                if (base.tiles.orEmpty().any { it.page == 0 && it.x == x && it.y == y }) continue
                if (base.widgets.any { it.page == 0 && x in it.x until it.x + it.spanX && y in it.y until it.y + it.spanY }) continue
                add(HomeTile(kind = TileKind.App, page = 0, x = x, y = y, appId = "filler-$x-$y"))
            }
        }
        return base.copy(tiles = base.tiles.orEmpty() + extras)
    }

    @Test
    fun aFolderIsResizedWithoutDragging() {
        showHome()
        startResize("Tools")
        fun actions() = rule.onNodeWithTag("home_resize_outline").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals("one pair, for both ways", listOf("Wider", "Narrower"), actions().map { action -> action.label })
        actions().first().action()
        step(600)
        assertEquals(2 to 2, folder().spanX to folder().spanY)
        rule.onNodeWithTag("home_resize_outline").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithTag("home_resize_outline").performKeyInput { pressKey(Key.DirectionUp) }
        step(600)
        assertEquals(1 to 1, folder().spanX to folder().spanY)
    }

    @Test
    fun onlyAFolderOnAPageOffersResize() {
        val base = homeWithEverything()
        showHome(base.copy(tiles = base.tiles.orEmpty().map { placed -> if (placed.folder == null) placed else placed.copy(page = HomeTile.DOCK_PAGE, x = 3) }))
        openPopup("Tools")
        rule.onNodeWithText("Edit Home").assertExists()
        rule.onNodeWithText("Resize").assertDoesNotExist()
        tap(Offset(200f, 60f))
        step(1500)
        openPopup("Chrome")
        rule.onNodeWithText("Edit Home").assertExists()
        rule.onNodeWithText("Resize").assertDoesNotExist()
    }

    private fun startResize(name: String = "Widget") {
        openPopup(name)
        rule.onNodeWithText("Resize").performClick()
        step(600)
        haptics.clear()
    }

    private fun outline(): Rect = rule.onNodeWithTag("home_resize_outline").fetchSemanticsNode().boundsInRoot

    private fun widget(): PlacedWidget = home.widgets.single()

    /** One column of the page, with its gap. */
    private fun column(): Float = (boundsOf("Tools").left - boundsOf("Chrome").left) / 2f

    /** Drags the handle on the outline's end edge by [dx], leaving the finger down. */
    private fun dragEndEdge(dx: Float) {
        val from = outline().centerRight - Offset(2f, 0f)
        press(from)
        val direction = if (dx > 0f) 1f else -1f
        // The first move only passes the touch slop.
        moveTo(from + Offset(direction * 30f, 0f))
        moveTo(from + Offset(direction * 30f + dx, 0f))
    }

    @Test
    fun theResizeOutlineAndItsHandleFollowEachStepAndTheFrameStaysOpen() {
        showHome()
        startResize()
        val rest = outline()
        dragEndEdge(column())
        assertEquals("one tick per step", 1, count(HapticFeedbackType.SegmentTick))
        step(48)
        val midway = outline().width
        assertTrue("on its way, not there yet: $midway", midway > rest.width + 4f && midway < rest.width + column() - 4f)
        step(600)
        assertEquals("one column wider", rest.width + column(), outline().width, 2f)
        assertEquals("nothing is written under the finger", 0, changes)
        release()
        step(600)
        assertEquals(3, widget().spanX)

        // The other edge, in the same frame, from where the outline is now.
        val bottom = outline().bottomCenter - Offset(0f, 2f)
        press(bottom)
        moveTo(bottom - Offset(0f, 30f))
        moveTo(bottom - Offset(0f, 30f + rest.height / 2f))
        release()
        step(600)
        assertEquals(3 to 1, widget().spanX to widget().spanY)
        assertEquals("taken, but not finished", 0, count(HapticFeedbackType.Confirm))

        rule.onNodeWithText("Done").performClick()
        step(600)
        assertEquals(1, count(HapticFeedbackType.Confirm))
        rule.onNodeWithTag("home_resize_outline").assertDoesNotExist()
        assertEquals(3 to 1, widget().spanX to widget().spanY)
    }

    @Test
    fun aResizeWithNoRoomIsRefusedAndSpringsBack() {
        val base = homeWithEverything()
        val widgetCells = (0 until 2).flatMap { y -> (0 until 2).map { x -> (x to (2 + y)) } }.toSet()
        showHome(fillPage(base, widgetCells))
        startResize()
        val rest = outline()
        dragEndEdge(column())
        step(600)
        release()
        frame()
        assertEquals(1, count(HapticFeedbackType.Reject))
        step(32)
        assertTrue("it springs back", outline().width < rest.width + column() - 2f && outline().width > rest.width + 2f)
        step(600)
        assertEquals(rest, outline())
        assertEquals(0, changes)
        tap(nextCell)
        step(600)
        assertEquals("nothing changed, so nothing is confirmed", 0, count(HapticFeedbackType.Confirm))
        rule.onNodeWithTag("home_resize_outline").assertDoesNotExist()
    }

    @Test
    fun theOutlineTurnsRoundFromWhereItIsAndStopsAtThePagesEdge() {
        showHome()
        startResize()
        val rest = outline()
        dragEndEdge(column())
        step(48)
        moveTo(Offset(rest.right, rest.center.y))
        val turning = outline().width
        assertTrue("between the two sizes, not at either: $turning", turning > rest.width + 4f && turning < rest.width + column() - 4f)
        step(600)
        assertEquals(rest, outline())
        moveTo(Offset(rest.right + column() * 6, rest.center.y))
        step(600)
        assertEquals("four columns at most", rest.width + column() * 2, outline().width, 3f)
        release()
        step(100)
        assertEquals(4, widget().spanX)
    }

    @Test
    fun withAnimationsOffTheOutlineStepsAtOnce() {
        turnAnimationsOff()
        showHome()
        startResize()
        val rest = outline()
        dragEndEdge(column())
        frame()
        assertEquals(rest.width + column(), outline().width, 2f)
        release()
        rule.onNodeWithText("Done").performClick()
        frame()
        frame()
        rule.onNodeWithTag("home_resize_outline").assertDoesNotExist()
        assertEquals(3, widget().spanX)
    }

    @Test
    fun backInEditModeClosesWhatIsOverItFirst() {
        showHome()
        enterEditMode()
        tap(boundsOf("Widget").center)
        step(600)
        rule.runOnUiThread { back.onBackPressed() }
        step(600)
        rule.onNodeWithTag("home_item_popup").assertDoesNotExist()
        rule.onNodeWithText("Wallpaper").assertExists()

        tap(boundsOf("Widget").center)
        step(600)
        rule.onNodeWithText("Resize").performClick()
        step(600)
        rule.runOnUiThread { back.onBackPressed() }
        step(600)
        rule.onNodeWithTag("home_resize_outline").assertDoesNotExist()
        rule.onNodeWithText("Wallpaper").assertExists()
        rule.runOnUiThread { back.onBackPressed() }
        step(1500)
        rule.onNodeWithText("Wallpaper").assertDoesNotExist()
    }

    @Test
    fun homeAnswersAgainWhileItsMenuLeaves() {
        showHome()
        press(nextCell)
        step(700)
        release()
        step(600)
        rule.onNodeWithTag("home_menu").assertExists()
        // The dock is under the scrim: the first tap closes the menu, the next one is Home's.
        val maps = boundsOf("Maps").center
        tap(maps)
        frame()
        assertEquals(emptyList<String>(), launched)
        tap(maps)
        frame()
        assertEquals(listOf("Maps"), launched)
    }

    @Test
    fun pullingTheHomeMenuDownClosesIt() {
        showHome()
        press(nextCell)
        step(700)
        release()
        step(600)
        val menu = rule.onNodeWithTag("home_menu").fetchSemanticsNode().boundsInRoot
        val start = Offset(menu.center.x, menu.bottom + 80f)
        press(start)
        repeat(12) { i -> moveTo(start + Offset(0f, (i + 1) * 20f)) }
        val pulled = rule.onNodeWithTag("home_menu").fetchSemanticsNode().boundsInRoot
        assertTrue("it follows the finger", pulled.top > menu.top + 100f)
        release()
        step(600)
        rule.onNodeWithTag("home_menu").assertDoesNotExist()
        assertEquals(0, changes)
    }

    private fun assertOnPage(page: Int, of: Int) {
        rule.onNodeWithContentDescription("Page $page of $of").assertExists()
    }

    /** Two pages, with Maps on the second. */
    private fun homeWithTwoPages(): HomeSettings {
        val base = homeWithEverything()
        return base.copy(
            pageCount = 2,
            tiles = base.tiles.orEmpty().filter { placed -> placed.appId != maps.id } + tile(maps, x = 1, page = 1),
        )
    }

    private fun swipeToTheNextPage() =
        rule.onRoot().performTouchInput { swipe(Offset(330f, 600f), Offset(60f, 600f), durationMillis = 100) }

    @Test
    fun theHomeButtonCutsToTheFirstPageAndTheNextTapLaunches() {
        showHome(homeWithTwoPages())
        val rest = boundsOf("Chrome")
        swipeToTheNextPage()
        step(1200)
        assertOnPage(2, of = 2)
        homePresses++
        frame()
        frame()
        assertOnPage(1, of = 2)
        assertEquals("in place, not on its way", rest, boundsOf("Chrome"))
        tap(rest.center)
        assertEquals(listOf("Chrome"), launched)
    }

    @Test
    fun aTapSoonAfterAPageSwipeLaunches() {
        showHome(homeWithTwoPages())
        swipeToTheNextPage()
        step(272)
        tap(boundsOf("Maps").center)
        assertEquals(listOf("Maps"), launched)
        assertOnPage(2, of = 2)
    }

    @Test
    fun theHomeButtonWinsOverAPageStillSettling() {
        showHome(homeWithTwoPages())
        val rest = boundsOf("Chrome")
        swipeToTheNextPage()
        step(48)
        homePresses++
        frame()
        frame()
        assertEquals(rest, boundsOf("Chrome"))
        step(600)
        assertOnPage(1, of = 2)
        assertEquals(rest, boundsOf("Chrome"))
    }

    @Test
    fun addPageScrollsToTheNewPage() {
        showHome()
        val rest = boundsOf("Chrome")
        pickFromHomeMenu("Add page")
        assertEquals(2, home.pageCount)
        step(48)
        val midway = rule.onNodeWithContentDescription("Chrome", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        assertTrue("page 1 is sliding out, at $midway", midway < rest.left - 20f && midway > rest.left - 392f)
        step(400)
        assertOnPage(2, of = 2)
    }

    @Test
    fun withAnimationsOffAddPageShowsItAtOnce() {
        turnAnimationsOff()
        showHome()
        pickFromHomeMenu("Add page")
        frame()
        frame()
        assertOnPage(2, of = 2)
    }

    /** Three pages with Maps on the second, showing the empty third. */
    private fun showEmptyLastPage() {
        showHome(homeWithTwoPages())
        swipeToTheNextPage()
        step(1200)
        assertOnPage(2, of = 2)
        pickFromHomeMenu("Add page")
        step(1200)
        assertOnPage(3, of = 3)
        changes = 0
    }

    @Test
    fun removingAnEmptyPageShowsItsNeighbourAtOnce() {
        showEmptyLastPage()
        val before = home
        pickFromHomeMenu("Remove empty page")
        assertEquals("written on the tap", before.copy(pageCount = 2), home)
        frame()
        assertOnPage(2, of = 2)
        assertEquals(1, changes)
    }

    @Test
    fun aFingerOnTheNeighbourRightAfterAPageGoesLosesNothing() {
        showEmptyLastPage()
        val before = home
        pickFromHomeMenu("Remove empty page")
        frame()
        press(Offset(200f, 600f))
        moveTo(Offset(150f, 600f))
        moveTo(Offset(100f, 600f))
        release()
        step(1500)
        assertEquals(before.copy(pageCount = 2), home)
        assertOnPage(2, of = 2)
    }

    @Test
    fun aPressedTileShrinksWithNoFillBehindIt() {
        showHome()
        val rest = boundsOf("Chrome")
        val corner = Offset(rest.left + 6f, rest.top + 6f)
        val bare = brightness(corner)
        press(rest.center)
        step(200)
        assertTrue("it shrinks", boundsOf("Chrome").width < rest.width - 1f)
        assertEquals("nothing is drawn in the cell's corner", bare, brightness(corner), 0.002f)
        rule.onRoot().performTouchInput { cancel() }
    }

    @Test
    fun keyboardFocusRingsTheIconAndNotTheCell() {
        wallpaper = Color.Black
        showHome()
        val rest = boundsOf("Chrome")
        val bright = { color: Color -> color.luminance() > 0.7f }
        // The upper part of the cell, clear of the label.
        val icon = rest.copy(bottom = rest.top + rest.height * 0.6f)
        assertEquals("nothing at rest", 0, countPixels(icon, bright))
        rule.runOnUiThread { inputMode.requestInputMode(InputMode.Keyboard) }
        frame()
        var tabs = 0
        while (countPixels(icon, bright) == 0) {
            check(tabs++ < 12) { "the tile never showed that it has focus" }
            rule.onRoot().performKeyInput { pressKey(Key.Tab) }
            frame()
        }
        val corner = Rect(rest.left, rest.top, rest.left + 8f, rest.top + 8f)
        assertEquals("a ring round the icon, not a filled cell", 0, countPixels(corner, bright))
        rule.onRoot().performKeyInput { pressKey(Key.Tab) }
        frame()
        assertEquals("it leaves with the focus", 0, countPixels(icon, bright))
    }

    @Test
    fun anAppSaysWhichIconItWasOpenedFrom() {
        fun openFrom(name: String) {
            launchedFrom = null
            val tile = boundsOf(name)
            tap(tile.center)
            step(400)
            val icon = checkNotNull(launchedFrom) { "$name opened from nowhere" }
            assertTrue("$name: $icon in $tile", icon.left >= tile.left && icon.right <= tile.right)
            assertTrue("$name: $icon in $tile", icon.top >= tile.top && icon.bottom <= tile.bottom)
            assertEquals("the icon alone, a square", icon.width, icon.height, 1f)
        }
        showHome()
        openFrom("Chrome")
        openFrom("Maps")
        openFolder = "f"
        step(1500)
        openFrom("Mail")
        assertEquals(listOf("Chrome", "Maps", "Mail"), launched)
    }

    @Test
    fun aPickedWidgetTurnsHomeToItsPageAndLandsThere() {
        showHome(homeWithEverything().copy(pageCount = 2))
        landing.expect(home.widgets)
        home = home.copy(widgets = home.widgets + home.widgets.single().copy(appWidgetId = 8, page = 1))
        step(80)
        val arrival = checkNotNull(landing.arrival) { "still coming in" }
        assertEquals(8, arrival.appWidgetId)
        assertTrue("it comes in as the page turns", arrival.presence.value > 0f)
        assertEquals("felt at once", 1, count(HapticFeedbackType.Confirm))
        step(400)
        assertOnPage(2, of = 2)
        assertEquals("landed", null, landing.arrival)
        assertEquals(1, count(HapticFeedbackType.Confirm))
    }

    @Test
    fun nothingIsWrittenDuringADragAndLeavingHomeMidDragLosesNothing() {
        showHome()
        val before = home
        val rest = boundsOf("Chrome")
        press(rest.center)
        firstLiftedFrame()
        repeat(12) { i -> moveTo(rest.center + Offset(i * 20f, i * 45f)) }
        assertEquals("a drag writes nothing before it is dropped", 0, changes)
        shown = false
        step(100)
        rule.onNodeWithContentDescription("Chrome").assertDoesNotExist()
        assertEquals(0, changes)
        assertEquals(before, home)
        shown = true
        step(200)
        rule.onNodeWithContentDescription("Chrome").assertExists()
    }
}
