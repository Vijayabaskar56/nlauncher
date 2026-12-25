package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun candidate(label: String, aliases: List<String> = emptyList(), kindOrder: Int = 0, id: String = label) =
        SearchCandidate(item = id, id = id, label = label, aliases = aliases, kindOrder = kindOrder)

    private fun candidates(vararg labels: String) = labels.map { label -> candidate(label) }

    private fun find(
        candidates: List<SearchCandidate<String>>,
        query: String,
        usage: UsageHistory = UsageHistory(),
        nowMs: Long = NOW,
    ): List<String> = search(candidates, query, usage, nowMs).map { match -> match.item }

    private fun highlightsOf(label: String, query: String): List<IntRange> =
        search(listOf(candidate(label)), query, UsageHistory(), NOW).single().labelHighlights

    private fun highlightedText(label: String, query: String): List<String> =
        highlightsOf(label, query).map { range -> label.substring(range) }

    private fun UsageHistory.launching(id: String, query: String = "", times: Int = 1, atMs: Long = NOW): UsageHistory =
        (1..times).fold(this) { history, _ -> history.recordingLaunch(id, query, atMs) }

    // Blank queries

    @Test
    fun blankQueryKeepsEveryCandidateInOrder() {
        val candidates = listOf(candidate("Camera"), candidate("Settings"))

        assertEquals(listOf("Camera", "Settings"), find(candidates, " "))
    }

    @Test
    fun blankQueryHighlightsNothingEvenWithHistory() {
        val usage = UsageHistory().launching("Settings", times = 5)

        val matches = search(candidates("Camera", "Settings"), "", usage, NOW)

        assertEquals(listOf("Camera", "Settings"), matches.map { match -> match.item })
        assertTrue(matches.all { match -> match.labelHighlights.isEmpty() })
    }

    // Matching

    @Test
    fun labelsThatDoNotMatchAreDropped() {
        assertEquals(listOf("Settings"), find(candidates("Camera", "Settings"), "set"))
    }

    @Test
    fun matchingIgnoresCaseAndSurroundingSpaces() {
        assertEquals(listOf("Settings"), find(candidates("Settings"), " SET "))
    }

    @Test
    fun matchingIgnoresAccentsInTheLabelAndTheQuery() {
        assertEquals(listOf("Café"), find(candidates("Café", "Clock"), "cafe"))
        assertEquals(listOf("Cafe"), find(candidates("Cafe", "Clock"), "CAFÉ"))
    }

    @Test
    fun eachClassOfMatchIsFound() {
        assertEquals(listOf("Maps"), find(candidates("Maps"), "ma"))
        assertEquals(listOf("Google Maps"), find(candidates("Google Maps"), "ma"))
        assertEquals(listOf("Google Maps"), find(candidates("Google Maps"), "gm"))
        assertEquals(listOf("YouTube"), find(candidates("YouTube"), "yt"))
        assertEquals(listOf("Camera"), find(candidates("Camera"), "me"))
        assertEquals(listOf("Calculator"), find(candidates("Calculator"), "clc"))
        assertEquals(listOf("Camera"), find(candidates("Camera"), "camrea"))
        assertEquals(emptyList<String>(), find(candidates("Clock"), "ma"))
    }

    @Test
    fun lettersInOrderDoNotJumpIntoTheMiddleOfAWord() {
        assertEquals(emptyList<String>(), find(candidates("Notification badges and media"), "tab"))
        assertEquals(emptyList<String>(), find(candidates("Contactless payments"), "set"))
    }

    @Test
    fun lettersInOrderMaySkipInsideAWordAndStartALaterWord() {
        assertEquals(listOf("Calculator"), find(candidates("Calculator"), "clc"))
        assertEquals(listOf("Google Maps"), find(candidates("Google Maps"), "gmaps"))
        assertEquals(listOf("Google Maps"), find(candidates("Google Maps"), "gmap"))
    }

    @Test
    fun lettersInOrderFindsAnEarlierLetterThatStillLetsTheRestMatch() {
        assertEquals(listOf("Cat Apple"), find(candidates("Cat Apple"), "caple"))
        assertEquals(listOf("C", "Ap", "le"), highlightedText("Cat Apple", "caple"))
    }

    @Test
    fun lettersInOrderMaySitWhollyInsideOneWord() {
        assertEquals(listOf("Camera"), find(candidates("Camera"), "ma"))
        assertEquals(listOf("m", "a"), highlightedText("Camera", "ma"))
    }

    @Test
    fun lettersInOrderHighlightsJumpToTheStartOfALaterWord() {
        assertEquals(listOf("G", "Maps"), highlightedText("Google Maps", "gmaps"))
        assertEquals(listOf("G", "Map"), highlightedText("Google Maps", "gmap"))
    }

    @Test
    fun betterMatchesComeFirst() {
        val labels = candidates("Gmail", "Google Maps", "Maps Go", "Camera")

        assertEquals(listOf("Maps Go", "Google Maps", "Gmail", "Camera"), find(labels, "ma"))
    }

    @Test
    fun classesRankInTheDocumentedOrder() {
        // One candidate per class for the query "cam".
        val labelPrefix = candidate("Camera")
        val wordPrefix = candidate("Open Camera")
        val acronym = candidate("Clock And Music")
        val substring = candidate("Webcam")
        val subsequence = candidate("Clearance Map")
        val typo = candidate("Cbmera")

        val order = find(listOf(typo, subsequence, substring, acronym, wordPrefix, labelPrefix), "cam")
        assertEquals(listOf("Camera", "Open Camera", "Clock And Music", "Webcam", "Clearance Map"), order)

        val typoOrder = find(listOf(typo, subsequence, labelPrefix), "camera")
        assertEquals(listOf("Camera", "Cbmera"), typoOrder)
    }

    @Test
    fun typoMatchesRankBelowEveryExactClass() {
        // "camrea" is one swap away from "Camera", and its letters appear in order in "Cam Rear".
        assertEquals(listOf("Cam Rear", "Camera"), find(candidates("Camera", "Cam Rear"), "camrea"))
    }

    @Test
    fun eachTypoKindIsForgiven() {
        val camera = candidates("Camera")

        assertEquals("substituted", listOf("Camera"), find(camera, "cbmera"))
        assertEquals("missing", listOf("Camera"), find(camera, "camra"))
        assertEquals("extra", listOf("Camera"), find(camera, "camerra"))
        assertEquals("swapped", listOf("Camera"), find(camera, "cmaera"))
        assertEquals("two typos", emptyList<String>(), find(camera, "cbmrea"))
    }

    @Test
    fun shortQueriesGetNoTypoMatches() {
        assertEquals(emptyList<String>(), find(candidates("Maps"), "mxp"))
        assertEquals(emptyList<String>(), find(candidates("Clock"), "cxo"))
    }

    @Test
    fun aQueryOfSeveralWordsNeedsEveryWordToMatch() {
        val labels = candidates("Google Maps", "Google Drive", "Maps")

        assertEquals(listOf("Google Maps"), find(labels, "goo ma"))
        assertEquals(listOf("Google Maps"), find(labels, "ma  goo"))
    }

    @Test
    fun aQueryWithSpacesStillMatchesTheWholeLabelAsAPrefix() {
        val labels = candidates("Google Maps", "Maps Go")

        assertEquals(listOf("Maps Go", "Google Maps"), find(labels, "maps go"))
    }

    // Aliases

    @Test
    fun anAliasFindsItsCandidate() {
        val candidates = listOf(candidate("Camera"), candidate("Team Chat", aliases = listOf("work")))

        assertEquals(listOf("Team Chat"), find(candidates, "wor"))
    }

    @Test
    fun anAliasMatchIsNotHighlighted() {
        val match = search(listOf(candidate("Team Chat", aliases = listOf("work"))), "wor", UsageHistory(), NOW).single()

        assertEquals(emptyList<IntRange>(), match.labelHighlights)
    }

    @Test
    fun anAliasMatchRanksJustBelowTheSameClassOfLabelMatch() {
        val byAlias = candidate("Zebra", aliases = listOf("display"))
        val byLabel = candidate("Display")
        val byWeakerLabel = candidate("Big Display")

        assertEquals(listOf("Display", "Zebra", "Big Display"), find(listOf(byWeakerLabel, byAlias, byLabel), "disp"))
    }

    @Test
    fun theLabelIsHighlightedEvenWhenAnAliasMatchedBetter() {
        val tagged = candidate("Google Maps", aliases = listOf("maps"))

        assertEquals(listOf("Ma"), search(listOf(tagged), "ma", UsageHistory(), NOW).single().labelHighlights.map { "Google Maps".substring(it) })
    }

    @Test
    fun wordsOfAQueryMayMatchTheLabelAndAnAlias() {
        val setting = candidate("Brightness", aliases = listOf("screen", "display"))

        assertEquals(listOf("Brightness"), find(listOf(setting), "screen bri"))
        assertEquals(listOf(0..2), search(listOf(setting), "screen bri", UsageHistory(), NOW).single().labelHighlights)
    }

    private fun setting(label: String, keywords: List<String>) =
        SearchCandidate(item = label, id = label, label = label, aliases = keywords, kindOrder = 2, aliasesAreHints = true)

    @Test
    fun aHintRanksBelowAnyNameThatContainsTheQuery() {
        val candidates = listOf(setting("Accessibility", keywords = listOf("magnification")), candidate("Amazon"), candidate("Maps"))

        assertEquals(listOf("Maps", "Amazon", "Accessibility"), find(candidates, "ma"))
    }

    @Test
    fun aHintMatchesOnlyFromTheStartOfAWord() {
        val candidates = listOf(setting("Privacy", keywords = listOf("camera access")))

        assertEquals(listOf("Privacy"), find(candidates, "acc"))
        assertEquals(emptyList<String>(), find(candidates, "mer"))
        assertEquals(emptyList<String>(), find(candidates, "cmr"))
    }

    @Test
    fun aHintedCandidateStillMatchesByItsOwnNameAsUsual() {
        val candidates = listOf(setting("Battery saver", keywords = listOf("low power")), candidate("Bat Signal"))

        assertEquals(listOf("Bat Signal", "Battery saver"), find(candidates, "bat"))
    }

    // Settings against apps, from a feel check on a phone

    private fun settingPage(label: String, vararg keywords: String) =
        SearchCandidate(item = label, id = label, label = label, aliases = keywords.toList(), kindOrder = 2, aliasesAreHints = true, yieldsToNames = true)

    private val phoneApps = candidates("Calendar", "Camera", "Chrome", "Clock", "Contacts", "Voice Search", "YT Music", "Tailscale")

    private val phoneSettings = listOf(
        settingPage("Captions"),
        settingPage("Cast"),
        settingPage("Home clock", "clock", "time"),
        settingPage("Grid columns", "home layout", "icons per row", "columns"),
        settingPage("Grid rows", "home layout", "grid", "rows", "icons per column"),
        settingPage("Home pages", "home layout", "pages", "page count"),
        settingPage("Night Light", "blue light", "eye comfort", "reading mode", "warm"),
        settingPage("Clear learned history", "clear", "delete", "reset", "history", "learned"),
        settingPage("App notifications"),
        settingPage("Location"),
        settingPage("Physical keyboard"),
        settingPage("Wallet", "cards", "passes"),
    )

    private val apps = phoneApps.map { candidate -> candidate.item }.toSet()

    private fun assertAppsFirst(query: String, usage: UsageHistory = UsageHistory()) {
        val found = find(phoneApps + phoneSettings, query, usage)
        val firstSetting = found.indexOfFirst { item -> item !in apps }
        val appsNamedWithTheQuery = phoneApps
            .filter { app -> FoldedText.of(app.label).text.split(' ').any { word -> word.startsWith(query) } }
            .map { app -> app.item }
        val lastNamedApp = found.indexOfLast { item -> item in appsNamedWithTheQuery }
        assertTrue("$query: $found", firstSetting == -1 || lastNamedApp < firstSetting)
    }

    @Test
    fun aSettingNamedWithTheQueryBeatsAnAppThatOnlyContainsIt() {
        val lockScreen = settingPage("Lock screen", "security")
        val location = settingPage("Location")
        val cast = settingPage("Cast")
        val candidates = candidates("Clock", "Pocket Casts", "Podcasts") + listOf(lockScreen, location, cast)

        assertEquals("Lock screen", find(candidates, "lock").first())
        assertEquals("Location", find(candidates, "loc").first())
        assertEquals(listOf("Pocket Casts", "Cast", "Podcasts"), find(candidates, "cast"))
    }

    @Test
    fun everyAppWithAWordStartingWithTheQueryComesBeforeAnySetting() {
        assertAppsFirst("c")
        assertAppsFirst("ca")
        assertAppsFirst("calen")
    }

    @Test
    fun theCalendarAppIsFirstForCalen() {
        assertEquals("Calendar", find(phoneApps + phoneSettings, "calen").first())
    }

    @Test
    fun aSettingNameDoesNotMatchByScatteredLetters() {
        // "calen" is c-a in "Clear" and l-e-n in "learned": letters in order, not a name match.
        assertEquals(emptyList<String>(), find(listOf(settingPage("Clear learned history")), "calen"))
        assertEquals(emptyList<String>(), find(listOf(settingPage("App notifications"), settingPage("Location")), "ca"))
    }

    @Test
    fun aSettingStillMatchesByTheStartOfItsWordsAndByATypo() {
        assertEquals(listOf("Captions"), find(listOf(settingPage("Captions")), "ca"))
        assertEquals(listOf("Home clock"), find(listOf(settingPage("Home clock")), "clo"))
        assertEquals(listOf("Do not disturb"), find(listOf(settingPage("Do not disturb")), "dnd"))
        assertEquals(listOf("Bluetooth"), find(listOf(settingPage("Bluetooth")), "bluetoth"))
    }

    @Test
    fun heavyUseOfASettingNeverLiftsItAboveAnAppThatStartsWithTheQuery() {
        val usage = UsageHistory().launching("Cast", times = 500).launching("Cast", query = "ca", times = 5)

        assertAppsFirst("ca", usage)
        assertEquals(listOf("Calendar", "Camera"), find(phoneApps + phoneSettings, "ca", usage).take(2).sorted())
    }

    @Test
    fun aSettingStillOutranksAnAppThatMatchesOnlyByScatteredLetters() {
        // "Contacts" holds c-a only as letters in order; "Captions" starts with "ca".
        val found = find(listOf(candidate("Contacts"), settingPage("Captions")), "ca")

        assertEquals(listOf("Captions", "Contacts"), found)
    }

    @Test
    fun aliasesMatchByTheSameRulesAsLabels() {
        val withTag = candidate("Team Chat", aliases = listOf("Wörk Stuff"))

        assertEquals(listOf("Team Chat"), find(listOf(withTag), "ws"))
        assertEquals(listOf("Team Chat"), find(listOf(withTag), "work"))
    }

    // Ties

    @Test
    fun equallyGoodMatchesAreOrderedByKind() {
        val candidates = listOf(candidate("Display", kindOrder = 2), candidate("Dictionary", kindOrder = 0))

        assertEquals(listOf("Dictionary", "Display"), find(candidates, "di"))
    }

    @Test
    fun equallyGoodMatchesOfOneKindAreOrderedByLabel() {
        assertEquals(listOf("Calendar", "Camera"), find(candidates("Camera", "Calendar"), "ca"))
    }

    @Test
    fun equalLabelsKeepTheirInputOrder() {
        val candidates = listOf(candidate("Notes", id = "second"), candidate("Notes", id = "first"))

        assertEquals(listOf("second", "first"), find(candidates, "no"))
    }

    // Highlights

    @Test
    fun highlightsCoverWhatTheQueryMatched() {
        assertEquals(listOf("Ma"), highlightedText("Maps", "ma"))
        assertEquals(listOf("Ma"), highlightedText("Google Maps", "ma"))
        assertEquals(listOf("G", "M"), highlightedText("Google Maps", "gm"))
        assertEquals(listOf("Y", "T"), highlightedText("YouTube", "yt"))
        assertEquals(listOf("me"), highlightedText("Camera", "me"))
        assertEquals(listOf("C", "lc"), highlightedText("Calculator", "clc"))
        assertEquals(listOf("Camera"), highlightedText("Camera", "camrea"))
    }

    @Test
    fun touchingHighlightsAreMerged() {
        assertEquals(listOf(0..4), highlightsOf("Google Maps", "goo gl"))
        assertEquals(listOf("Goo", "Ma"), highlightedText("Google Maps", "ma goo"))
    }

    @Test
    fun highlightsIndexTheOriginalLabelWhenAccentsAreStripped() {
        assertEquals(listOf("Café"), highlightedText("Café Menu", "cafe"))
        assertEquals(listOf("Mé"), highlightedText("Le Ménage", "me"))
    }

    @Test
    fun highlightsKeepADecomposedAccentWithItsLetter() {
        val decomposed = "Café Menu"

        assertEquals(listOf("Café"), highlightedText(decomposed, "cafe"))
        assertEquals(listOf("Me"), highlightedText(decomposed, "me"))
    }

    @Test
    fun highlightsSurviveFoldsThatChangeLength() {
        assertEquals(listOf("Straße"), highlightedText("Straße Map", "strasse"))
        assertEquals(listOf("Map"), highlightedText("Straße Map", "map"))
        assertEquals(listOf("İst"), highlightedText("İstanbul Guide", "ist"))
        assertEquals(listOf("Gu"), highlightedText("İstanbul Guide", "gu"))
    }

    @Test
    fun highlightsNeverSplitAnEmojiOrLeaveTheLabel() {
        val label = "📷 Camera"

        assertEquals(listOf("Ca"), highlightedText(label, "ca"))
        val everyRangeFits = listOf("ca", "cmra", "camrea", "📷").all { query ->
            search(listOf(candidate(label)), query, UsageHistory(), NOW).flatMap { it.labelHighlights }
                .all { range -> range.first >= 0 && range.last < label.length && range.first <= range.last }
        }
        assertTrue(everyRangeFits)
    }

    @Test
    fun aQueryThatFoldsToNothingMatchesNothing() {
        assertEquals(emptyList<String>(), find(candidates("Camera"), "́"))
    }

    // Learned ranking

    @Test
    fun frequentlyOpenedItemsRankHigherWithinAClass() {
        val usage = UsageHistory().launching("Camera", times = 5)

        assertEquals(listOf("Camera", "Calendar"), find(candidates("Calendar", "Camera"), "ca", usage))
    }

    @Test
    fun recentUseBeatsHeavierUseThatHasFaded() {
        var usage = UsageHistory()
        for (day in 0 until 30) usage = usage.launching("Calendar", atMs = NOW - (60 + day) * DAY_MS)
        for (day in 0 until 7) usage = usage.launching("Camera", atMs = NOW - day * DAY_MS)

        assertEquals(listOf("Camera", "Calendar"), find(candidates("Calendar", "Camera"), "ca", usage))
    }

    @Test
    fun heavyUseNeverLiftsALooseMatchAboveALabelPrefix() {
        val usage = UsageHistory().launching("Clearance Map", times = 5_000).launching("Cbmera", times = 5_000)

        assertEquals(
            listOf("Camera", "Clearance Map"),
            find(candidates("Clearance Map", "Camera"), "cam", usage),
        )
        assertEquals(listOf("Camera", "Cbmera"), find(candidates("Cbmera", "Camera"), "camera", usage))
    }

    @Test
    fun heavyUseCanLiftAWordPrefixAboveAnUnusedLabelPrefix() {
        val usage = UsageHistory().launching("Google Maps", times = 20)

        assertEquals(listOf("Google Maps", "Maps Go"), find(candidates("Maps Go", "Google Maps"), "ma", usage))
    }

    @Test
    fun theItemPickedForThisQueryComesFirst() {
        val usage = UsageHistory()
            .launching("Calendar", times = 50)
            .launching("Cbmera", query = "camera")

        assertEquals(listOf("Cbmera", "Camera"), find(candidates("Calendar", "Camera", "Cbmera"), "camera", usage))
    }

    @Test
    fun theLatestPickForAQueryBeatsAnOlderHabit() {
        val usage = UsageHistory()
            .launching("Clock", query = "c", times = 5, atMs = NOW - DAY_MS)
            .launching("Calendar", query = "c", atMs = NOW)

        assertEquals("Calendar", find(candidates("Clock", "Calendar", "Camera"), "c", usage).first())
    }

    @Test
    fun aPickForALongerQueryHelpsWhenTypingLess() {
        val usage = UsageHistory().launching("Wheel", query = "whe")

        assertEquals("Wheel", find(candidates("Whale", "Wheel", "Whisk"), "wh", usage).first())
    }

    @Test
    fun aPickForAShorterQueryHelpsWhenTypingMore() {
        val usage = UsageHistory().launching("Wheel", query = "wh")

        assertEquals("Wheel", find(candidates("Wheat", "Wheel"), "whe", usage).first())
    }

    @Test
    fun aPickForALongerQueryHelpsFromTheFirstLetter() {
        val usage = UsageHistory().launching("Wheat").launching("Wheel", query = "wh")

        assertEquals("Wheel", find(candidates("Wheat", "Wheel"), "w", usage).first())
    }

    @Test
    fun aPickForASingleLetterDoesNotSpreadToLongerQueries() {
        // Both were opened once, so only the pick could tell them apart.
        val usage = UsageHistory().launching("Wheat").launching("Wheel", query = "w")

        assertEquals("Wheat", find(candidates("Wheat", "Wheel"), "whe", usage).first())
    }

    @Test
    fun aRememberedPickOnlyReordersItemsThatMatch() {
        val usage = UsageHistory().launching("Clock", query = "cam")

        assertEquals(listOf("Camera"), find(candidates("Clock", "Camera"), "camera", usage))
    }

    @Test
    fun usageOfOtherItemsDoesNotChangeTheOrder() {
        val usage = UsageHistory().launching("Gallery", times = 10, atMs = 0)

        assertEquals(listOf("Calendar", "Camera"), find(candidates("Camera", "Calendar", "Gallery"), "ca", usage, nowMs = 0))
    }

    // The user's tags

    private fun tagged(label: String, tags: List<String>, kindOrder: Int = 0, hints: List<String> = emptyList()) =
        SearchCandidate(
            item = label,
            id = label,
            label = label,
            aliases = hints,
            tags = tags,
            kindOrder = kindOrder,
            aliasesAreHints = hints.isNotEmpty(),
        )

    @Test
    fun aTagFindsItemsOfEveryKind() {
        val candidates = listOf(
            tagged("Slack", listOf("Work"), kindOrder = 0),
            tagged("New message", listOf("work"), kindOrder = 1),
            tagged("Ada Lovelace", listOf("work"), kindOrder = 3),
            candidate("Camera"),
        )

        assertEquals(listOf("Slack", "New message", "Ada Lovelace"), find(candidates, "work"))
    }

    @Test
    fun aTaggedItemRanksBelowANameThatStartsWithTheQueryAndAboveOneThatOnlyHasAWordStartingWithIt() {
        val candidates = listOf(
            candidate("Team Work Hub"),
            tagged("Slack", listOf("work")),
            candidate("Workday"),
            candidate("Homework"),
        )

        assertEquals(listOf("Workday", "Slack", "Team Work Hub", "Homework"), find(candidates, "work"))
    }

    @Test
    fun aUsersTagOnASettingCountsInFullEvenThoughItsKeywordsAreHints() {
        val candidates = listOf(
            tagged("Wi-Fi", tags = listOf("travel"), kindOrder = 2, hints = listOf("network", "internet")),
            candidate("Camera"),
            candidate("Atravel Guide"),
        )

        // The tag is a prefix (95), above the name that only contains the query (60).
        assertEquals(listOf("Wi-Fi", "Atravel Guide"), find(candidates, "travel"))
        // Its keywords still count only as hints.
        assertEquals(listOf("Wi-Fi"), find(candidates, "netw"))
        assertEquals(emptyList<String>(), find(candidates, "etwork"))
    }

    @Test
    fun aTagOfSeveralWordsMatchesThePhrase() {
        val candidates = listOf(tagged("Notes", listOf("side project")), candidate("Sidebar"))

        assertEquals(listOf("Notes"), find(candidates, "side pro"))
    }

    @Test
    fun aTagMatchIsNotHighlighted() {
        val match = search(listOf(tagged("Team Chat", listOf("work"))), "work", UsageHistory(), NOW).single()

        assertEquals(emptyList<IntRange>(), match.labelHighlights)
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val NOW = 400 * DAY_MS
    }

    @Test
    fun aRenamedItemIsStillFoundByItsOwnNameJustBelowOneNamedSo() {
        val renamed = SearchCandidate(item = "Zebra", id = "z", label = "Zebra", originalLabel = "Camera")
        val candidates = listOf(renamed, candidate("Camera"))

        assertEquals(listOf("Camera", "Zebra"), find(candidates, "cam"))
        assertEquals(listOf("Zebra"), find(candidates, "zeb"))
        val byOwnName = search(listOf(renamed), "cam", UsageHistory(), NOW).single()
        assertEquals("nothing in the shown name matched", emptyList<IntRange>(), byOwnName.labelHighlights)
    }
}
