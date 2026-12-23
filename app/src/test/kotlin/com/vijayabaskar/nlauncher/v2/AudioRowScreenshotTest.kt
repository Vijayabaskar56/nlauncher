package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.ui.AudioPlayButton
import com.vijayabaskar.nlauncher.ui.AudioPreview
import com.vijayabaskar.nlauncher.ui.AudioProgress
import com.vijayabaskar.nlauncher.ui.DocumentsAccessRow
import com.vijayabaskar.nlauncher.ui.StopWhenUnlisted
import com.vijayabaskar.nlauncher.ui.audioProgressLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A sound row's own parts, playing and not, and the row that offers access to documents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class AudioRowScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class FakePreview(playing: String? = null) : AudioPreview {
        override var playingUri: String? by mutableStateOf(playing)
        override var positionMs: Long by mutableLongStateOf(72_000L)
        override var durationMs: Long by mutableLongStateOf(184_000L)
        override fun toggle(uri: String) {
            playingUri = if (playingUri == uri) null else uri
        }
        override fun stop() {
            playingUri = null
        }
    }

    private val song = FileItem(contentUri = "content://media/external/audio/media/1", name = "Harbour.mp3", kind = FileKind.Audio, durationMs = 184_000)
    private val memo = song.copy(contentUri = "content://media/external/audio/media/2", name = "Memo.m4a")

    @Test
    fun audioRowDark() = captureSheet("search-audio-row-dark", ThemeMode.Dark)

    @Test
    fun audioRowLight() = captureSheet("search-audio-row-light", ThemeMode.Light)

    private fun captureSheet(screen: String, mode: ThemeMode) {
        val preview = FakePreview(playing = song.contentUri)
        V2Screenshot.capture(rule = composeRule, screen = screen, heightDp = SHEET_HEIGHT_DP) {
            NLauncherTheme(ThemeSettings(mode = mode)) {
                Column(
                    Modifier.fillMaxSize().background(LauncherTheme.colors.bg).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoundRow(song, preview)
                    SoundRow(memo, preview)
                    SoundRow(memo, preview, isLit = true)
                    DocumentsAccessRow(onAllow = {})
                }
            }
        }
    }

    @Composable
    private fun SoundRow(file: FileItem, preview: AudioPreview, isLit: Boolean = false) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).background(LauncherTheme.colors.let { colors -> if (isLit) colors.tile2 else colors.tile })
                .audioProgressLine(file, preview),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(file.name, style = LauncherTheme.typography.title, color = LauncherTheme.colors.text)
                if (preview.playingUri == file.contentUri) {
                    AudioProgress(file, preview)
                } else {
                    Text("2.4 MB", style = LauncherTheme.typography.subtitle, color = LauncherTheme.colors.text2)
                }
            }
            AudioPlayButton(file, preview, onLitRow = isLit)
        }
    }

    @Test
    fun theButtonIsNamedAfterItsFileAndSwitchesBetweenPlayAndPause() {
        val preview = FakePreview()
        composeRule.setContent { NLauncherTheme(ThemeSettings()) { AudioPlayButton(song, preview) } }

        composeRule.onNodeWithContentDescription("Play Harbour.mp3").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithContentDescription("Pause Harbour.mp3").assertIsDisplayed().performClick()

        composeRule.onNodeWithContentDescription("Play Harbour.mp3").assertIsDisplayed()
    }

    @Test
    fun aTickRecomposesNothingAroundTheTimeAndTheLineKeepsItsHeight() {
        val preview = FakePreview(playing = song.contentUri)
        var rowCompositions = 0
        composeRule.setContent {
            NLauncherTheme(ThemeSettings()) {
                Column(Modifier.audioProgressLine(song, preview)) {
                    SideEffect { rowCompositions++ }
                    AudioProgress(song, preview, Modifier.testTag("time"))
                    Text("2.4 MB", style = LauncherTheme.typography.subtitle, modifier = Modifier.testTag("size"))
                }
            }
        }
        composeRule.onNodeWithText("1:12 / 3:04").assertIsDisplayed()
        assertEquals(heightOf("size"), heightOf("time"))

        preview.positionMs = 73_000
        composeRule.waitForIdle()

        composeRule.onNodeWithText("1:13 / 3:04").assertIsDisplayed()
        assertEquals(1, rowCompositions)
    }

    private fun heightOf(tag: String): Int = composeRule.onNodeWithTag(tag).fetchSemanticsNode().size.height

    @Test
    fun aSoundStopsOnceItsRowIsGoneAndNotBefore() {
        val preview = FakePreview()
        var listed by mutableStateOf(setOf(song.contentUri, memo.contentUri))
        composeRule.setContent { StopWhenUnlisted(preview) { uri -> uri in listed } }

        preview.toggle(song.contentUri)
        listed = setOf(song.contentUri)
        composeRule.waitForIdle()
        assertEquals(song.contentUri, preview.playingUri)

        listed = setOf(memo.contentUri)
        composeRule.waitForIdle()
        assertNull(preview.playingUri)
    }

    private companion object {
        const val SHEET_HEIGHT_DP = 300
    }
}
