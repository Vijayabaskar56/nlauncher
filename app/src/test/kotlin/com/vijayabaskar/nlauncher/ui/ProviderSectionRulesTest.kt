package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.UsageHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderSectionRulesTest {
    private fun contact(key: String, name: String) = ContactResult(ContactItem(lookupKey = key, lookupUri = "content://contacts/$key", name = name))
    private val maya = contact("k1", "Maya Patel")
    private val mark = contact("k2", "Mark Ruiz")
    private val photo = FileResult(FileItem(contentUri = "content://media/1", name = "maya.jpg"))
    private val call = QuickActionResult(QuickAction.Call("555 0100"), display = "555 0100")

    private fun sections(
        states: Map<SearchProviderId, ProviderState>,
        answers: Map<SearchProviderId, ProviderOutput<LauncherResult>> = emptyMap(),
        query: String = "ma",
        hidden: Set<String> = emptySet(),
        showAccessRow: Boolean = true,
        answeredFor: Map<SearchProviderId, String>? = null,
        caps: ResultCaps = ResultCaps.Mixed,
        names: Map<String, String> = emptyMap(),
    ) = providerSections(query, states, answers, UsageHistory(), hidden, nowMs = 0, showAccessRow = showAccessRow, answeredFor = answeredFor, caps = caps, names = names)

    private val article = ArticleResult(ArticleItem(title = "Currency pair", url = "https://en.wikipedia.org/wiki/Currency_pair", source = "Wikipedia"))

    @Test
    fun anOnlineAnswerToAQueryTheUserLeftShowsNothing() {
        val result = sections(
            mapOf(SearchProviderId.Wikipedia to ProviderState.Ready),
            mapOf(SearchProviderId.Wikipedia to ProviderOutput.Ranked(listOf(article))),
            query = "clock",
            answeredFor = mapOf(SearchProviderId.Wikipedia to "10 usd to eur"),
        )

        assertEquals(emptyList<ResultSection>(), result)
    }

    @Test
    fun anOnlineAnswerStaysWhileTheQueryExtendsItButNeverTakesEnter() {
        val result = sections(
            mapOf(SearchProviderId.Wikipedia to ProviderState.Ready),
            mapOf(SearchProviderId.Wikipedia to ProviderOutput.Ranked(listOf(article))),
            query = "10 usd to",
            answeredFor = mapOf(SearchProviderId.Wikipedia to "10 usd"),
        )

        assertEquals(listOf(ResultSection(ResultSectionKind.Articles, listOf(article), heldOver = true)), result)
        val web = CommandResult(WebSearch(engineName = "Google", terms = "10 usd to", url = "https://www.google.com/search?q=10+usd+to"))
        assertEquals(listOf(web), enterCandidates(result + ResultSection(ResultSectionKind.Web, listOf(web))))
    }

    @Test
    fun aLocalRankedAnswerToAnotherQueryShowsUntilReplacedButNeverTakesEnter() {
        val result = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Ready),
            mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(maya))),
            query = "bob",
            answeredFor = mapOf(SearchProviderId.Contacts to "ma"),
        )

        assertEquals(listOf(ResultSection(ResultSectionKind.Contacts, listOf(maya), heldOver = true)), result)
        assertEquals(emptyList<LauncherResult>(), enterCandidates(result))
    }

    @Test
    fun anAnswerToThisQueryTakesEnter() {
        val result = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Ready),
            mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(maya))),
            answeredFor = mapOf(SearchProviderId.Contacts to "ma"),
        )

        assertEquals(listOf(maya), enterCandidates(result))
    }

    @Test
    fun aProviderWaitingForAccessShowsOneRowThatAsks() {
        val result = sections(mapOf(SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts)))
        assertEquals(
            listOf(ResultSection(ResultSectionKind.Contacts, listOf(AccessResult(listOf(RequiredAccess.Contacts))))),
            result,
        )
    }

    @Test
    fun providersWaitingForAccessShareOneRowThatAsksForAll() {
        val result = sections(
            linkedMapOf(
                SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts),
                SearchProviderId.Calendar to ProviderState.NeedsAccess(RequiredAccess.Calendar),
                SearchProviderId.Files to ProviderState.NeedsAccess(RequiredAccess.Media),
            ),
        )
        assertEquals(
            listOf(ResultSection(ResultSectionKind.Contacts, listOf(AccessResult(listOf(RequiredAccess.Contacts, RequiredAccess.Calendar, RequiredAccess.Media))))),
            result,
        )
    }

    @Test
    fun theSharedRowSitsWithTheFirstProviderStillWaiting() {
        val result = sections(
            linkedMapOf(
                SearchProviderId.Contacts to ProviderState.Ready,
                SearchProviderId.Calendar to ProviderState.NeedsAccess(RequiredAccess.Calendar),
                SearchProviderId.Files to ProviderState.NeedsAccess(RequiredAccess.Media),
            ),
            answers = mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(maya))),
        )
        assertEquals(
            listOf(
                ResultSection(ResultSectionKind.Contacts, listOf(maya)),
                ResultSection(ResultSectionKind.Events, listOf(AccessResult(listOf(RequiredAccess.Calendar, RequiredAccess.Media)))),
            ),
            result,
        )
    }

    @Test
    fun theRowIsLeftOutWhenItShouldNotShow() {
        val result = sections(mapOf(SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts)), showAccessRow = false)
        assertEquals(emptyList<ResultSection>(), result)
    }

    @Test
    fun providersSwitchedOffOrWaitingForOnlineShowNothing() {
        val result = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Off, SearchProviderId.Wikipedia to ProviderState.NeedsOnline),
            answers = mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(maya))),
        )
        assertEquals(emptyList<ResultSection>(), result)
    }

    @Test
    fun candidatesAreMatchedAndHighlightedLikeApps() {
        val candidates = listOf(maya, mark, contact("k3", "Zoe")).map { result ->
            SearchCandidate<LauncherResult>(item = result, id = result.id, label = result.title)
        }
        val result = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Ready),
            answers = mapOf(SearchProviderId.Contacts to ProviderOutput.Candidates(candidates)),
            query = "may",
        )
        val rows = result.single().results
        assertEquals(listOf(maya.id), rows.map(LauncherResult::id))
        assertEquals(listOf(0..2), rows.single().titleHighlights)
    }

    @Test
    fun rankedResultsKeepTheProvidersOrderAndSectionsFollowListOrder() {
        val result = sections(
            mapOf(
                SearchProviderId.Files to ProviderState.Ready,
                SearchProviderId.Contacts to ProviderState.Ready,
                SearchProviderId.QuickActions to ProviderState.Ready,
            ),
            answers = mapOf(
                SearchProviderId.Files to ProviderOutput.Ranked(listOf(photo)),
                SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(mark, maya)),
                SearchProviderId.QuickActions to ProviderOutput.Ranked(listOf(call)),
            ),
        )
        assertEquals(listOf(ResultSectionKind.QuickActions, ResultSectionKind.Contacts, ResultSectionKind.Files), result.map(ResultSection::kind))
        assertEquals(listOf(mark, maya), result[1].results)
    }

    @Test
    fun hiddenResultsAreLeftOut() {
        val result = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Ready),
            answers = mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(maya, mark))),
            hidden = setOf(maya.key.serialized),
        )
        assertEquals(listOf(mark), result.single().results)
    }

    private val filesReady = mapOf<SearchProviderId, ProviderState>(SearchProviderId.Files to ProviderState.Ready)

    private fun files(kind: FileKind, count: Int) =
        List(count) { n -> FileResult(FileItem(contentUri = "content://media/$kind/$n", name = "march $n", kind = kind)) }

    private fun filesFound(photos: ProviderOutput.Ranked<LauncherResult>, others: ProviderOutput.Ranked<LauncherResult>) =
        mapOf<SearchProviderId, ProviderOutput<LauncherResult>>(SearchProviderId.Files to ProviderOutput.Split(listOf(photos, others)))

    @Test
    fun photosAndOtherFilesAreSectionsOfTheirOwnWithTheirOwnTotals() {
        val photos = files(FileKind.Image, 2) + files(FileKind.Video, 2)
        val others = files(FileKind.Pdf, 1) + files(FileKind.Audio, 1)

        val result = sections(filesReady, filesFound(ProviderOutput.Ranked(photos, total = 31), ProviderOutput.Ranked(others, total = 5)))

        assertEquals(
            listOf(ResultSection(ResultSectionKind.Photos, photos, total = 31), ResultSection(ResultSectionKind.Files, others, total = 5)),
            result,
        )
    }

    @Test
    fun anAnswerFoundForWiderCapsIsHeldToTheOnesInUse() {
        val found = filesFound(ProviderOutput.Ranked(files(FileKind.Image, 30), total = 80), ProviderOutput.Ranked(files(FileKind.Pdf, 20)))

        assertEquals(listOf(4 to 80, 2 to 20), sections(filesReady, found).map { section -> section.results.size to section.total })
        assertEquals(
            listOf(30 to 80, 20 to 20),
            sections(filesReady, found, caps = ResultCaps.Alone).map { section -> section.results.size to section.total },
        )
    }

    @Test
    fun aHiddenFileIsNotCounted() {
        val photos = files(FileKind.Image, 3)

        val result = sections(
            filesReady,
            filesFound(ProviderOutput.Ranked(photos, total = 9), ProviderOutput.Ranked(emptyList())),
            hidden = setOf(photos.first().key.serialized),
        )

        assertEquals(listOf(ResultSection(ResultSectionKind.Photos, photos.drop(1), total = 8)), result)
    }

    @Test
    fun heldOverPhotosAndFilesNeverTakeEnter() {
        val result = sections(
            filesReady,
            filesFound(ProviderOutput.Ranked(files(FileKind.Image, 1)), ProviderOutput.Ranked(files(FileKind.Pdf, 1))),
            query = "mar",
            answeredFor = mapOf(SearchProviderId.Files to "ma"),
        )

        assertEquals(listOf(true, true), result.map(ResultSection::heldOver))
        assertEquals(emptyList<LauncherResult>(), enterCandidates(result))
    }

    @Test
    fun aRepeatedRowLeavesTheTotalToo() {
        val matches = ResultSection(ResultSectionKind.Results, listOf(maya))
        val contacts = ResultSection(ResultSectionKind.Contacts, listOf(maya, mark), total = 7)

        assertEquals(6, mergeProviderSections(listOf(matches), listOf(contacts)).last().total)
    }

    @Test
    fun aBlankQueryAddsNothingEvenWhileAccessIsMissing() {
        val result = sections(mapOf(SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts)), query = " ")
        assertEquals(emptyList<ResultSection>(), result)
    }

    @Test
    fun providerSectionsSitAfterTheMatchesSoEnterStillOpensAnApp() {
        val apps = ResultSection(ResultSectionKind.Results, listOf(maya))
        val web = ResultSection(ResultSectionKind.Web, listOf(CommandResult(WebSearch("Google", "ma", "https://g/?q=ma"))))
        val contacts = ResultSection(ResultSectionKind.Contacts, listOf(mark))

        val merged = mergeProviderSections(listOf(apps, web), listOf(contacts))

        assertEquals(listOf(ResultSectionKind.Results, ResultSectionKind.Contacts, ResultSectionKind.Web), merged.map(ResultSection::kind))
    }

    @Test
    fun aCalculatorAnswerKeepsItsPlaceOverAProviders() {
        val calculator = ResultSection(ResultSectionKind.Answer, listOf(CommandResult(Calculation("1 + 1", "2"))))
        val currency = ResultSection(ResultSectionKind.Answer, listOf(CommandResult(Calculation("1 EUR", "1.08 USD"))))

        assertEquals(listOf(calculator), mergeProviderSections(listOf(calculator), listOf(currency)))
        assertEquals(listOf(currency), mergeProviderSections(emptyList(), listOf(currency)))
    }

    @Test
    fun aRowTheMatchesAlreadyHoldIsNotRepeatedInItsProvidersSection() {
        // Found through its tag among the matches, and again by the contacts provider.
        val matches = ResultSection(ResultSectionKind.Results, listOf(maya))
        val contacts = ResultSection(ResultSectionKind.Contacts, listOf(maya, mark))
        val onlyRepeats = ResultSection(ResultSectionKind.Files, listOf(maya))

        val merged = mergeProviderSections(listOf(matches), listOf(contacts, onlyRepeats))

        assertEquals(listOf(matches, ResultSection(ResultSectionKind.Contacts, listOf(mark))), merged)
    }

    @Test
    fun theBrowseViewOfABlankFieldGetsNoProviderSections() {
        val browse = listOf(ResultSection(ResultSectionKind.Applications, listOf(maya)))
        assertEquals(browse, mergeProviderSections(browse, listOf(ResultSection(ResultSectionKind.Contacts, listOf(mark)))))
    }

    @Test
    fun enterSkipsASectionThatOnlyAsksForAccess() {
        val search = CommandResult(WebSearch("Google", "zq", "https://g/?q=zq"))
        val sections = listOf(
            ResultSection(ResultSectionKind.Contacts, listOf(AccessResult(listOf(RequiredAccess.Contacts)))),
            ResultSection(ResultSectionKind.Web, listOf(search)),
        )
        assertEquals(listOf(search), enterCandidates(sections))
    }

    @Test
    fun enterTakesTheFirstSectionsRowsWhenThereIsSomethingToOpen() {
        val sections = listOf(ResultSection(ResultSectionKind.Results, listOf(maya)), ResultSection(ResultSectionKind.Contacts, listOf(mark)))
        assertEquals(listOf(maya), enterCandidates(sections))
        assertEquals(emptyList<LauncherResult>(), enterCandidates(emptyList()))
    }

    @Test
    fun everyProviderHasASectionTheTypedListDraws() {
        val drawn = ResultSectionKind.entries.toSet() - BrowseKinds
        assertTrue(SearchProviderId.entries.all { id -> sectionKindFor(id) in drawn })
    }

    @Test
    fun aRowItsProviderFoundShowsTheUsersNameForIt() {
        val found = maya.copy(titleHighlights = listOf(0..1))
        val rows = sections(
            mapOf(SearchProviderId.Contacts to ProviderState.Ready),
            mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(found, mark))),
            names = mapOf(maya.id to "Sis"),
        ).single().results

        assertEquals(listOf("Sis", "Mark Ruiz"), rows.map(LauncherResult::title))
        assertEquals("marks of the old name", emptyList<IntRange>(), rows.first().titleHighlights)
    }
}
