package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
// Legacy Robolectric graphics measures text as almost no width; the fit check needs real metrics.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SectionLabelRowTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(widthDp: Int) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                V2SectionLabelRow(
                    title = "Results",
                    meta = "12 matches",
                    metaDetail = "best at the bottom",
                    modifier = Modifier.width(widthDp.dp),
                )
            }
        }
    }

    /** The count is measured unbounded, so it is whole when it sits inside the row, after the title. */
    private fun assertCountWhole(rowWidthDp: Int) {
        val count = rule.onNodeWithTag(SectionMetaTag, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val title = rule.onNodeWithText("Results", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("the count runs off the row: ${count.right}", count.right.value <= rowWidthDp + 0.5f)
        assertTrue("the count overlaps the title", count.left >= title.right)
        assertTrue("the count has no width", count.right > count.left)
    }

    @Test
    fun aWideRowShowsTheCountAndItsDetail() {
        show(widthDp = 412)

        assertCountWhole(412)
        rule.onNodeWithTag(SectionMetaDetailTag, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aNarrowRowDropsTheDetailAndKeepsTheCountWhole() {
        show(widthDp = 240)

        assertCountWhole(240)
        rule.onNodeWithTag(SectionMetaDetailTag, useUnmergedTree = true).assertIsNotDisplayed()
    }

    @Test
    fun screenReadersHearTheCountAndDetail() {
        show(widthDp = 240)

        rule.onNodeWithText("12 matches · best at the bottom").fetchSemanticsNode()
    }
}
