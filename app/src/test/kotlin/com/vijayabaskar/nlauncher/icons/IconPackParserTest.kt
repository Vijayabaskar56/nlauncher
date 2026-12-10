package com.vijayabaskar.nlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

class IconPackParserTest {
    private fun xml(text: String): XmlPullParser = KXmlParser().apply { setInput(StringReader(text)) }

    private fun appFilter(body: String): AppFilter =
        IconPackParser.parseAppFilter(xml("<?xml version=\"1.0\"?><resources>$body</resources>"))

    @Test
    fun readsItemsKeyedByPackageAndClass() {
        val filter = appFilter(
            """
            <item component="ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}" drawable="chrome"/>
            <item component="ComponentInfo{org.example/org.example.Home}" drawable="example"/>
            """,
        )

        assertEquals(
            mapOf(
                "com.android.chrome/com.google.android.apps.chrome.Main" to "chrome",
                "org.example/org.example.Home" to "example",
            ),
            filter.componentDrawables,
        )
    }

    @Test
    fun expandsTheShortClassForm() {
        val filter = appFilter("""<item component="ComponentInfo{org.example/.Home}" drawable="example"/>""")

        assertEquals(mapOf("org.example/org.example.Home" to "example"), filter.componentDrawables)
    }

    @Test
    fun keepsTheFirstEntryForAComponentListedTwice() {
        val filter = appFilter(
            """
            <item component="ComponentInfo{org.example/org.example.Home}" drawable="first"/>
            <item component="ComponentInfo{org.example/org.example.Home}" drawable="second"/>
            """,
        )

        assertEquals("first", filter.componentDrawables["org.example/org.example.Home"])
    }

    @Test
    fun skipsItemsWithAMalformedComponentOrNoDrawable() {
        val filter = appFilter(
            """
            <item component="org.example/org.example.Home" drawable="no_wrapper"/>
            <item component="ComponentInfo{org.example}" drawable="no_class"/>
            <item component="ComponentInfo{/org.example.Home}" drawable="no_package"/>
            <item component="ComponentInfo{org.example/org.example.Home}" drawable=""/>
            <item component="ComponentInfo{org.example/org.example.Home}"/>
            <item drawable="no_component"/>
            <item component="ComponentInfo{org.ok/org.ok.Main}" drawable="ok"/>
            """,
        )

        assertEquals(mapOf("org.ok/org.ok.Main" to "ok"), filter.componentDrawables)
    }

    @Test
    fun listsItemDrawablesOnceInFileOrder() {
        val filter = appFilter(
            """
            <item component="ComponentInfo{a/a.A}" drawable="shared"/>
            <item component="ComponentInfo{b/b.B}" drawable="other"/>
            <item component="ComponentInfo{c/c.C}" drawable="shared"/>
            """,
        )

        assertEquals(listOf("shared", "other"), filter.drawables)
    }

    @Test
    fun readsCalendarPrefixes() {
        val filter = appFilter(
            """<calendar component="ComponentInfo{com.google.android.calendar/com.android.calendar.AllInOneActivity}" prefix="themed_icon_calendar_"/>""",
        )

        assertEquals(
            mapOf("com.google.android.calendar/com.android.calendar.AllInOneActivity" to "themed_icon_calendar_"),
            filter.calendarPrefixes,
        )
    }

    @Test
    fun readsBackMaskUponAndScale() {
        val filter = appFilter(
            """
            <iconback img1="back_a" img2="back_b"/>
            <iconmask img1="mask"/>
            <iconupon img1="upon"/>
            <scale factor="0.82"/>
            """,
        )

        assertEquals(IconTreatment(listOf("back_a", "back_b"), listOf("mask"), listOf("upon"), 0.82f), filter.treatment)
    }

    @Test
    fun ignoresAttributesThatAreNotImages() {
        val filter = appFilter("""<iconback img1="back" note="not an image"/>""")

        assertEquals(listOf("back"), filter.treatment.backs)
    }

    @Test
    fun ignoresAScaleThatIsNotUsable() {
        for (factor in listOf("abc", "0", "-0.5", "NaN", "Infinity", "2.5", "")) {
            assertEquals("factor $factor", 1f, appFilter("""<scale factor="$factor"/>""").treatment.scale)
        }
    }

