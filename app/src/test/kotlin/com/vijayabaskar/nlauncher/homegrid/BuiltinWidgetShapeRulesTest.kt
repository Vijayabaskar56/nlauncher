package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinWidgetShapeRulesTest {
    private fun home(
        layout: HomeLayout = HomeLayout(columns = 6, rows = 6),
        widgets: List<PlacedWidget> = emptyList(),
    ) = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = layout,
        tiles = emptyList(),
        widgets = widgets,
    )

    private fun music(shape: WidgetShape, spanX: Int, spanY: Int) = PlacedWidget(
        appWidgetId = -1,
        provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Music),
        page = 0,
        x = 0,
        y = 0,
        spanX = spanX,
        spanY = spanY,
        shape = shape,
    )

    @Test
    fun `auto and rounded square fit every span`() {
        for (spanX in 1..4) {
            for (spanY in 1..4) {
                assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Auto, spanX, spanY))
                assertTrue(BuiltinWidgetShapes.fits(WidgetShape.RoundedSquare, spanX, spanY))
            }
        }
    }

    @Test
    fun `circle fits square spans only`() {
        assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Circle, 2, 2))
        assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Circle, 3, 3))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Circle, 2, 1))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Circle, 4, 2))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Circle, 1, 2))
    }

    @Test
    fun `pill fits one-cell-thick spans at least two cells long`() {
        assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Pill, 2, 1))
        assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Pill, 4, 1))
        assertTrue(BuiltinWidgetShapes.fits(WidgetShape.Pill, 1, 2))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Pill, 2, 2))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Pill, 3, 2))
        assertFalse(BuiltinWidgetShapes.fits(WidgetShape.Pill, 1, 1))
    }

    @Test
    fun `the menu offers only the shapes the span fits`() {
        assertEquals(
            listOf(WidgetShape.Auto, WidgetShape.RoundedSquare, WidgetShape.Circle),
            BuiltinWidgetShapes.allowed(2, 2),
        )
        assertEquals(
            listOf(WidgetShape.Auto, WidgetShape.RoundedSquare, WidgetShape.Pill),
            BuiltinWidgetShapes.allowed(4, 1),
        )
        assertEquals(
            listOf(WidgetShape.Auto, WidgetShape.RoundedSquare, WidgetShape.Pill),
            BuiltinWidgetShapes.allowed(1, 2),
        )
        assertEquals(
            listOf(WidgetShape.Auto, WidgetShape.RoundedSquare),
            BuiltinWidgetShapes.allowed(3, 2),
        )
    }

    @Test
    fun `an invalid shape becomes auto`() {
        assertEquals(WidgetShape.Auto, BuiltinWidgetShapes.sanitized(WidgetShape.Circle, 4, 1))
        assertEquals(WidgetShape.Auto, BuiltinWidgetShapes.sanitized(WidgetShape.Pill, 2, 2))
        assertEquals(WidgetShape.Circle, BuiltinWidgetShapes.sanitized(WidgetShape.Circle, 2, 2))
        assertEquals(WidgetShape.Pill, BuiltinWidgetShapes.sanitized(WidgetShape.Pill, 4, 1))
    }

    @Test
    fun `auto resolves to the kind's default while an explicit shape wins`() {
        assertEquals(
            WidgetShape.Circle,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Weather, WidgetShape.Auto, 2, 2),
        )
        assertEquals(
            WidgetShape.RoundedSquare,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Weather, WidgetShape.Auto, 4, 2),
        )
        assertEquals(
            WidgetShape.RoundedSquare,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Weather, WidgetShape.RoundedSquare, 2, 2),
        )
        assertEquals(
            WidgetShape.RoundedSquare,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Music, WidgetShape.Auto, 2, 2),
        )
        assertEquals(
            WidgetShape.Pill,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Music, WidgetShape.Pill, 4, 1),
        )
        assertEquals(
            WidgetShape.RoundedSquare,
            BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Music, WidgetShape.Pill, 2, 2),
        )
    }

    @Test
    fun `resizing a widget to a span its shape no longer fits falls back to auto`() {
        val start = home(widgets = listOf(music(WidgetShape.Circle, 2, 2)))
        val widened = HomeGrid.resizingWidget(start, -1, 4, 2).widgets.single()
        assertEquals(WidgetShape.Auto, widened.shape)

        val back = HomeGrid.resizingWidget(home(widgets = listOf(music(WidgetShape.Circle, 2, 2))), -1, 3, 3).widgets.single()
        assertEquals(WidgetShape.Circle, back.shape)

        val pill = HomeGrid.resizingWidget(home(widgets = listOf(music(WidgetShape.Pill, 4, 1))), -1, 2, 2).widgets.single()
        assertEquals(WidgetShape.Auto, pill.shape)
    }

    @Test
    fun `changing the grid also clears a shape that no longer fits`() {
        val start = home(
            layout = HomeLayout(columns = 4, rows = 5),
            widgets = listOf(music(WidgetShape.Circle, 4, 2).copy(spanX = 2, spanY = 2)),
        )
        val result = HomeGrid.withGrid(start, columns = 5, rows = 5)
        assertTrue(result is HomeResult.Placed)
        val widget = (result as HomeResult.Placed).home.widgets.single()
        assertEquals(WidgetShape.Circle, widget.shape)

        val wide = home(
            layout = HomeLayout(columns = 4, rows = 5),
            widgets = listOf(music(WidgetShape.Pill, 4, 1)),
        )
        val reshaped = HomeGrid.withGrid(wide, columns = 3, rows = 5) as HomeResult.Placed
        assertEquals(WidgetShape.Pill, reshaped.home.widgets.single().shape)
    }

    @Test
    fun `the grid does not keep an invalid stored shape`() {
        val start = home(
            layout = HomeLayout(columns = 4, rows = 5),
            widgets = listOf(music(WidgetShape.Circle, 2, 1)),
        )
        val normalized = start.normalized(emptyList())
        assertEquals(WidgetShape.Auto, normalized.widgets.single().shape)
    }
}
