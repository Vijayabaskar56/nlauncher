package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagSettingsJsonTest {
    @Test
    fun tagListAndSavedResultsRoundTrip() {
        val settings = LauncherSettings(
            home = HomeSettings(showClock = false, tiles = emptyList()),
            tagList = listOf(TagEntry("Work"), TagEntry("People", pinned = false)),
            favoriteResults = listOf("1:contact:k1"),
            savedResults = mapOf(
                "1:contact:k1" to SavedResult(title = "Ada Lovelace"),
            ),
        )

        assertEquals(settings, SettingsJson.decode(SettingsJson.encode(settings)))
    }

    @Test
    fun aSnapshotAnOlderBuildStoredKeepsOnlyItsName() {
        val stored = """
            {"favoriteResults":["1:contact:k1","1:file:content://media/external/file/7"],
             "savedResults":{
               "1:contact:k1":{"title":"Ada Lovelace","subtitle":"+44 20 7946 0102","uri":"content://com.android.contacts/contacts/lookup/k1/5","imageUri":"content://com.android.contacts/contacts/5/photo"},
               "1:file:content://media/external/file/7":{"title":"Payslip.pdf","subtitle":"Downloads · 1.2 MB","uri":"content://media/external/file/7","mimeType":"application/pdf"}}}
        """.trimIndent()

        val settings = TagMigration.migrate(SettingsJson.decode(stored))
        val written = SettingsJson.encode(settings)

        assertEquals(
            mapOf(
                "1:contact:k1" to SavedResult(title = "Ada Lovelace"),
                "1:file:content://media/external/file/7" to SavedResult(title = "Payslip.pdf"),
            ),
            settings.savedResults,
        )
        listOf("7946", "lookup/k1", "photo", "Downloads", "application/pdf").forEach { leaked ->
            assertFalse("$leaked was written", leaked in written)
        }
    }

    @Test
    fun anOldSnapshotNamedByANumberOrAddressIsDroppedWhole() {
        val stored = """
            {"favoriteResults":["1:contact:k2","1:contact:k3","1:file:f"],
             "savedResults":{
               "1:contact:k2":{"title":"+44 20 7946 0999","subtitle":"+44 20 7946 0999"},
               "1:contact:k3":{"title":"grace@example.com","subtitle":"grace@example.com"},
               "1:file:f":{"title":"2024-03-01.pdf"}}}
        """.trimIndent()

        val settings = TagMigration.migrate(SettingsJson.decode(stored))
        val written = SettingsJson.encode(settings)

        // A file named by digits keeps its name; only a contact's name can be its number.
        assertEquals(mapOf("1:file:f" to SavedResult(title = "2024-03-01.pdf")), settings.savedResults)
        assertEquals(listOf("1:contact:k2", "1:contact:k3", "1:file:f"), settings.favoriteResults)
        assertFalse("7946" in written)
        assertFalse("grace@" in written)
    }

    @Test
    fun aDocumentWithOldSnapshotsIsFlaggedForRewritingUntilMigrated() {
        val old = SettingsJson.decode("""{"favoriteResults":["1:contact:k1"],"savedResults":{"1:contact:k1":{"title":"Ada","subtitle":"+44 20 7946 0102"}}}""")
        val slim = SettingsJson.decode("""{"favoriteResults":["1:contact:k1"],"savedResults":{"1:contact:k1":{"title":"Ada"}}}""")

        assertTrue(old.holdsOldSnapshots)
        assertFalse(slim.holdsOldSnapshots)
        assertFalse(TagMigration.migrate(old).holdsOldSnapshots)
        assertEquals(slim, TagMigration.migrate(old))
    }

    @Test
    fun badEntriesCostOnlyThemselves() {
        val settings = SettingsJson.decode(
            """
            {"theme":{"backgroundOpacity":"lots"},
             "tagList":[{"name":"Work"},{"pinned":true},{"name":"Chat","pinned":"yes"}],
             "favoriteResults":["1:contact:k1","1:file:f"],
             "savedResults":{"1:contact:k1":{"title":"Ada"},"1:file:f":{"subtitle":"no title"}}}
            """.trimIndent(),
        )

        assertEquals(listOf(TagEntry("Work")), settings.tagList)
        assertEquals(mapOf("1:contact:k1" to SavedResult(title = "Ada")), settings.savedResults)
    }

    @Test
    fun tagNamesAreTrimmedAndKeptOnceWhateverTheirCase() {
        val settings = LauncherSettings(tagList = listOf(TagEntry(" Work "), TagEntry("work", pinned = false), TagEntry(" "))).sanitized()

        assertEquals(listOf(TagEntry("Work")), settings.tagList)
    }

    @Test
    fun savedResultsNothingMarksAreDropped() {
        val saved = SavedResult(title = "x")
        val settings = LauncherSettings(
            favoriteResults = listOf("1:file:a"),
            resultTags = mapOf("1:contact:b" to listOf("work")),
            hiddenResults = setOf("1:event:c@1"),
            savedResults = mapOf("1:file:a" to saved, "1:contact:b" to saved, "1:event:c@1" to saved, "1:file:gone" to saved),
        ).sanitized()

        assertEquals(setOf("1:file:a", "1:contact:b", "1:event:c@1"), settings.savedResults.keys)
    }

    @Test
    fun namesAndShortcutSwitchesSurviveARoundTripAndOlderFilesHaveNeither() {
        val settings = LauncherSettings(
            resultNames = mapOf("1:contact:k1" to "Mum", "1:file:content://media/7" to "Payslip"),
            appOverrides = mapOf("com.example/.Main#0" to AppOverride(shortcutsInSearch = false)),
        )
        assertEquals(settings.sanitized(), SettingsJson.decode(SettingsJson.encode(settings)))

        val older = SettingsJson.decode("""{"appOverrides":{"com.example/.Main#0":{"label":"Mine"}}}""")
        assertEquals(emptyMap<String, String>(), older.resultNames)
        assertEquals(mapOf("com.example/.Main#0" to AppOverride(label = "Mine", shortcutsInSearch = true)), older.appOverrides)
    }

    @Test
    fun aBadNameCostsOnlyItself() {
        val settings = SettingsJson.decode(
            """
            {"theme":{"backgroundOpacity":"lots"},
             "resultNames":{"1:contact:k1":" Mum ","1:contact:k2":["no"],"1:contact:k3":"+44 20 7946 0102","1:contact:k4":"grace@example.com",
               "1:file:f":"2026","1:setting:wifi":"  ","1:event:5@1":"Lunch","1:hologram:x":"Kept"}}
            """.trimIndent(),
        )

        assertEquals(mapOf("1:contact:k1" to "Mum", "1:file:f" to "2026", "1:hologram:x" to "Kept"), settings.resultNames)
    }
}
