package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FilterRulesTest {
    private val setting = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )
    private val maya = ContactResult(ContactItem(lookupKey = "k1", lookupUri = "content://contacts/k1", name = "Maya"))
    private val article = ArticleResult(ArticleItem(title = "Maya", url = "https://en.wikipedia.org/wiki/Maya", source = "Wikipedia"))
    private val sum = CommandResult(Calculation("2 + 2", "4"))
    private val web = CommandResult(WebSearch("Google", "maya", "https://www.google.com/search?q=maya"))
    private val call = QuickActionResult(QuickAction.Call("555 0100"), display = "555 0100")
    private val access = AccessResult(listOf(RequiredAccess.Contacts))

    private val everything = SearchFilters.fromDefaults(emptySet())

    private val sections = listOf(
        ResultSection(ResultSectionKind.Answer, listOf(sum)),
        // Matches mix kinds: a tagged contact sits among the settings.
        ResultSection(ResultSectionKind.Results, listOf(setting, maya)),
        ResultSection(ResultSectionKind.QuickActions, listOf(call)),
        ResultSection(ResultSectionKind.Contacts, listOf(access)),
        ResultSection(ResultSectionKind.Articles, listOf(article)),
        ResultSection(ResultSectionKind.Web, listOf(web)),
    )

    @Test
    fun everyRowHasAKind() {
        assertEquals(ResultFilter.Settings, resultFilterOf(setting))
        assertEquals(ResultFilter.Contacts, resultFilterOf(maya))
        assertEquals(ResultFilter.Articles, resultFilterOf(article))
        assertEquals(ResultFilter.Actions, resultFilterOf(sum))
        assertEquals(ResultFilter.Actions, resultFilterOf(web))
        assertEquals(ResultFilter.Actions, resultFilterOf(call))
        assertEquals("the access row speaks for several sources; their providers decide", null, resultFilterOf(access))
    }

    @Test
    fun theDefaultsKeepTheListAsItIs() {
        assertSame(sections, filteredSections(sections, everything))
    }

    @Test
    fun rowsAreFilteredOneByOneNotBySection() {
        val peopleOnly = everything.toggled(ResultFilter.Contacts)

        assertEquals(
            listOf(
                ResultSection(ResultSectionKind.Results, listOf(maya)),
                ResultSection(ResultSectionKind.Contacts, listOf(access)),
            ),
            filteredSections(sections, peopleOnly),
        )
    }

    @Test
    fun oneKindOnlyDropsTheTaggedContactFromTheMatches() {
        val settingsOnly = everything.toggled(ResultFilter.Settings)

        assertEquals(
            listOf(
                ResultSection(ResultSectionKind.Results, listOf(setting)),
                ResultSection(ResultSectionKind.Contacts, listOf(access)),
            ),
            filteredSections(sections, settingsOnly),
        )
    }

    @Test
    fun withActionsOffEnterHasNoWebRowToFallBackOn() {
        val noActions = everything.toggled(ResultFilter.Articles)

        assertEquals(listOf(article), enterCandidates(filteredSections(sections, noActions)))
    }

    @Test
    fun aRowFilteredOutNoLongerCountsTowardsItsSectionsTotal() {
        val mixed = listOf(ResultSection(ResultSectionKind.Results, listOf(setting, maya), total = 5))

        assertEquals(4, filteredSections(mixed, everything.toggled(ResultFilter.Contacts)).single().total)
    }

    @Test
    fun photosAndOtherFilesFollowTheFilesFilter() {
        val photo = FileResult(FileItem("content://media/external/images/media/1", "beach.jpg", kind = FileKind.Image))
        val sound = FileResult(FileItem("content://media/external/audio/media/2", "beach.mp3", kind = FileKind.Audio))
        val files = listOf(
            ResultSection(ResultSectionKind.Photos, listOf(photo), total = 9),
            ResultSection(ResultSectionKind.Files, listOf(sound), total = 3),
        )

        assertEquals(files, filteredSections(files, everything.toggled(ResultFilter.Files)))
        assertEquals(emptyList<ResultSection>(), filteredSections(files, everything.toggled(ResultFilter.Apps)))
    }

    @Test
    fun theOnlineChipKeepsOnlyOnlineRows() {
        assertEquals(
            listOf(
                ResultSection(ResultSectionKind.Contacts, listOf(access)),
                ResultSection(ResultSectionKind.Articles, listOf(article)),
            ),
            filteredSections(sections, everything.toggledOnline()),
        )
    }
}
