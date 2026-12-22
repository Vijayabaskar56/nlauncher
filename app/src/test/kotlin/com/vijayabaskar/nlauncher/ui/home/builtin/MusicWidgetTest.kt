package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.ContentResolver
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.notifications.MediaCommand
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.ui.home.MediaCard
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Music widget and the media card: what a change of track, picture, state or position moves, and what it does not. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class MusicWidgetTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val commands = mutableListOf<MediaCommand>()
    private var opens = 0

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun disableAnimations() = Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

    private fun picture(color: Int): ImageBitmap =
        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.asImageBitmap()

    private fun track(title: String = "Slow Light", artwork: ImageBitmap? = null, isPlaying: Boolean = true) = MusicTrack(
        title = title,
        subtitle = "The Dot Matrix",
        source = "Player",
        artwork = artwork,
        isPlaying = isPlaying,
        controls = MediaControls(previous = true, playPause = true, next = true),
        progress = null,
    )

    private fun setWidget(start: MusicWidgetState, width: Int = 364, height: Int = 220): MutableState<MusicWidgetState> {
        val state = mutableStateOf(start)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                Box(Modifier.size(width.dp, height.dp).testTag(Tag)) {
                    MusicWidgetContent(state.value, onAllow = {}, onOpen = { opens++ }, onCommand = { command -> commands += command })
                }
            }
        }
        rule.waitForIdle()
        return state
    }

    private fun setLine(start: Float, width: Int = 120): MutableFloatState {
        val fraction = mutableFloatStateOf(start)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                DotProgress({ fraction.floatValue }, Modifier.width(width.dp).testTag(Tag).background(LauncherTheme.colors.tile))
            }
        }
        rule.waitForIdle()
        return fraction
    }

    /** Writes on the main thread, so a stopped clock still sees it, then draws the frame that takes it up. */
    private fun change(write: () -> Unit) {
        rule.runOnUiThread(write)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    private fun pixel(x: Int, y: Int): Int = rule.onNodeWithTag(Tag).captureToImage().asAndroidBitmap().getPixel(x, y)

    private fun red(pixel: Int) = pixel shr 16 and 0xFF
    private fun blue(pixel: Int) = pixel and 0xFF

    // Track change

    @Test
    fun anotherTrackCrossfadesAndCanTurnBack() {
        val first = MusicWidgetState.Playing(track("First", picture(Red)))
        val second = MusicWidgetState.Playing(track("Second", picture(Blue)))
        val state = setWidget(first)
        rule.mainClock.autoAdvance = false

        change { state.value = second }
        rule.mainClock.advanceTimeBy(40)
        val midway = pixel(ArtworkX, ArtworkY)
        rule.onAllNodesWithText("First").assertCountEquals(1)
        rule.onAllNodesWithText("Second").assertCountEquals(1)
        assertTrue("the new picture is part way in: ${midway.toUInt().toString(16)}", blue(midway) in 20..250)

        change { state.value = first }
        assertEquals("no jump when turned back", blue(midway).toFloat(), blue(pixel(ArtworkX, ArtworkY)).toFloat(), 70f)
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onAllNodesWithText("Second").assertCountEquals(0)
        assertTrue(red(pixel(ArtworkX, ArtworkY)) > 250)
    }

    @Test
    fun withAnimationsOffAnotherTrackIsThereAtOnce() {
        disableAnimations()
        val state = setWidget(MusicWidgetState.Playing(track("First")))
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track("Second")) }
        rule.mainClock.advanceTimeByFrame()
        rule.onAllNodesWithText("First").assertCountEquals(0)
        rule.onAllNodesWithText("Second").assertCountEquals(1)
    }

    @Test
    fun aPauseThatBringsTheSamePictureAsANewBitmapFadesNothing() {
        val state = setWidget(MusicWidgetState.Playing(track(artwork = picture(Red))))
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track(artwork = picture(Red), isPlaying = false)) }
        repeat(12) {
            rule.onAllNodesWithText("Slow Light").assertCountEquals(1)
            assertTrue(red(pixel(ArtworkX, ArtworkY)) > 250)
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onNodeWithContentDescription("Play").assertExists()
    }

    @Test
    fun theMediaCardDoesNotFadeOnAPauseEither() {
        val shown = mutableStateOf(track(artwork = picture(Red)))
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                val track = shown.value
                MediaCard(track.title, track.subtitle, track.artwork, track.isPlaying, track.controls, "Open Player", {}, {})
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        change { shown.value = track(artwork = picture(Red), isPlaying = false) }
        repeat(12) {
            rule.onAllNodesWithText("Slow Light").assertCountEquals(1)
            rule.mainClock.advanceTimeByFrame()
        }
    }

    @Test
    fun aPictureThatArrivesLateFadesInOverTheDisc() {
        val state = setWidget(MusicWidgetState.Playing(track()))
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track(artwork = picture(Blue))) }
        rule.mainClock.advanceTimeBy(32)
        val midway = blue(pixel(ArtworkX, ArtworkY))
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        val settled = blue(pixel(ArtworkX, ArtworkY))
        assertTrue("part way in at $midway of $settled", midway in 60 until settled)
        assertTrue(settled > 250)
    }

    // State change

    @Test
    fun givenAccessTheTrackFadesInWhereTheMessageWas() {
        val state = setWidget(MusicWidgetState.NoAccess)
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track()) }
        rule.mainClock.advanceTimeBy(40)
        rule.onNodeWithText("See what's playing").assertExists()
        rule.onNodeWithText("Slow Light").assertExists()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNodeWithText("See what's playing").assertDoesNotExist()
    }

    // Layout and taps

    @Test
    fun atTwoByTwoTheWordsAndAllThreeControlsFit() {
        setWidget(MusicWidgetState.Playing(track()), width = 176, height = 220)
        val title = rule.onNodeWithText("Slow Light", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("the title has the plate's width: ${title.right - title.left}", title.right - title.left > 80.dp)
        for (label in listOf("Previous track", "Pause", "Next track")) {
            val bounds = rule.onNodeWithContentDescription(label).getUnclippedBoundsInRoot()
            assertEquals(48f, (bounds.right - bounds.left).value, 0.5f)
            assertTrue(bounds.left >= 0.dp && bounds.right <= 176.dp && bounds.bottom <= 220.dp)
        }
    }

    @Test
    fun aTinyWidgetKeepsOnlyPlay() {
        setWidget(MusicWidgetState.Playing(track()), width = 113, height = 154)
        rule.onNodeWithContentDescription("Pause").assertExists()
        rule.onNode(hasContentDescription("Next track")).assertDoesNotExist()
    }

    @Test
    fun playIsNotATapOnThePlate() {
        setWidget(MusicWidgetState.Playing(track()))
        rule.onNodeWithContentDescription("Pause").performClick()
        assertEquals(listOf(MediaCommand.PlayPause), commands)
        assertEquals(0, opens)
        rule.onNodeWithTag(Tag).performTouchInput { click(androidx.compose.ui.geometry.Offset(ArtworkX.toFloat(), ArtworkY.toFloat())) }
        assertEquals(1, opens)
    }

    // The progress line

    @Test
    fun theLeadingDotTakesTheRemainder() {
        assertEquals(1f, progressDotLevel(index = 2, litDots = 3.25f), 0f)
        assertEquals(0.25f, progressDotLevel(index = 3, litDots = 3.25f), 1e-4f)
        assertEquals(0f, progressDotLevel(index = 4, litDots = 3.25f), 0f)
    }

    @Test
    fun onlyMoreThanADotIsAJump() {
        assertFalse(progressJumps(shown = 3f, target = 3.9f))
        assertFalse(progressJumps(shown = 3f, target = 4f))
        assertTrue(progressJumps(shown = 3f, target = 4.1f))
        assertTrue(progressJumps(shown = 9f, target = 0f))
    }

    @Test
    fun aSeekRunsTheLineAndANewSeekTakesOverFromThere() {
        val fraction = setLine(0f)
        rule.mainClock.autoAdvance = false
        change { fraction.floatValue = 1f }
        rule.mainClock.advanceTimeBy(24)
        val midway = litDots()
        assertTrue("part way: $midway", midway in 1..19)

        change { fraction.floatValue = 0f }
        assertTrue("turns back from $midway, now ${litDots()}", litDots() in 1..19)
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(0, litDots())
    }

    @Test
    fun aStepWithinADotAndASeekWithAnimationsOffShowAtOnce() {
        disableAnimations()
        val fraction = setLine(0f)
        rule.mainClock.autoAdvance = false
        change { fraction.floatValue = 1f }
        assertEquals(20, litDots())
    }

    @Test
    fun theLineSpeaksItsPosition() {
        setWidget(MusicWidgetState.Playing(track().copy(progress = { 0.5f }, spokenProgress = { "1:15 of 3:45" })))
        rule.onNodeWithText("Slow Light").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1:15 of 3:45"))
    }

    /** How many of the line's 20 dots are at least half lit. */
    private fun litDots(): Int {
        val bitmap = rule.onNodeWithTag(Tag).captureToImage().asAndroidBitmap()
        return (0 until 20).count { index -> red(bitmap.getPixel(index * 6 + 3, 3)) > 150 }
    }

    private companion object {
        const val Tag = "widget"
        const val Red = 0xFFFF0000.toInt()
        const val Blue = 0xFF0000FF.toInt()

        /** The middle of the artwork at 4 x 2: 16 in, 120 across. */
        const val ArtworkX = 76
        const val ArtworkY = 76
    }
}
