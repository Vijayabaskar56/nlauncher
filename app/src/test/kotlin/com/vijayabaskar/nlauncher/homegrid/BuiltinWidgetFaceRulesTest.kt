package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinWidgetFaceRulesTest {
    private fun placed(kind: BuiltinWidgetKind, face: WidgetFace = WidgetFace.Auto) = PlacedWidget(
        appWidgetId = -1,
        provider = PlacedWidget.builtinProvider(kind),
        page = 0,
        x = 0,
        y = 0,
        spanX = 2,
        spanY = 2,
        face = face,
    )

    private fun home(
        clockFace: ClockFace = ClockFace.DotDigital,
        widgets: List<PlacedWidget> = emptyList(),
    ) = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = HomeLayout(columns = 4, rows = 5),
        tiles = emptyList(),
        widgets = widgets,
        clockFace = clockFace,
    )

    @Test
    fun `each multi-face widget lists its faces in tap order`() {
        assertEquals(
            listOf(WidgetFace.MusicPlayer, WidgetFace.MusicArtwork),
            BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Music),
        )
        assertEquals(
            listOf(WidgetFace.ClockDotDigital, WidgetFace.ClockDotAnalog, WidgetFace.ClockMinimal),
            BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Clock),
        )
        assertEquals(
            listOf(WidgetFace.WeatherNow, WidgetFace.WeatherHours),
            BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Weather),
        )
        assertEquals(
            listOf(WidgetFace.CalendarAgenda, WidgetFace.CalendarDate),
            BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Calendar),
        )
        assertEquals(listOf(WidgetFace.Auto), BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Favorites))
        assertEquals(listOf(WidgetFace.Auto), BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Notes))
        assertTrue(BuiltinWidgetFaces.facesFor(null).isEmpty())
    }

    @Test
    fun `auto and a face from another kind fall back to the kind's first face`() {
        assertEquals(
            WidgetFace.MusicPlayer,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Music, WidgetFace.Auto),
        )
        assertEquals(
            WidgetFace.WeatherNow,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Weather, WidgetFace.MusicArtwork),
        )
        assertEquals(
            WidgetFace.CalendarAgenda,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Calendar, WidgetFace.Auto),
        )
        assertEquals(
            WidgetFace.Auto,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Favorites, WidgetFace.Auto),
        )
        assertNull(BuiltinWidgetFaces.effective(null, WidgetFace.Auto))
    }

    @Test
    fun `the clock follows the clock setting until its own face is chosen`() {
        assertEquals(
            WidgetFace.ClockDotAnalog,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Clock, WidgetFace.Auto, ClockFace.DotAnalog),
        )
        assertEquals(
            WidgetFace.ClockMinimal,
            BuiltinWidgetFaces.effective(BuiltinWidgetKind.Clock, WidgetFace.ClockMinimal, ClockFace.DotAnalog),
        )
        assertEquals(ClockFace.DotAnalog, BuiltinWidgetFaces.clockFaceOf(WidgetFace.ClockDotAnalog))
        assertEquals(WidgetFace.ClockMinimal, BuiltinWidgetFaces.faceOf(ClockFace.Minimal))
        assertNull(BuiltinWidgetFaces.clockFaceOf(WidgetFace.MusicPlayer))
    }

    @Test
    fun `next cycles through every face and wraps around`() {
        assertEquals(WidgetFace.MusicArtwork, BuiltinWidgetFaces.next(BuiltinWidgetKind.Music, WidgetFace.MusicPlayer))
        assertEquals(WidgetFace.MusicPlayer, BuiltinWidgetFaces.next(BuiltinWidgetKind.Music, WidgetFace.MusicArtwork))
        assertEquals(WidgetFace.ClockDotAnalog, BuiltinWidgetFaces.next(BuiltinWidgetKind.Clock, WidgetFace.ClockDotDigital))
        assertEquals(WidgetFace.ClockMinimal, BuiltinWidgetFaces.next(BuiltinWidgetKind.Clock, WidgetFace.ClockDotAnalog))
        assertEquals(WidgetFace.ClockDotDigital, BuiltinWidgetFaces.next(BuiltinWidgetKind.Clock, WidgetFace.ClockMinimal))
        assertEquals(WidgetFace.WeatherNow, BuiltinWidgetFaces.next(BuiltinWidgetKind.Weather, WidgetFace.WeatherHours))
        assertEquals(WidgetFace.CalendarAgenda, BuiltinWidgetFaces.next(BuiltinWidgetKind.Calendar, WidgetFace.CalendarDate))
    }

    @Test
    fun `a kind with one face cycles to itself and one without faces has none`() {
        assertEquals(WidgetFace.Auto, BuiltinWidgetFaces.next(BuiltinWidgetKind.Favorites, WidgetFace.Auto))
        assertEquals(WidgetFace.Auto, BuiltinWidgetFaces.next(BuiltinWidgetKind.Notes, WidgetFace.Auto))
        assertNull(BuiltinWidgetFaces.next(null, WidgetFace.Auto))
        assertFalse(BuiltinWidgetFaces.hasMultiple(BuiltinWidgetKind.Favorites))
        assertTrue(BuiltinWidgetFaces.hasMultiple(BuiltinWidgetKind.Music))
    }

    @Test
    fun `cycling a placed widget from its clock setting stores the next face`() {
        val start = home(clockFace = ClockFace.DotAnalog, widgets = listOf(placed(BuiltinWidgetKind.Clock)))
        val next = HomeGrid.cyclingWidgetFace(start, -1)
        assertEquals(WidgetFace.ClockMinimal, next.widgets.single().face)
        val wrapped = HomeGrid.cyclingWidgetFace(next, -1)
        assertEquals(WidgetFace.ClockDotDigital, wrapped.widgets.single().face)
    }

    @Test
    fun `cycling a widget with no faces leaves home unchanged`() {
        val start = home(widgets = listOf(placed(BuiltinWidgetKind.Favorites)))
        assertEquals(start, HomeGrid.cyclingWidgetFace(start, -1))
        assertEquals(start, HomeGrid.cyclingWidgetFace(start, -99))
    }

    @Test
    fun `picking the face a clock already shows leaves it following the Home clock`() {
        val start = home(clockFace = ClockFace.DotAnalog, widgets = listOf(placed(BuiltinWidgetKind.Clock)))
        assertEquals(WidgetFace.Auto, start.widgets.single().face)
        val same = HomeGrid.changingWidgetFace(start, -1, WidgetFace.ClockDotAnalog)
        assertEquals("Auto stays Auto", start, same)
        val chosen = HomeGrid.changingWidgetFace(start, -1, WidgetFace.ClockMinimal)
        assertEquals(WidgetFace.ClockMinimal, chosen.widgets.single().face)
        assertEquals(
            "Follow Home clock goes back to Auto",
            WidgetFace.Auto,
            HomeGrid.changingWidgetFace(chosen, -1, WidgetFace.Auto).widgets.single().face,
        )
    }

    @Test
    fun `picking a face the widget already shows writes nothing`() {
        val start = home(widgets = listOf(placed(BuiltinWidgetKind.Music)))
        assertEquals(start, HomeGrid.changingWidgetFace(start, -1, WidgetFace.MusicPlayer))
    }

    @Test
    fun `the sheet offers a clock the Follow Home clock choice`() {
        assertEquals(
            listOf(WidgetFace.Auto, WidgetFace.ClockDotDigital, WidgetFace.ClockDotAnalog, WidgetFace.ClockMinimal),
            BuiltinWidgetFaces.sheetFacesFor(BuiltinWidgetKind.Clock),
        )
        assertEquals(
            listOf(WidgetFace.MusicPlayer, WidgetFace.MusicArtwork),
            BuiltinWidgetFaces.sheetFacesFor(BuiltinWidgetKind.Music),
        )
    }
}
