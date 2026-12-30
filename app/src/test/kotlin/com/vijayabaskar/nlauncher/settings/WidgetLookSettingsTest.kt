package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.homegrid.normalized
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLookSettingsTest {
    private val music = PlacedWidget(
        appWidgetId = -1,
        provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Music),
        page = 0,
        x = 0,
        y = 0,
        spanX = 2,
        spanY = 2,
        shape = WidgetShape.Circle,
        face = WidgetFace.MusicArtwork,
    )

    @Test
    fun `a chosen shape and face round trip and an old widget reads as auto`() {
        val read = SettingsJson.decode(
            SettingsJson.encode(LauncherSettings(home = HomeSettings(showClock = false, tiles = emptyList(), widgets = listOf(music)))),
        ).home.widgets.single()
        assertEquals(WidgetShape.Circle, read.shape)
        assertEquals(WidgetFace.MusicArtwork, read.face)

        val old = SettingsJson.decode(
            """{"home":{"showClock":false,"tiles":[],"widgets":[{"appWidgetId":-1,"provider":"nlauncher:builtin:music","spanX":2,"spanY":2}]}}""",
        ).home.widgets.single()
        assertEquals(WidgetShape.Auto, old.shape)
        assertEquals(WidgetFace.Auto, old.face)
    }

    @Test
    fun `an unknown stored shape or face reads as auto`() {
        val read = SettingsJson.decode(
            """{"home":{"showClock":false,"tiles":[],"widgets":[{"appWidgetId":-1,"provider":"nlauncher:builtin:music","spanX":2,"spanY":2,"shape":"Hexagon","face":"Hologram"}]}}""",
        ).home.widgets.single()
        assertEquals(WidgetShape.Auto, read.shape)
        assertEquals(WidgetFace.Auto, read.face)
    }

    @Test
    fun `a shape that no longer fits its span is cleared on read`() {
        val read = SettingsJson.decode(
            """{"home":{"showClock":false,"tiles":[],"widgets":[{"appWidgetId":-1,"provider":"nlauncher:builtin:music","spanX":4,"spanY":1,"shape":"Circle"}]}}""",
        ).home.widgets.single()
        assertEquals(WidgetShape.Auto, read.shape)

        val normalized = HomeSettings(
            showClock = false,
            tiles = emptyList(),
            widgets = listOf(music.copy(spanX = 4, spanY = 1)),
        ).normalized(emptyList())
        assertEquals(WidgetShape.Auto, normalized.widgets.single().shape)
    }
}
