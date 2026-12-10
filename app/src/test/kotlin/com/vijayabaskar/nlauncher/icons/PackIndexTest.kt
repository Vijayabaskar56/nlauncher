package com.vijayabaskar.nlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PackIndexTest {
    private val calendarComponent = "com.google.android.calendar/com.android.calendar.AllInOneActivity"
    private val index = PackIndex(
        appFilter = AppFilter(
            componentDrawables = mapOf(
                "org.example/org.example.Home" to "example",
                calendarComponent to "calendar_static",
            ),
            calendarPrefixes = mapOf(calendarComponent to "themed_icon_calendar_"),
        ),
        glyphsByPackage = lazyOf(mapOf("org.example" to DrawableReference.Name("example_foreground"))),
        isThemedPack = true,
    )
    private val someDay = LocalDate.of(2026, 12, 10)

    @Test
    fun matchesAnAppByPackageAndClass() {
        assertEquals(PackEntry.Static("example"), index.entryFor("org.example", "org.example.Home", someDay))
    }

    @Test
    fun anotherActivityOfTheSamePackageDoesNotMatch() {
        assertNull(index.entryFor("org.example", "org.example.Settings", someDay))
        assertNull(index.entryFor("org.other", "org.example.Home", someDay))
    }

    @Test
    fun calendarResolvesToTodaysDrawableUnpadded() {
        assertEquals(
            PackEntry.Calendar("themed_icon_calendar_10", 10),
            index.entryFor("com.google.android.calendar", "com.android.calendar.AllInOneActivity", someDay),
        )
        assertEquals(
            PackEntry.Calendar("themed_icon_calendar_1", 1),
            index.entryFor("com.google.android.calendar", "com.android.calendar.AllInOneActivity", LocalDate.of(2027, 2, 1)),
        )
        assertEquals(
            PackEntry.Calendar("themed_icon_calendar_31", 31),
            index.entryFor("com.google.android.calendar", "com.android.calendar.AllInOneActivity", LocalDate.of(2026, 12, 31)),
        )
    }

    @Test
    fun glyphsAreLookedUpByPackage() {
        assertEquals(DrawableReference.Name("example_foreground"), index.glyphFor("org.example"))
        assertNull(index.glyphFor("org.other"))
    }

    @Test
    fun pickerPrefersTheDrawableListAndFallsBackToTheAppfilter() {
        val appFilter = AppFilter(componentDrawables = mapOf("a/a.A" to "alpha", "b/b.B" to "beta", "c/c.C" to "alpha"))

        assertEquals(listOf("listed"), PackIndex(appFilter, pickerList = lazyOf(listOf("listed"))).pickerDrawables)
        assertEquals(listOf("alpha", "beta"), PackIndex(appFilter).pickerDrawables)
    }

    @Test
    fun pickingAmongImagesIsStablePerApp() {
        val images = listOf("one", "two", "three")

        assertEquals(images.pickFor("org.example/.Home@0"), images.pickFor("org.example/.Home@0"))
        assertEquals("one", listOf("one").pickFor("anything"))
        assertNull(emptyList<String>().pickFor("anything"))
    }

    @Test
    fun pickingCopesWithANegativeHash() {
        val appId = "polygenelubricants" // String.hashCode() is Int.MIN_VALUE
        assertEquals(Int.MIN_VALUE, appId.hashCode())

        assertEquals("a", listOf("a", "b").pickFor(appId))
    }
}
