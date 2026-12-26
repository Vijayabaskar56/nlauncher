package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every glyph the launcher draws, by name, at the size a settings row gives it, so one that drifts
 * from the set shows beside the rest. Re-record with
 * `scripts/gate.sh :app:recordRoborazziDebug --tests '*GlyphSheetScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w920dp-h1200dp-xhdpi")
class GlyphSheetScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun glyphs() {
        val rows = everyGlyph().chunked(COLUMNS)
        V2Screenshot.capture(
            composeRule,
            screen = "glyphs-${theme.name.lowercase()}",
            widthDp = COLUMNS * CELL_WIDTH + 2 * MARGIN,
            heightDp = rows.size * ROW_HEIGHT + 2 * MARGIN,
            density = 2f,
        ) {
            NLauncherTheme(ThemeSpec(mode = theme), surface = V2Surface.Page) {
                Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg).padding(MARGIN.dp)) {
                    rows.forEach { row -> GlyphRow(row) }
                }
            }
        }
    }

    @Composable
    private fun GlyphRow(glyphs: List<Pair<String, ImageVector>>) {
        Row(Modifier.padding(vertical = 8.dp)) {
            glyphs.forEach { (name, glyph) ->
                Column(
                    modifier = Modifier.width(CELL_WIDTH.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    V2Icon(glyph, V2Spacing.pageGlyph, LauncherTheme.colors.text)
                    Text(
                        text = name,
                        style = LauncherTheme.typography.accessory,
                        color = LauncherTheme.colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    companion object {
        private const val COLUMNS = 8
        private const val CELL_WIDTH = 108
        private const val ROW_HEIGHT = 60
        private const val MARGIN = 16

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Light), arrayOf(ThemeMode.Dark))
    }
}
