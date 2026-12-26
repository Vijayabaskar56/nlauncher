package com.vijayabaskar.nlauncher.ui.home

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A Back swipe on the open folder: it draws the card toward its tile and leaves the rest to letting go. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class FolderBackTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val motion = FolderMotion(openFolderId = "f")
    private val open = mutableStateOf<String?>("f")

    /** Opens and closes the folder as Home does. */
    @Before
    fun showFolder() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val scope = rememberCoroutineScope()
            val id = open.value
            LaunchedEffect(id) {
                scope.launch { if (id != null) motion.open(id, animated = true) else motion.close(animated = true) }
            }
            FolderBackHandler(motion, enabled = id != null, openFolderId = { open.value }, onBack = { open.value = null })
        }
        step(1000)
    }

    private fun step(ms: Long) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun event(progress: Float) = BackEventCompat(touchX = 0f, touchY = 400f, progress = progress, swipeEdge = BackEventCompat.EDGE_LEFT)

    private fun beginSwipe() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.dispatchOnBackStarted(event(0f)) }

    private fun swipeTo(progress: Float) {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.dispatchOnBackProgressed(event(progress)) }
        step(32)
    }

    private fun callOff() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }

    private fun letGo() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun aSwipeGivesWayQuicklyAtFirstAndNeverReachesTheTile() {
        assertEquals("not moved yet", 1f, folderBackFraction(caughtAt = 1f, progress = 0f), 0f)
        val firstHalf = 1f - folderBackFraction(1f, 0.5f)
        val secondHalf = folderBackFraction(1f, 0.5f) - folderBackFraction(1f, 1f)
        assertTrue("$firstHalf then $secondHalf", firstHalf > secondHalf && secondHalf > 0f)
        assertTrue("still a card", folderBackFraction(1f, 1f) > 0.5f)
        assertEquals("caught on its way, it goes on from there", 0.4f, folderBackFraction(0.4f, 0f), 0f)
        assertTrue(folderBackFraction(0.4f, 1f) in 0.1f..0.39f)
    }

    @Test
    fun aSwipeHoldsTheCardAndTheBlurStaysWhole() {
        beginSwipe()
        swipeTo(0.5f)
        assertEquals(folderBackFraction(1f, 0.5f), motion.fraction, 0.001f)
        step(500)
        assertEquals("it waits under the finger", folderBackFraction(1f, 0.5f), motion.fraction, 0.001f)
        assertEquals(1f, motion.presence, 0f)
    }

    @Test
    fun calledOffItSpringsOpen() {
        beginSwipe()
        swipeTo(0.8f)
        val held = motion.fraction
        callOff()
        step(48)
        assertTrue("on its way back: ${motion.fraction}", motion.fraction > held && motion.fraction < 1f)
        assertEquals(1f, motion.presence, 0f)
        step(1000)
        assertEquals(1f, motion.fraction, 0f)
        assertEquals("f", open.value)
    }

    @Test
    fun letGoItClosesFromTheFinger() {
        beginSwipe()
        swipeTo(1f)
        val held = motion.fraction
        letGo()
        assertNull(open.value)
        step(48)
        assertTrue("from the finger: ${motion.fraction}", motion.fraction < held && motion.fraction > 0f)
        assertEquals("the blur goes with it", motion.fraction / held, motion.presence, 0.001f)
        step(1000)
        assertFalse("the tile is back", motion.standsFor("f"))
        assertEquals(0f, motion.presence, 0f)
    }

    @Test
    fun aSecondSwipeCatchesTheCardOnItsWayBack() {
        beginSwipe()
        swipeTo(1f)
        callOff()
        step(48)
        val caught = motion.fraction
        assertTrue("part way: $caught", caught < 1f)
        beginSwipe()
        swipeTo(0f)
        assertEquals("no jump", caught, motion.fraction, 0.15f)
        swipeTo(1f)
        assertTrue(motion.fraction < caught)
    }

    @Test
    fun aFolderClosedUnderTheFingerKeepsClosing() {
        beginSwipe()
        swipeTo(0.5f)
        open.value = null
        step(48)
        swipeTo(0.6f)
        callOff()
        step(1000)
        assertFalse("nothing brings it back", motion.standsFor("f"))
    }

    @Test
    fun backWithoutASwipeCloses() {
        letGo()
        step(1000)
        assertNull(open.value)
        assertFalse(motion.standsFor("f"))
    }
}
