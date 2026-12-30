package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetShapes
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetSpecs
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The minimal clock face's date and time must both show and stay inside the cell for every span
 * the clock allows and every shape that span offers, at typical and dense grid cell sizes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h400dp-mdpi")
class ClockShapeLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private data class GridCells(val width: Float, val height: Float)

    private data class Case(val spanX: Int, val spanY: Int, val shape: WidgetShape, val grid: GridCells) {
        val widthDp: Float get() = grid.width * spanX + CellGapDp * (spanX - 1)
        val heightDp: Float get() = grid.height * spanY + CellGapDp * (spanY - 1)
        override fun toString(): String = "${spanX}x$spanY $shape"
    }

    private val model = ClockModel(
        time = "10:10",
        hour = 10,
        minute = 10,
        shortDate = "SUN 20 DEC",
        weekday = "Sunday",
        dayMonth = "20 December",
        alarm = null,
        description = "10:10, Sunday 20 December",
    )

    /** Every span the clock spec allows, with each shape that span fits, on a grid wide enough for it. */
    private val cases: List<Case> = buildList {
        val spec = BuiltinWidgetSpecs.of(BuiltinWidgetKind.Clock)
        for (spanX in spec.min.columns..spec.max.columns) {
            for (spanY in spec.min.rows..spec.max.rows) {
                val grid = if (spanX <= TypicalColumns) Typical else Dense
                for (shape in BuiltinWidgetShapes.allowed(spanX, spanY)) {
                    add(Case(spanX, spanY, shape, grid))
                }
            }
        }
    }

    @Test
    fun theMinimalClockDateAndTimeShowAndFitForEveryAllowedSpanAndShape() {
        assertTrue("expected clock layout cases", cases.isNotEmpty())
        val shown = mutableStateOf(cases.first())
        rule.setContent {
            val current = shown.value
            NLauncherHomeTheme(ThemeSettings(mode = ThemeMode.Dark), WallpaperTone.Dark) {
                Box(Modifier.size(current.widthDp.dp, current.heightDp.dp).testTag(CellTag)) {
                    BuiltinWidget(
                        widget = PlacedWidget(
                            appWidgetId = -1,
                            provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Clock),
                            spanX = current.spanX,
                            spanY = current.spanY,
                            shape = current.shape,
                            face = WidgetFace.ClockMinimal,
                        ),
                        modifier = Modifier.fillMaxSize(),
                        clock = { clockFace, fitToPlate, _ ->
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                HomeClockFace(
                                    face = clockFace,
                                    model = model,
                                    rowHeight = maxHeight,
                                    fitToPlate = fitToPlate,
                                )
                            }
                        },
                    )
                }
            }
        }
        for (case in cases) {
            rule.runOnUiThread { shown.value = case }
            rule.waitForIdle()
            val cell = rule.onNodeWithTag(CellTag).fetchSemanticsNode()
            val cellLeft = cell.positionInRoot.x
            val cellTop = cell.positionInRoot.y
            val cellRight = cellLeft + cell.size.width
            val cellBottom = cellTop + cell.size.height
            for (label in listOf(model.time, "Sunday, 20 December")) {
                val node = rule.onNodeWithText(label, useUnmergedTree = true)
                node.assertIsDisplayed()
                val semantics = node.fetchSemanticsNode()
                val left = semantics.positionInRoot.x
                val top = semantics.positionInRoot.y
                val right = left + semantics.size.width
                val bottom = top + semantics.size.height
                assertTrue("$case '$label' has no size: $semantics", semantics.size.width > 0 && semantics.size.height > 0)
                assertTrue(
                    "$case '$label' at [$left,$top..$right,$bottom] exceeds cell [$cellLeft,$cellTop..$cellRight,$cellBottom]",
                    left >= cellLeft - 0.5f && right <= cellRight + 0.5f &&
                        top >= cellTop - 0.5f && bottom <= cellBottom + 0.5f,
                )
            }
        }
    }

    private companion object {
        const val CellTag = "clock-cell"
        const val CellGapDp = 12f
        const val TypicalColumns = 4
        val Typical = GridCells(width = 82f, height = 104f)
        val Dense = GridCells(width = 50.7f, height = 71f)
    }
}
