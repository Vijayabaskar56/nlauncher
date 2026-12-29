package com.vijayabaskar.nlauncher.ui.home

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.v2FolderGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A large 2x2 folder on Home: each visible icon is its own launch target with its own origin rect,
 * the plate between icons (and the more mark) opens the folder, long press still drags the folder,
 * and a small 1x1 folder's icons stay one tile target.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class FolderTileLaunchTest {
    @get:Rule
    val rule = createComposeRule()

    private val labels = listOf(
        "Mail", "Calendar", "Notes", "Drive", "Docs", "Sheets", "Slack", "Zoom",
        "Maps", "Keep", "Chrome", "Files", "Messages", "Phone",
    )
    private val apps: Map<String, InstalledApp> = labels.associate { label ->
        val packageName = "com.example." + label.lowercase()
        val app = InstalledApp(
            component = ComponentName(packageName, "$packageName.Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = label,
        )
        app.id to app
    }
    private fun app(label: String): InstalledApp = apps.values.first { it.label == label }

    private var launched = mutableListOf<Pair<String, Rect?>>()
    private var opened = mutableListOf<String?>()

    private fun showFolder(
        span: Int,
        appLabels: List<String> = labels,
        columns: Int = 4,
        rows: Int = 5,
    ) {
        val folder = HomeFolder(id = "f", title = "Google", appIds = appLabels.map { app(it).id })
        val home = HomeSettings(
            showClock = false,
            showMedia = false,
            pageCount = 1,
            layout = HomeLayout(columns = columns, rows = rows, iconScalePercent = 100, showLabels = false),
            tiles = listOf(
                HomeTile(
                    kind = TileKind.Folder,
                    page = 0,
                    x = 0,
                    y = 0,
                    folder = folder,
                    spanX = span,
                    spanY = span,
                ),
            ),
        )
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
        }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                    Box(Modifier.fillMaxSize().background(Color.White))
                    HomeScreen(
                        home = home,
                        apps = apps,
                        hiddenApps = emptySet(),
                        icons = HomeIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                        iconStyleKey = 0,
                        badgeCount = { 0 },
                        initialPage = 0,
                        resets = 0,
                        resetToFirstPage = false,
                        openFolderId = null,
                        gestureActions = emptyMap(),
                        onGesture = { _, _ -> },
                        onPageSettled = {},
                        onOpenFolder = { id -> opened += id },
                        onLaunch = { app, icon -> launched += app.label to icon },
                        onOpenSearch = {},
                        onHomeChange = { it },
                        onAppInfo = {},
                        onUninstall = {},
                        onAddWidget = {},
                        onOpenSettings = {},
                        onDeleteWidget = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        step(100)
    }

    private fun step(ms: Long) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(ms)
    }

    private fun folderLabel(title: String, count: Int) = "Folder $title, $count apps"

    private fun boundsOf(label: String): Rect =
        rule.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot

    private fun semanticsOf(label: String) = rule.onNodeWithContentDescription(label).fetchSemanticsNode()

    private fun tap(at: Offset) {
        rule.onRoot().performTouchInput { click(at) }
        step(100)
    }

    /** The centre of slot [index] of the square folder plate inside [tile]. */
    private fun slotCentre(tile: Rect, index: Int): Offset {
        val side = with(rule.density) { tile.width.toDp() }
        val grid = v2FolderGrid(V2FolderSize.TwoByTwo, side)
        val centreDp = grid.slotCentre(index)
        val centre = with(rule.density) { Offset(centreDp.x.toPx(), centreDp.y.toPx()) }
        val topLeft = Offset(tile.center.x - tile.width / 2f, tile.center.y - tile.width / 2f)
        return topLeft + centre
    }

    private fun overlaps(a: Rect, b: Rect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun replica(): Rect? = rule.onAllNodesWithTag("home_drag_replica", useUnmergedTree = true)
        .fetchSemanticsNodes().singleOrNull()?.boundsInRoot

    @Test
    fun eachVisibleIconIsItsOwnLaunchTargetWithItsOwnOrigin() {
        showFolder(span = 2)
        for (label in listOf("Mail", "Calendar", "Notes", "Drive", "Docs", "Sheets", "Slack", "Zoom")) {
            rule.onNodeWithContentDescription(label).assertExists()
        }
        rule.onNodeWithContentDescription("Maps").assertDoesNotExist()
        rule.onNodeWithContentDescription("Keep").assertDoesNotExist()

        val tile = boundsOf(folderLabel("Google", labels.size))
        val icon = boundsOf("Mail")
        rule.onNodeWithContentDescription("Mail").performTouchInput { click() }
        step(100)
        assertEquals(listOf("Mail"), launched.map { it.first })
        assertTrue("folder stayed shut", opened.isEmpty())
        val origin = checkNotNull(launched.single().second) { "Mail opened from nowhere" }
        assertEquals("from its own slot", icon.center.x, origin.center.x, 1.5f)
        assertEquals("from its own slot", icon.center.y, origin.center.y, 1.5f)
        assertEquals("a square", origin.width, origin.height, 1f)
        assertTrue("inside the folder tile", tile.left <= origin.left && origin.right <= tile.right)
        assertTrue("inside the folder tile", tile.top <= origin.top && origin.bottom <= tile.bottom)
    }

    @Test
    fun tappingThePlateBetweenIconsOpensTheFolder() {
        showFolder(span = 2, appLabels = labels.take(4))
        val first = boundsOf("Mail").center
        val left = boundsOf("Drive").center
        val up = boundsOf("Notes").center
        val pitchX = (up.x - first.x) / 2f
        val pitchY = left.y - first.y
        // Slot 4 is empty with only four apps: the middle of the plate.
        val middle = Offset(first.x + pitchX, first.y + pitchY)
        tap(middle)
        assertEquals("the folder opened", listOf("f"), opened)
        assertTrue("nothing launched", launched.isEmpty())
    }

    @Test
    fun tappingTheMoreMarkOpensTheFolder() {
        showFolder(span = 2)
        val first = boundsOf("Mail").center
        val left = boundsOf("Drive").center
        val up = boundsOf("Notes").center
        val pitchX = (up.x - first.x) / 2f
        val pitchY = left.y - first.y
        // With 14 apps the last slot holds the more mark.
        val more = Offset(first.x + 2f * pitchX, first.y + 2f * pitchY)
        tap(more)
        assertEquals("the folder opened", listOf("f"), opened)
        assertTrue("nothing launched", launched.isEmpty())
    }

    @Test
    fun exactlyNineAppsFillAllNineSlotsWithNoMoreMark() {
        showFolder(span = 2, appLabels = labels.take(9))
        // The last slot is Maps, tappable directly rather than opening the folder.
        rule.onNodeWithContentDescription("Maps").performTouchInput { click() }
        step(100)
        assertEquals(listOf("Maps"), launched.map { it.first })
        assertTrue("folder stayed shut", opened.isEmpty())
    }

    @Test
    fun tappingTheGapBetweenNineIconsOpensTheFolder() {
        showFolder(span = 2, appLabels = labels.take(9))
        val first = boundsOf("Mail").center
        val second = boundsOf("Calendar").center
        val gap = Offset((first.x + second.x) / 2f, (first.y + second.y) / 2f)
        tap(gap)
        assertEquals(listOf("f"), opened)
        assertTrue(launched.isEmpty())
    }

    @Test
    fun longPressingAnIconStillStartsDraggingTheFolder() {
        showFolder(span = 2)
        val icon = boundsOf("Mail").center
        rule.onRoot().performTouchInput { down(icon) }
        repeat(80) {
            step(16)
            if (replica() != null) return@repeat
        }
        assertTrue("the folder lifted", replica() != null)
        rule.onRoot().performTouchInput { up() }
        step(400)
        assertTrue("no app launched", launched.isEmpty())
        assertTrue("the folder did not open", opened.isEmpty())
    }

    @Test
    fun aSmallFolderKeepsOneTileTargetAndItsIconsAreNotSeparateTargets() {
        showFolder(span = 1)
        rule.onAllNodesWithContentDescription("Mail").assertCountEquals(0)
        rule.onNodeWithContentDescription(folderLabel("Google", labels.size)).performTouchInput { click() }
        step(100)
        assertEquals(listOf("f"), opened)
        assertTrue(launched.isEmpty())
    }

    @Test
    fun onATypicalGridEverySlotIsA48dpTargetInsideTheFolderNode() {
        showFolder(span = 2)
        val folder = semanticsOf(folderLabel("Google", labels.size))
        assertNotNull("the folder node opens the folder", folder.config.getOrNull(SemanticsActions.OnClick))

        val shown = labels.take(8)
        val slotBounds = shown.map { label ->
            val slot = semanticsOf(label)
            assertNotNull("$label is its own button", slot.config.getOrNull(SemanticsActions.OnClick))
            val rect = slot.boundsInRoot
            assertTrue("$label is at least 48 dp wide: ${rect.width}", rect.width >= 48f - 0.5f)
            assertTrue("$label is at least 48 dp tall: ${rect.height}", rect.height >= 48f - 0.5f)
            assertTrue("$label stays inside the folder tile", rect.left >= folder.boundsInRoot.left - 0.5f)
            assertTrue("$label stays inside the folder tile", rect.right <= folder.boundsInRoot.right + 0.5f)
            assertTrue("$label stays inside the folder tile", rect.top >= folder.boundsInRoot.top - 0.5f)
            assertTrue("$label stays inside the folder tile", rect.bottom <= folder.boundsInRoot.bottom + 0.5f)
            label to rect
        }
        for (i in slotBounds.indices) for (j in i + 1 until slotBounds.size) {
            val (a, ra) = slotBounds[i]
            val (b, rb) = slotBounds[j]
            assertFalse("$a and $b overlap", overlaps(ra, rb))
        }
    }

    @Test
    fun onADenseGridSlotsAreNotSeparateTargetsAndTappingOneOpensTheFolder() {
        showFolder(span = 2, columns = 6)
        val folder = semanticsOf(folderLabel("Google", labels.size))
        assertNotNull("the folder node opens the folder", folder.config.getOrNull(SemanticsActions.OnClick))
        for (label in labels.take(9)) {
            rule.onAllNodesWithContentDescription(label).assertCountEquals(0)
        }
        tap(slotCentre(folder.boundsInRoot, 0))
        assertEquals("the folder opened", listOf("f"), opened)
        assertTrue("nothing launched", launched.isEmpty())
    }
}