    @Test
    fun aPackWithNoTreatmentHasAnEmptyOne() {
        assertTrue(appFilter("""<item component="ComponentInfo{a/a.A}" drawable="a"/>""").treatment.isEmpty)
    }

    @Test
    fun malformedXmlKeepsWhatWasReadBeforeTheError() {
        val filter = IconPackParser.parseAppFilter(
            xml(
                """
                <resources>
                <item component="ComponentInfo{a/a.A}" drawable="first"/>
                <item component="ComponentInfo{b/b.B}" drawable="second"
                <item component="ComponentInfo{c/c.C}" drawable="third"/>
                """,
            ),
        )

        assertEquals(mapOf("a/a.A" to "first"), filter.componentDrawables)
    }

    @Test
    fun emptyAndGarbageInputGiveAnEmptyFilter() {
        assertEquals(AppFilter(), IconPackParser.parseAppFilter(xml("")))
        assertEquals(AppFilter(), IconPackParser.parseAppFilter(xml("this is not xml at all <<<")))
    }

    @Test
    fun drawableListReadsItemsOnceAndSkipsCategories() {
        val drawables = IconPackParser.parseDrawableList(
            xml(
                """
                <resources>
                <version>1</version>
                <category title="A"/>
                <item drawable="alpha"/>
                <item drawable="beta"/>
                <item drawable="alpha"/>
                <item drawable=" "/>
                </resources>
                """,
            ),
        )

        assertEquals(listOf("alpha", "beta"), drawables)
    }

    @Test
    fun drawableListKeepsWhatWasReadBeforeAnError() {
        val drawables = IconPackParser.parseDrawableList(xml("""<resources><item drawable="alpha"/><item drawable="""))

        assertEquals(listOf("alpha"), drawables)
    }

    @Test
    fun grayscaleMapReadsOneGlyphPerPackage() {
        val glyphs = IconPackParser.parseGrayscaleMap(
            xml(
                """
                <icons>
                <icon drawable="@drawable/files_foreground" package="com.coloros.files" name="Files"/>
                <icon drawable="@drawable/other" package="com.coloros.files"/>
                <icon drawable="@drawable/camera_foreground" package="com.example.camera"/>
                <icon drawable="@array/clock" package="com.example.clock"/>
                <icon drawable="@drawable/no_package"/>
                </icons>
                """,
            ),
        ) { reference -> (reference as? DrawableReference.Name)?.name }

        assertEquals(
            mapOf("com.coloros.files" to "files_foreground", "com.example.camera" to "camera_foreground"),
            glyphs,
        )
    }

    @Test
    fun grayscaleMapPassesCompiledReferencesToTheResolver() {
        val glyphs = IconPackParser.parseGrayscaleMap(
            xml("""<icons><icon drawable="@2131230900" package="com.example"/></icons>"""),
        ) { reference -> if (reference == DrawableReference.ResourceId(2131230900)) "resolved" else null }

        assertEquals(mapOf("com.example" to "resolved"), glyphs)
    }

    @Test
    fun parsesEveryDrawableReferenceForm() {
        assertEquals(DrawableReference.Name("plain"), IconPackParser.parseDrawableReference("plain"))
        assertEquals(DrawableReference.Name("vector"), IconPackParser.parseDrawableReference("@drawable/vector"))
        assertEquals(DrawableReference.Name("icon"), IconPackParser.parseDrawableReference("@mipmap/icon"))
        assertEquals(DrawableReference.Name("icon"), IconPackParser.parseDrawableReference("@app.pack:drawable/icon"))
        assertEquals(DrawableReference.ResourceId(2131230900), IconPackParser.parseDrawableReference("@2131230900"))
        assertEquals(DrawableReference.ResourceId(0x7f080001), IconPackParser.parseDrawableReference("@0x7f080001"))
        assertNull(IconPackParser.parseDrawableReference("@array/clock"))
        assertNull(IconPackParser.parseDrawableReference("@0"))
        assertNull(IconPackParser.parseDrawableReference("@drawable/"))
        assertNull(IconPackParser.parseDrawableReference("  "))
        assertNull(IconPackParser.parseDrawableReference(null))
    }
}
