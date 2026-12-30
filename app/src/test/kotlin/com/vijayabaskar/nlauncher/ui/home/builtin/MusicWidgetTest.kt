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
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.ui.home.MediaCard
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun anotherTrackAndItsPictureAreThereInOneFrame() {
        val state = setWidget(MusicWidgetState.Playing(track("First", picture(Red))))
        rule.mainClock.autoAdvance = false

        change { state.value = MusicWidgetState.Playing(track("Second", picture(Blue))) }
        rule.onAllNodesWithText("First").assertCountEquals(0)
        rule.onAllNodesWithText("Second").assertCountEquals(1)
        val shown = pixel(ArtworkX, ArtworkY)
        assertTrue("only the new picture: ${shown.toUInt().toString(16)}", blue(shown) > 250 && red(shown) < 5)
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
    fun aPictureThatArrivesLateTakesTheDiscsPlaceInOneFrame() {
        val state = setWidget(MusicWidgetState.Playing(track()))
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track(artwork = picture(Blue))) }
        assertTrue(blue(pixel(ArtworkX, ArtworkY)) > 250)
    }

    // State change

    @Test
    fun givenAccessTheTrackIsThereInOneFrame() {
        val state = setWidget(MusicWidgetState.NoAccess)
        rule.mainClock.autoAdvance = false
        change { state.value = MusicWidgetState.Playing(track()) }
        rule.onNodeWithText("See what's playing").assertDoesNotExist()
        rule.onNodeWithText("Slow Light").assertExists()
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

    @Test
    fun tappingTheBodyCyclesToAlbumArtWhilePlayStillControlsTheTrack() {
        val face = mutableStateOf(WidgetFace.MusicPlayer)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                Box(Modifier.size(364.dp, 220.dp).testTag(Tag)) {
                    MusicWidgetContent(
                        state = MusicWidgetState.Playing(track(artwork = picture(Red))),
                        onAllow = {},
                        onOpen = { opens++ },
                        onCommand = { command -> commands += command },
                        face = face.value,
                        onCycleFace = {
                            face.value = if (face.value == WidgetFace.MusicPlayer) WidgetFace.MusicArtwork else WidgetFace.MusicPlayer
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag(Tag).performTouchInput { click(androidx.compose.ui.geometry.Offset(ArtworkX.toFloat(), ArtworkY.toFloat())) }
        rule.waitForIdle()
        assertEquals(WidgetFace.MusicArtwork, face.value)
        assertEquals(0, opens)

        rule.onNodeWithContentDescription("Pause").assertDoesNotExist()
        rule.onNodeWithTag(Tag).performTouchInput { click(androidx.compose.ui.geometry.Offset(200f, 100f)) }
        rule.waitForIdle()
        assertEquals(WidgetFace.MusicPlayer, face.value)
        rule.onNodeWithContentDescription("Pause").performClick()
        assertEquals(listOf(MediaCommand.PlayPause), commands)
        assertEquals(WidgetFace.MusicPlayer, face.value)
    }

    // The progress line

    @Test
    fun theLeadingDotTakesTheRemainder() {
        assertEquals(1f, progressDotLevel(index = 2, litDots = 3.25f), 0f)
        assertEquals(0.25f, progressDotLevel(index = 3, litDots = 3.25f), 1e-4f)
        assertEquals(0f, progressDotLevel(index = 4, litDots = 3.25f), 0f)
    }

    @Test
    fun aSeekShowsInOneFrame() {
        val fraction = setLine(0f)
        rule.mainClock.autoAdvance = false
        change { fraction.floatValue = 1f }
        assertEquals(20, litDots())
        change { fraction.floatValue = 0f }
        assertEquals(0, litDots())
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
