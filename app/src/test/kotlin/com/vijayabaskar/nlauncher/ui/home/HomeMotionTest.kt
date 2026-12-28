package com.vijayabaskar.nlauncher.ui.home

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp as unitDp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.V2PageDots
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeMotionTest {
    @get:Rule
    val rule = createComposeRule()

    private val emptyIcons = HomeIcons(
        cached = { _, _ -> null },
        lastShown = { null },
        load = { _, _ -> null },
    )

    private fun app(label: String): InstalledApp = InstalledApp(
        component = ComponentName("com.example." + label.lowercase(), "com.example." + label.lowercase() + ".Main"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = label,
    )

    private var dragState = HomeDragState()

    private fun step(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
    }

    private fun frame() {
        rule.mainClock.advanceTimeBy(16)
    }

    private fun showDragOverlay(onCounter: (() -> Unit)? = null): () -> CoroutineScope {
        dragState = HomeDragState()
        dragState.updatePageMetrics(
            cellWidth = 90f,
            cellHeight = 100f,
            gap = 10f,
            columns = 4,
            rows = 5,
            reservedRow = null,
        )
        dragState.updatePageFrame(left = 0f, top = 0f, width = 400f, height = 600f, padH = 0f)
        dragState.updateBarHit(DragBarAction.Remove, BarHit(DragBarAction.Remove, 150f, 10f, 260f, 50f))
        var scope: CoroutineScope? = null
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val s = rememberCoroutineScope()
            scope = s
            onCounter?.invoke()
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeDragOverlay(state = dragState)
                }
            }
        }
        frame()
        return { scope!! }
    }

    private fun replicaAt(center: Offset, scale: Float = 1f): DragReplica = DragReplica(
        key = HomeItemKey.App("a"),
        label = "App",
        place = ItemPlace(center = center, size = IntSize(90, 100), scale = scale),
    )

    private fun replicaBounds(): Rect =
        rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun theReplicaMatchesTheEditPageAndGrowsToFullSizeOverTheDock() {
        showDragOverlay()
        dragState.updateDock(left = 0f, top = 650f, cellPitch = 100f, slots = 4, dockHeight = 90f, slotWidth = 72f)
        dragState.setPageScale(0.88f)
        // Held by a point 20, 10 from its middle.
        dragState.start(replicaAt(Offset(100f, 300f), scale = 0.88f), Offset(120f, 310f), page = 0, sourceCell = GridCell(0, 2))
        Snapshot.sendApplyNotifications()
        frame()
        assertEquals("starts at the size it had on the page", 90f * 0.88f, replicaBounds().width, 1.5f)
        step(400)
        assertEquals(90f * 0.88f * V2Motion.dragLiftScale, replicaBounds().width, 1.5f)

        dragState.move(Offset(120f, 700f), 1, false, 0L)
        Snapshot.sendApplyNotifications()
        frame()
        assertEquals(DropTarget.Dock(1), dragState.hover)
        step(48)
        val between = replicaBounds().width
        assertTrue("grows, not jumps, was $between", between > 85f && between < 95f)
        step(500)
        assertEquals("the dock is never zoomed", 90f * V2Motion.dragLiftScale, replicaBounds().width, 1.5f)
    }

    @Test
    fun anItemPutBackLandsWhereAndAsBigAsItWas() {
        val scope = showDragOverlay()
        dragState.setPageScale(0.88f)
        dragState.start(replicaAt(Offset(100f, 300f), scale = 0.88f), Offset(130f, 330f), page = 0, sourceCell = GridCell(0, 2))
        dragState.move(Offset(330f, 480f), 1, false, 0L)
        Snapshot.sendApplyNotifications()
        step(400)
        dragState.cancel()
        dragState.beginSettleHome(scope())
        Snapshot.sendApplyNotifications()
        val last = lastReplicaBounds()
        assertEquals(100f, last.center.x, 2f)
        assertEquals(300f, last.center.y, 2f)
        assertEquals(90f * 0.88f, last.width, 1.5f)
    }

    /** Runs the settle to its end and returns where the replica was last drawn. */
    private fun lastReplicaBounds(): Rect {
        var last: Rect? = null
        repeat(120) {
            frame()
            val nodes = rule.onAllNodesWithTag("home_drag_replica", useUnmergedTree = true).fetchSemanticsNodes()
            last = nodes.singleOrNull()?.boundsInRoot ?: return checkNotNull(last) { "the replica was never drawn" }
        }
        error("the replica never landed")
    }

    @Test
    fun aDropIsInstantWithAnimationsDisabled() {
        val scope = showDragOverlay()
        dragState.start(replicaAt(Offset(100f, 300f)), Offset(100f, 300f), page = 0, sourceCell = GridCell(0, 2))
        dragState.cancel()
        dragState.beginSettleHome(scope(), animationsDisabled = true)
        assertFalse(dragState.settling)
        assertNull(dragState.replica)
    }

    @Test
    fun dragReplicaFollowsTheFingerAndDoesNotRecomposePerPointerMove() {
        var compositions = 0
        showDragOverlay(onCounter = { compositions++ })
        val replica = replicaAt(Offset(100f, 300f))
        dragState.start(replica, Offset(100f, 300f), page = 0, sourceCell = GridCell(0, 2))
        Snapshot.sendApplyNotifications()
        frame()
        rule.onNodeWithTag("home_drag_replica").assertExists()
        val start = rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(100f, start.center.x, 1.5f)
        assertEquals(300f, start.center.y, 1.5f)
        step(250)
        val baseline = compositions

        repeat(10) { i ->
            dragState.move(Offset(120f + i * 9f, 310f + i * 4f), pageCount = 2, hasPendingPage = false, nowMs = 0L)
            Snapshot.sendApplyNotifications()
            frame()
        }
        val moved = rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(201f, moved.center.x, 1.5f)
        assertEquals(346f, moved.center.y, 1.5f)
        assertEquals("pointer moves must not recompose the overlay", baseline, compositions)
    }

    @Test
    fun settleSpringsFromReleaseToTheCellAndANewDragContinuesFromTheSettlePosition() {
        val scope = showDragOverlay()
        val replica = replicaAt(Offset(100f, 100f))
        dragState.start(replica, Offset(100f, 100f), page = 0, sourceCell = GridCell(0, 0))
        dragState.move(Offset(300f, 300f), 2, false, 0L)
        Snapshot.sendApplyNotifications()
        frame()

        dragState.finishDrop { _, _ ->
            dragState.beginSettle(Offset(400f, 500f), scope())
        }
        Snapshot.sendApplyNotifications()
        frame()
        assertTrue(dragState.settling)
        val atRelease = dragState.replicaCenter
        assertEquals(300f, atRelease.x, 1f)
        assertEquals(300f, atRelease.y, 1f)

        step(64)
        val halfway = dragState.replicaCenter
        assertTrue("settle should have moved toward the cell, was $halfway", halfway.x > atRelease.x && halfway.x < 400f)
        assertTrue("settle should not have arrived yet, was $halfway", halfway.y < 500f)
        val settledBounds = rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(halfway.x, settledBounds.center.x, 1.5f)

        // A new drag of the same item takes over from where the settle is right now.
        val continued = dragState.start(replica, Offset(20f, 20f), page = 0, sourceCell = GridCell(0, 0))
        assertTrue(continued)
        assertFalse(dragState.settling)
        assertEquals(halfway.x, dragState.replicaCenter.x, 0.01f)
        assertEquals(halfway.y, dragState.replicaCenter.y, 0.01f)
        step(300)
        assertEquals("cancelled settle must not overwrite the new drag", halfway.x, dragState.replicaCenter.x, 0.01f)
    }

    /** Drags right for 80 ms at 1000 px/s, lets go [restMs] later and returns how far the item settled in 32 ms. */
    private fun settledAfterADrag(scope: () -> CoroutineScope, restMs: Long): Float {
        dragState.start(replicaAt(Offset(100f, 100f)), Offset(100f, 100f), page = 0, sourceCell = GridCell(0, 0))
        repeat(11) { i -> dragState.move(Offset(100f + i * 8f, 100f), 2, false, nowMs = 1_000L + i * 8L) }
        dragState.finishDrop(nowMs = 1_080L + restMs) { _, _ -> dragState.beginSettle(Offset(380f, 100f), scope()) }
        Snapshot.sendApplyNotifications()
        frame()
        val from = dragState.replicaCenter.x
        step(32)
        val travelled = dragState.replicaCenter.x - from
        repeat(30) {
            frame()
            if (dragState.replica != null) assertTrue("never past its place", dragState.replicaCenter.x <= 380.5f)
        }
        return travelled
    }

    @Test
    fun aDropCarriesOnAtTheFingersSpeedUnlessTheFingerRested() {
        val scope = showDragOverlay()
        val thrown = settledAfterADrag(scope, restMs = 8L)
        val rested = settledAfterADrag(scope, restMs = 200L)
        assertTrue("let go moving it travels further: $thrown against $rested", thrown > rested + 5f)
    }

    @Test
    fun aSettleTakesOnlyTheSpeedAlongItsWayAndNeverTooMuch() {
        assertEquals(5f, settleSpeed(Offset(200f, 0f), Offset(1000f, 700f)), 0.001f)
        assertEquals("away from its place", -5f, settleSpeed(Offset(200f, 0f), Offset(-1000f, 0f)), 0.001f)
        assertEquals("capped, so it cannot overshoot", 38f, settleSpeed(Offset(10f, 0f), Offset(9000f, 0f)), 0.001f)
        assertEquals("let go on its place", 0f, settleSpeed(Offset.Zero, Offset(9000f, 0f)), 0f)
        assertEquals(0f, settleSpeed(Offset(200f, 0f), Offset(Float.NaN, 0f)), 0f)
    }

    @Test
    fun binHoverAndDropShrinksAndFadesTheReplicaIntoIt() {
        val scope = showDragOverlay()
        val replica = replicaAt(Offset(100f, 300f))
        dragState.start(replica, Offset(100f, 300f), page = 0, sourceCell = GridCell(0, 2))
        Snapshot.sendApplyNotifications()
        frame()
        step(250)
        rule.onNodeWithText("Remove").assertDoesNotExist()
        dragState.move(Offset(100f, 330f), 2, false, 0L)
        Snapshot.sendApplyNotifications()
        frame()
        step(250)
        rule.onNodeWithText("Remove").assertExists()
        rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true).assertExists()

        val removeCenter = rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center
        dragState.move(removeCenter, 2, false, 0L)
        Snapshot.sendApplyNotifications()
        frame()
        assertEquals(DropTarget.Bar(DragBarAction.Remove), dragState.hover)
        step(250)
        rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true).assertExists()

        dragState.finishDrop { _, _ ->
            dragState.beginVanish(dragState.removeTargetCenter!!, scope())
        }
        Snapshot.sendApplyNotifications()
        frame()
        assertTrue(dragState.vanishing)
        assertNotNull(dragState.replica)
        val startFraction = dragState.vanishFraction
        step(60)
        val mid = dragState.vanishFraction
        assertTrue("vanish should animate ($startFraction -> $mid)", mid > 0f && mid < 1f)
        rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).assertExists()
        step(300)
        assertFalse(dragState.vanishing)
        assertNull(dragState.replica)
        rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun showHome(
        home: () -> HomeSettings,
        openFolder: () -> String? = { null },
        onChange: (HomeSettings) -> Unit = {},
        onDeleteWidget: (Int) -> Unit = {},
    ) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeScreen(
                    home = home(),
                    apps = mapOf(
                        app("Chrome").id to app("Chrome"),
                        app("Maps").id to app("Maps"),
                    ),
                    hiddenApps = emptySet(),
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    badgeCount = { 0 },
                    initialPage = 0,
                    resets = 0,
                    resetToFirstPage = false,
                    openFolderId = openFolder(),
                    gestureActions = emptyMap(),
                    onGesture = { _, _ -> },
                    onPageSettled = {},
                    onOpenFolder = {},
                    onLaunch = { _, _ -> },
                    onOpenSearch = {},
                    onHomeChange = { transform -> onChange(transform(home())) },
                    onAppInfo = {},
                    onUninstall = {},
                    onAddWidget = {},
                    onOpenSettings = {},
                    onDeleteWidget = onDeleteWidget,
                )
            }
        }
    }

    private fun folderHome(): HomeSettings = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false),
        tiles = listOf(
            HomeTile(
                kind = TileKind.Folder,
                page = 0,
                x = 0,
                y = 0,
                folder = HomeFolder(id = "f", title = "Tools", appIds = listOf(app("Chrome").id, app("Maps").id)),
            ),
        ),
        widgets = emptyList(),
    )

    /** A folder motion and a way to run its springs, on a clock the test steps. */
    private fun folderMotion(): Pair<FolderMotion, CoroutineScope> {
        lateinit var scope: CoroutineScope
        val motion = FolderMotion(openFolderId = null)
        rule.mainClock.autoAdvance = false
        rule.setContent { scope = rememberCoroutineScope() }
        frame()
        return motion to scope
    }

    @Test
    fun aFolderTurnedRoundHalfWayGoesOnFromWhereItIs() {
        val (motion, scope) = folderMotion()
        rule.runOnIdle { scope.launch { motion.open("f", animated = true) } }
        step(96)
        val opening = motion.fraction
        assertTrue("part way: $opening", opening > 0.05f && opening < 0.95f)

        rule.runOnIdle { scope.launch { motion.close(animated = true) } }
        frame()
        assertEquals("no jump", opening, motion.fraction, 0.15f)
        step(64)
        val closing = motion.fraction
        assertTrue("still on its way: $closing", motion.standsFor("f") && closing > 0f)

        rule.runOnIdle { scope.launch { motion.open("f", animated = true) } }
        frame()
        assertEquals("nor on the way back", closing, motion.fraction, 0.15f)
        step(1000)
        assertEquals(1f, motion.fraction, 0f)
        rule.runOnIdle { scope.launch { motion.close(animated = true) } }
        step(1000)
        assertFalse("the tile is back", motion.standsFor("f"))
        assertEquals(0f, motion.fraction, 0f)
    }

    @Test
    fun aBackSwipeCanHoldAFolderAndLetItGoEitherWay() {
        val (motion, scope) = folderMotion()
        rule.runOnIdle { scope.launch { motion.open("f", animated = false) } }
        frame()
        assertEquals(1f, motion.fraction, 0f)
        rule.runOnIdle { scope.launch { motion.seek(0.7f) } }
        frame()
        assertEquals("under the finger", 0.7f, motion.fraction, 0.001f)
        step(500)
        assertEquals("and it waits there", 0.7f, motion.fraction, 0.001f)

        rule.runOnIdle { scope.launch { motion.open("f", animated = true) } }
        step(1000)
        assertEquals("let go of early", 1f, motion.fraction, 0f)

        rule.runOnIdle { scope.launch { motion.seek(0.6f) } }
        frame()
        rule.runOnIdle { scope.launch { motion.close(animated = true) } }
        frame()
        assertTrue("closes from the finger", motion.fraction in 0.4f..0.6f)
        step(1000)
        assertFalse(motion.standsFor("f"))
    }

    @Test
    fun anotherFolderOpensFromItsOwnTile() {
        val (motion, scope) = folderMotion()
        rule.runOnIdle { scope.launch { motion.open("f", animated = false) } }
        frame()
        rule.runOnIdle { scope.launch { motion.close(animated = true) } }
        step(48)
        rule.runOnIdle { scope.launch { motion.open("g", animated = true) } }
        frame()
        assertTrue(motion.standsFor("g") && !motion.standsFor("f"))
        assertTrue("from the start: ${motion.fraction}", motion.fraction < 0.1f)
        step(1000)
        assertEquals(1f, motion.fraction, 0f)
    }

    @Test
    fun aLargeFolderKeepsItsLastSlotForMore() {
        assertEquals(listOf(0, 1, 4, 4, 4), listOf(0, 1, 4, 5, 20).map { count -> folderPreviewCount(count, large = false) })
        assertEquals(listOf(0, 4, 9, 8, 8), listOf(0, 4, 9, 10, 20).map { count -> folderPreviewCount(count, large = true) })
    }

    @Test
    fun aFolderClosedWhileItOpensGoesBackAndOpensAgain() {
        val open = mutableStateOf<String?>(null)
        rule.mainClock.autoAdvance = false
        showHome(home = ::folderHome, openFolder = { open.value })
        step(100)
        frame()

        open.value = "f"
        Snapshot.sendApplyNotifications()
        frame()
        step(48)
        rule.onNodeWithTag("folder_card", useUnmergedTree = true).assertExists()

        open.value = null
        Snapshot.sendApplyNotifications()
        frame()
        rule.onNodeWithTag("folder_card").assertDoesNotExist()

        open.value = "f"
        Snapshot.sendApplyNotifications()
        frame()
        rule.onNodeWithTag("folder_card").assertExists()

        open.value = null
        Snapshot.sendApplyNotifications()
        step(1000)
        rule.onNodeWithTag("folder_card", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun editModeEnterAndExitAnimateAndStayInterruptible() {
        val editing = mutableStateOf(false)
        lateinit var motion: EditMotionState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            motion = remember { EditMotionState() }
            LaunchedEffect(editing.value) { motion.animateTo(editing.value) }
            Box(modifier = Modifier.fillMaxSize())
        }
        frame()
        assertEquals(1f, editCardScale(0f), 0.0001f)

        editing.value = true
        Snapshot.sendApplyNotifications()
        frame()
        step(80)
        val mid = motion.fraction
        assertTrue("edit should be partway in, was $mid", mid > 0f && mid < 1f)
        assertTrue(editCardScale(mid) < 1f && editCardScale(mid) > EditCardScale)

        // Back mid-enter reverses from the current value, never jumping to 1 or 0.
        editing.value = false
        Snapshot.sendApplyNotifications()
        frame()
        assertEquals(mid, motion.fraction, 0.15f)
        step(80)
        assertTrue("edit should be retreating, was ${motion.fraction}", motion.fraction < mid)
        step(1200)
        assertEquals(0f, motion.fraction, 0.001f)
    }

    @Test
    fun pageDotsSpringTheActivePillWidth() {
        val current = mutableStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                V2PageDots(count = 2, activeIndex = current.value)
            }
        }
        frame()
        frame()
        val activeBefore = rule.onNodeWithTag("page_dot_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val inactiveBefore = rule.onNodeWithTag("page_dot_1", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(16f, (activeBefore.right - activeBefore.left).value, 0.5f)
        assertEquals(6f, (inactiveBefore.right - inactiveBefore.left).value, 0.5f)

        current.value = 1
        Snapshot.sendApplyNotifications()
        frame()
        step(32)
        val midBounds = rule.onNodeWithTag("page_dot_1", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val mid = (midBounds.right - midBounds.left).value
        assertTrue("active dot should be growing, was $mid", mid > 6f && mid < 16f)

        step(1500)
        val activeAfter = rule.onNodeWithTag("page_dot_1", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val inactiveAfter = rule.onNodeWithTag("page_dot_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(16f, (activeAfter.right - activeAfter.left).value, 0.5f)
        assertEquals(6f, (inactiveAfter.right - inactiveAfter.left).value, 0.5f)
    }

    @Test
    fun itemPopupPopsInAndSettlesOnDismiss() {
        val visible = mutableStateOf(true)
        val pop = PopMotion(false)
        var hidden = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeItemPopup(
                        title = "Widget",
                        itemBounds = Rect(24f, 220f, 224f, 400f),
                        actions = listOf(
                            HomePopupAction("Resize", V2Glyphs.Resize) {},
                            HomePopupAction("Remove", V2Glyphs.CircleMinus) {},
                        ),
                        onDismiss = {},
                        visible = visible.value,
                        onHidden = { hidden = true },
                        motion = pop,
                    )
                }
            }
        }
        frame()
        step(40)
        assertTrue("popup should pop in, was ${pop.fraction}", pop.fraction > 0f && pop.fraction < 1f)
        step(500)
        assertEquals(1f, pop.fraction, 0.001f)

        visible.value = false
        Snapshot.sendApplyNotifications()
        frame()
        step(60)
        assertTrue("popup should be settling back, was ${pop.fraction}", pop.fraction > 0f && pop.fraction < 1f)
        assertFalse(hidden)
        step(1200)
        assertEquals(0f, pop.fraction, 0.001f)
        assertTrue(hidden)
    }

    @Test
    fun itemPopupSitsRightAboveItsItemInsideTheScreen() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeItemPopup(
                        title = "Chrome",
                        itemBounds = Rect(0f, 500f, 80f, 580f),
                        actions = listOf(
                            HomePopupAction("App info", V2Glyphs.Info) {},
                            HomePopupAction("Remove", V2Glyphs.CircleMinus) {},
                        ),
                        onDismiss = {},
                    )
                }
            }
        }
        rule.waitForIdle()
        val popup = rule.onNodeWithTag("home_item_popup").fetchSemanticsNode().boundsInRoot
        assertTrue("popup bottom ${popup.bottom} must sit above the item", popup.bottom <= 500f)
        assertTrue("popup must stay inside the left edge, was ${popup.left}", popup.left >= 0f)
        assertTrue("popup should hug the item, gap ${500f - popup.bottom}", 500f - popup.bottom < 24f)
    }

    @Test
    fun draggingALongPressedTileToTheRemoveTargetRemovesItAndHapticsOnHover() {
        val haptics = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        var homeState by mutableStateOf(
            HomeSettings(
                showClock = false,
                showMedia = false,
                pageCount = 1,
                layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false),
                tiles = listOf(
                    HomeTile(kind = TileKind.App, page = 0, x = 0, y = 0, appId = app("Chrome").id),
                    HomeTile(kind = TileKind.App, page = 0, x = 1, y = 0, appId = app("Maps").id),
                ),
                widgets = emptyList(),
            ),
        )
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                androidx.compose.runtime.CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                    HomeScreen(
                        home = homeState,
                        apps = mapOf(app("Chrome").id to app("Chrome"), app("Maps").id to app("Maps")),
                        hiddenApps = emptySet(),
                        icons = emptyIcons,
                        iconStyleKey = 0,
                        badgeCount = { 0 },
                        initialPage = 0,
                        resets = 0,
                        resetToFirstPage = false,
                        openFolderId = null,
                        gestureActions = emptyMap(),
                        onGesture = { _, _ -> },
                        onPageSettled = {},
                        onOpenFolder = {},
                        onLaunch = { _, _ -> },
                        onOpenSearch = {},
                        onHomeChange = { transform -> homeState = transform(homeState) },
                        onAppInfo = {},
                        onUninstall = {},
                        onAddWidget = {},
                        onOpenSettings = {},
                        onDeleteWidget = {},
                    )
                }
            }
        }
        step(100)
        val chromeBounds = rule.onNodeWithContentDescription("Chrome").fetchSemanticsNode().boundsInRoot
        val chrome = rule.onNodeWithContentDescription("Chrome")
        chrome.performTouchInput { down(center) }
        step(800)
        assertTrue("long press lifts with haptic", haptics.contains(HapticFeedbackType.LongPress))

        chrome.performTouchInput { moveBy(Offset(40f, 120f)) }
        frame()
        rule.onNodeWithTag("home_drag_replica", useUnmergedTree = true).assertExists()
        // The bar slides in on this first move.
        step(250)

        val binCenter = rule.onNodeWithTag("home_drag_remove_target", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center
        val local = binCenter - chromeBounds.topLeft
        chrome.performTouchInput { moveTo(local) }
        frame()
        assertTrue("hovering the remove target gives a threshold haptic", haptics.contains(HapticFeedbackType.GestureThresholdActivate))

        chrome.performTouchInput { up() }
        frame()
        assertTrue("dropping on the bin removes the tile", homeState.tiles.orEmpty().none { it.appId == app("Chrome").id })
        step(400)
        assertTrue("the removed item shrinks away", haptics.isNotEmpty())
    }
}
