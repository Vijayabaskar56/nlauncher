package com.vijayabaskar.nlauncher.settingsearch

import com.vijayabaskar.nlauncher.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser

private const val STRINGS_FILE = "src/main/res/values/strings_setting_search.xml"
private const val MIN_SDK = 26
private val idPattern = Regex("setting:[a-z0-9]+(-[a-z0-9]+)*")

class SettingsCatalogEntriesTest {
    private val strings: Map<String, String> by lazy { readStrings(File(STRINGS_FILE)) }
    private val stringNamesById: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { field -> field.getInt(null) to field.name }
    }

    private fun text(resId: Int): String? = stringNamesById[resId]?.let { name -> strings[name] }

    @Test
    fun idsAreUniqueAndWellFormed() {
        val ids = SettingsCatalogEntries.map { entry -> entry.id }
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { id -> assertTrue("malformed id $id", idPattern.matches(id)) }
    }

    @Test
    fun everyEntryHasATitleAndKeywordsInTheCatalogueStrings() {
        SettingsCatalogEntries.forEach { entry ->
            val title = text(entry.titleRes)
            val keywords = text(entry.keywordsRes)
            assertFalse("${entry.id} has no title", title.isNullOrBlank())
            assertFalse("${entry.id} has no keywords", keywords.isNullOrBlank())
            assertTrue("${entry.id} has an empty keyword", parseKeywords(keywords.orEmpty()).isNotEmpty())
        }
    }

    @Test
    fun titlesAreUnique() {
        val titles = SettingsCatalogEntries.map { entry -> text(entry.titleRes) }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun systemActionsAreUniqueAndPublicActions() {
        val actions = SettingsCatalogEntries.mapNotNull { entry -> (entry.target as? SettingTarget.System)?.action }
        assertEquals(actions.size, actions.toSet().size)
        actions.forEach { action -> assertTrue("odd action $action", action.startsWith("android.")) }
    }

    @Test
    fun everyLauncherSectionHasAnEntry() {
        val sections = SettingsCatalogEntries.mapNotNull { entry -> (entry.target as? SettingTarget.Launcher)?.section }
        assertEquals(LauncherSettingsSection.entries.toSet(), sections.toSet())
        SettingsCatalogEntries
            .filter { entry -> entry.target is SettingTarget.Launcher }
            .forEach { entry -> assertEquals(SettingCategory.Launcher, entry.category) }
    }

    @Test
    fun launcherEntriesWorkOnEveryVersion() {
        SettingsCatalogEntries
            .filter { entry -> entry.target is SettingTarget.Launcher }
            .forEach { entry -> assertTrue(entry.sinceApi <= MIN_SDK) }
    }

    @Test
    fun theOldestSupportedVersionLeavesOutNewerPages() {
        val available = SettingsCatalogEntries.availableOn(MIN_SDK).map { entry -> entry.id }

        assertTrue("setting:wifi" in available)
        assertFalse("setting:data-usage" in available)
        assertFalse("setting:wifi-panel" in available)
        assertFalse("setting:auto-rotate" in available)
    }

    @Test
    fun eachPageAppearsFromItsFirstVersion() {
        assertFalse("setting:data-usage" in SettingsCatalogEntries.availableOn(27).ids())
        assertTrue("setting:data-usage" in SettingsCatalogEntries.availableOn(28).ids())
        assertFalse("setting:wifi-panel" in SettingsCatalogEntries.availableOn(28).ids())
        assertTrue("setting:wifi-panel" in SettingsCatalogEntries.availableOn(29).ids())
        assertFalse("setting:all-files-access" in SettingsCatalogEntries.availableOn(29).ids())
        assertTrue("setting:all-files-access" in SettingsCatalogEntries.availableOn(30).ids())
        assertFalse("setting:auto-rotate" in SettingsCatalogEntries.availableOn(30).ids())
        assertTrue("setting:auto-rotate" in SettingsCatalogEntries.availableOn(31).ids())
        assertFalse("setting:notifications" in SettingsCatalogEntries.availableOn(32).ids())
        assertTrue("setting:notifications" in SettingsCatalogEntries.availableOn(33).ids())
        assertFalse("setting:regional-preferences" in SettingsCatalogEntries.availableOn(33).ids())
        assertTrue("setting:regional-preferences" in SettingsCatalogEntries.availableOn(34).ids())
    }

    @Test
    fun theNewestVersionKeepsEveryEntry() {
        assertEquals(SettingsCatalogEntries, SettingsCatalogEntries.availableOn(Int.MAX_VALUE))
    }

    @Test
    fun launcherSearchEntryMentionsSearchEngineAndGoogle() {
        val entry = SettingsCatalogEntries.single { candidate -> candidate.id == "setting:launcher-search" }
        val keywords = parseKeywords(text(entry.keywordsRes).orEmpty()).map { keyword -> keyword.lowercase() }

        assertTrue("search engine" in keywords)
        assertTrue("google" in keywords)
    }

    @Test
    fun homeLayoutAndPageEntriesAreFindable() {
        val homeEntries = SettingsCatalogEntries.filter { entry ->
            val target = entry.target as? SettingTarget.Launcher
            target?.section == LauncherSettingsSection.Home
        }
        val titles = homeEntries.map { entry -> text(entry.titleRes).orEmpty().lowercase() }
        val keywords = homeEntries.map { entry -> text(entry.keywordsRes).orEmpty().lowercase() }

        listOf("columns", "rows", "icon size", "labels", "pages").forEach { term ->
            assertTrue("no Home entry title matches \"$term\"", titles.any { title -> term in title })
            assertTrue("no Home entry keywords match \"$term\"", keywords.any { text -> term in text })
        }
    }

    @Test
    fun appOrderAndUsageControlsAreFindableInSettingsSearch() {
        val searchEntries = SettingsCatalogEntries.filter { entry ->
            val target = entry.target as? SettingTarget.Launcher
            target?.section == LauncherSettingsSection.Search
        }
        val titles = searchEntries.map { entry -> text(entry.titleRes).orEmpty().lowercase() }
        val keywords = searchEntries.map { entry -> text(entry.keywordsRes).orEmpty().lowercase() }

        listOf("all apps order", "learn from my usage", "clear learned history").forEach { term ->
            assertTrue("no Search entry title matches \"$term\"", titles.any { title -> term in title })
        }
        listOf("sort", "order", "usage", "history").forEach { term ->
            assertTrue("no Search entry keywords match \"$term\"", keywords.any { text -> term in text })
        }
        assertTrue(SettingsCatalogEntries.any { entry -> entry.id == "setting:launcher-app-order" })
        assertTrue(SettingsCatalogEntries.any { entry -> entry.id == "setting:launcher-learn-usage" })
        assertTrue(SettingsCatalogEntries.any { entry -> entry.id == "setting:launcher-clear-history" })
    }

    @Test
    fun keywordsSplitOnCommasAndDropBlanks() {
        assertEquals(listOf("wifi", "wi-fi", "wireless network"), parseKeywords(" wifi,wi-fi , ,wireless network,"))
    }

    private fun List<CatalogEntry>.ids(): List<String> = map { entry -> entry.id }
}

private fun readStrings(file: File): Map<String, String> {
    val parser = KXmlParser()
    file.reader().use { reader ->
        parser.setInput(reader)
        val strings = mutableMapOf<String, String>()
        var name: String? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> name = if (parser.name == "string") parser.getAttributeValue(null, "name") else null
                XmlPullParser.TEXT -> name?.let { stringName -> strings[stringName] = parser.text }
                XmlPullParser.END_TAG -> name = null
            }
        }
        return strings
    }
}
