package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResultCardRulesTest {
    private val user = UserHandle.getUserHandleForUid(0)

    private fun app(name: String) = AppResult(InstalledApp(ComponentName("com.example.${name.lowercase()}", ".Main"), user, 0L, name))
    private fun shortcut(owner: AppResult, name: String) =
        ShortcutResult(AppShortcut(owner.app.component.packageName, name, user, 0L, name, owner.app.component), owner.app)
    private fun setting(name: String) = SettingResult(
        SettingDestination("setting:$name", name, emptyList(), SettingTarget.Launcher(LauncherSettingsSection.Search), SettingCategory.System),
    )
    private fun contact(name: String) = ContactResult(ContactItem(name, "content://contacts/$name", name))
    private fun event(name: String) = EventResult(EventItem(name.hashCode().toLong(), name, 0, 0))
    private fun file(name: String, mime: String?) = FileResult(FileItem("content://media/$name", name, mime))
    private fun photo(name: String) = file(name, "image/jpeg")
    private fun document(name: String) = file(name, "application/pdf")

    private val article = ArticleResult(ArticleItem("Article", url = "https://example.com/a", source = "Wikipedia"))
    private val website = WebsiteResult(WebsiteItem("https://example.com", "Site"))
    private val webSearch = CommandResult(WebSearch("Google", "ma", "https://example.com/search?q=ma"))
    private val link = CommandResult(OpenLink("https://example.com", "example.com"))
    private val answer = CommandResult(Calculation("6 × 7", "42"))
    private val access = AccessResult(listOf(RequiredAccess.Contacts))
    private val play = QuickActionResult(QuickAction.SearchInApp("com.example.store", "Play Store", "ma"), "ma")
    private val maps = QuickActionResult(QuickAction.ShowOnMap("ma"), "ma")

    private val all = SearchFilters.fromDefaults(emptySet())
    private fun only(vararg kinds: ResultFilter) = all.copy(shown = kinds.toSet())

    private fun results(vararg results: LauncherResult) = ResultSection(ResultSectionKind.Results, results.toList())
    private fun section(kind: ResultSectionKind, vararg results: LauncherResult) = ResultSection(kind, results.toList())

    private fun List<CardEntry>.described(): List<String> = map { entry ->
        when (entry) {
            is CardEntry.Answer -> "answer:${entry.result.title}"
            is CardEntry.Access -> "access"
            is CardEntry.Row -> "${entry.result.title}/${entry.place}" + if (entry.elsewhere) "/elsewhere" else ""
            is CardEntry.Tiles -> "tiles/${entry.place}:" + entry.results.joinToString(",") { it.title }
            is CardEntry.AppShortcuts -> "pair:" + entry.results.joinToString(",") { it.title }
            is CardEntry.Photos -> "strip:" + entry.results.joinToString(",") { it.title } + if (entry.shareMore) "+" else ""
            is CardEntry.PhotoLine -> "photos:" + entry.results.joinToString(",") { it.title } + if (entry.shareMore) "+" else ""
            is CardEntry.Label -> when (val title = entry.title) {
                is CardTitle.Kind -> "[${title.kind}]"
                is CardTitle.App -> "[app ${title.name}]"
                is CardTitle.Elsewhere -> if (title.filtered) "[search with]" else "[no match]"
            } + entry.more?.let { more -> " $more>${entry.filter}" }.orEmpty()
            is CardEntry.Gap -> "gap"
            is CardEntry.FilterNote -> "nothing in ${entry.kinds.joinToString()}"
        }
    }

    @Test
    fun everyKindHasItsCardInOneFixedOrderFromTheField() {
        val chrome = app("Chrome")
        val sections = listOf(
            section(ResultSectionKind.Answer, answer),
            // Ranked together, and with a tagged contact among them.
            results(setting("Mobile data"), chrome, contact("Maya"), app("Maps"), shortcut(chrome, "New tab")),
            section(ResultSectionKind.Contacts, contact("Marco"), access),
            section(ResultSectionKind.Events, event("Market day")),
            section(ResultSectionKind.Files, photo("Sunset.jpg"), document("Manual.pdf")),
            section(ResultSectionKind.Articles, article),
            section(ResultSectionKind.Websites, website),
            section(ResultSectionKind.Web, link, webSearch),
        )

        assertEquals(
            listOf(
                "answer:42", "gap", "access", "gap",
                "Chrome/Last", "Maps/First", "gap",
                "New tab/Only", "[Shortcuts]",
                "Mobile data/Only", "[Settings]",
                "Maya/Last", "Marco/First", "[Contacts]",
                "Market day/Only", "[Events]",
                "Sunset.jpg/Only", "[Photos]",
                "Manual.pdf/Only", "[Files]",
                "Article/Only", "[Articles]",
                "Site/Only", "[Websites]",
                "example.com/Only", "[Link]",
                "ma/Only",
            ),
            typedCards(sections).described(),
        )
    }

    @Test
    fun quickActionsAreDrawnAsPillsNotRows() {
        val call = QuickActionResult(QuickAction.Call("555 0100"), display = "555 0100", takesEnter = true)

        assertEquals(
            listOf("Maps/Only"),
            typedCards(listOf(results(app("Maps")), section(ResultSectionKind.QuickActions, call))).described(),
        )
    }

    @Test
    fun keysAreUniqueAndARowKeepsItsOwn() {
        val maya = contact("Maya")
        val sections = listOf(results(app("Maps"), maya, maya), section(ResultSectionKind.Contacts, maya, contact("Marco")), section(ResultSectionKind.Web, webSearch))
        val entries = typedCards(sections)

        assertEquals(entries.size, entries.map(CardEntry::key).toSet().size)
        assertEquals("one result is one row, so one row is lit", 1, entries.flatMap { it.results }.count { it == maya })
        val alone = typedCards(listOf(results(maya)))
        assertEquals(entries.single { it.results == listOf(maya) }.key, alone.first().key)
    }

    @Test
    fun whatEnterOpensIsAlwaysDrawnWhateverItsKind() {
        val chrome = app("Chrome")
        val shortcuts = (1..4).map { index -> shortcut(chrome, "Tab $index") }
        val settings = (1..6).map { index -> setting("Setting $index") }
        val apps = (1..12).map { index -> app("App$index") }
        val matches = listOf(
            listOf<LauncherResult>(settings[0]) + apps + settings.drop(1),
            shortcuts + chrome,
            listOf(shortcuts[2]) + apps,
            (1..9).map { index -> photo("$index.jpg") },
        )
        for (ranked in matches) {
            for (columns in listOf(null, 4)) {
                val sections = listOf(ResultSection(ResultSectionKind.Results, ranked), section(ResultSectionKind.Web, webSearch))
                val target = searchTarget("a", sections, "a").armed
                assertEquals(ranked.first(), target)
                assertEquals(1, typedCards(sections, CardLayout(gridColumns = columns)).flatMap { it.results }.count { it == target })
            }
        }
    }

    @Test
    fun aCardStopsAtItsCapAndItsLabelCountsTheRest() {
        val sections = listOf(
            results(*(1..7).map { app("App$it") }.toTypedArray()),
            ResultSection(ResultSectionKind.Contacts, (1..5).map { contact("C$it") }, total = 14),
        )

        assertEquals(
            listOf("App1/Last", "App2/Middle", "App3/Middle", "App4/Middle", "App5/First", "gap", "C1/Last", "C2/Middle", "C3/First", "[Contacts] 14>Contacts"),
            typedCards(sections).described(),
        )
    }

    @Test
    fun aPickedKindShowsEverythingAndOffersNoMore() {
        val sections = listOf(ResultSection(ResultSectionKind.Contacts, (1..5).map { contact("C$it") }, total = 14))

        val cards = typedCards(sections, CardLayout(filters = only(ResultFilter.Contacts)))

        assertEquals(5, cards.count { it is CardEntry.Row })
        assertEquals("a tap would take the filter off again", "[Contacts]", cards.described().last())
        assertEquals("[Contacts]", typedCards(sections, CardLayout(opensKinds = false)).described().last())
    }

    @Test
    fun theGridHoldsTwoLinesWithTheBestNearestTheField() {
        val sections = listOf(results(*(1..12).map { app("A$it") }.toTypedArray(), setting("Mobile data")))

        assertEquals(
            listOf("tiles/Last:A1,A2,A3,A4", "tiles/First:A5,A6,A7,A8", "gap", "Mobile data/Only", "[Settings]"),
            typedCards(sections, CardLayout(gridColumns = 4)).described(),
        )
    }

    @Test
    fun oneAppAloneHasItsShortcutsSideBySideUnderItsName() {
        val chrome = app("Chrome")
        val maps = app("Maps")
        val home = shortcut(maps, "Home")
        val tabs = listOf(shortcut(chrome, "New tab"), shortcut(chrome, "Incognito"), shortcut(chrome, "Voice"))

        assertEquals(
            listOf("Chrome/Only", "gap", "pair:New tab,Incognito", "[app Chrome]", "Home/Last", "Voice/First", "[Shortcuts]"),
            typedCards(listOf(results(chrome, tabs[0], home, tabs[1], tabs[2]))).described(),
        )
        assertEquals(
            "two apps: neither owns the pair",
            listOf("Chrome/Last", "Maps/First", "gap", "New tab/Only", "[Shortcuts]"),
            typedCards(listOf(results(chrome, maps, tabs[0]))).described(),
        )
    }

    @Test
    fun aSingleAppBringsTheShortcutsItsNameDidNotMatch() {
        val chrome = app("Chrome")
        val tabs = listOf(shortcut(chrome, "New tab"), shortcut(chrome, "Incognito"), shortcut(chrome, "Voice"))
        val known = shortcutsByApp(sequenceOf(chrome) + tabs)
        val sections = listOf(results(chrome, tabs[2]), section(ResultSectionKind.Web, webSearch))

        assertEquals(listOf(chrome, tabs[2], tabs[0]), withAppShortcuts(sections, all, known).first().results)
        assertSame("two apps", sections, withAppShortcuts(sections, only(ResultFilter.Apps), known))
        val two = listOf(results(chrome, app("Maps")))
        assertSame(two, withAppShortcuts(two, all, known))
    }

    @Test
    fun photosAreAStripAndOneAloneIsARow() {
        val photos = (1..6).map { index -> photo("$index.jpg") }
        val many = listOf(ResultSection(ResultSectionKind.Photos, photos, total = 9))

        assertEquals(listOf("strip:1.jpg,2.jpg,3.jpg,4.jpg", "[Photos] 9>Files"), typedCards(many).described())
        assertEquals(
            listOf("strip:1.jpg,2.jpg,3.jpg+", "[Photos] 9>Files"),
            typedCards(many, CardLayout(sharesSomePhotos = true)).described(),
        )
        val one = listOf(section(ResultSectionKind.Photos, photos[0]))
        assertEquals(listOf("1.jpg/Only", "[Photos]"), typedCards(one).described())
        assertEquals(listOf("strip:1.jpg+", "[Photos]"), typedCards(one, CardLayout(sharesSomePhotos = true)).described())
    }

    @Test
    fun pickingFilesTurnsPhotosIntoAGrid() {
        val photos = listOf(ResultSection(ResultSectionKind.Photos, (1..5).map { index -> photo("$index.jpg") }))
        val files = only(ResultFilter.Files)

        assertEquals(listOf("photos:1.jpg,2.jpg,3.jpg", "photos:4.jpg,5.jpg", "[Photos]"), typedCards(photos, CardLayout(filters = files)).described())
        assertEquals("photos:4.jpg,5.jpg+", typedCards(photos, CardLayout(filters = files, sharesSomePhotos = true)).described()[1])
        val three = listOf(section(ResultSectionKind.Photos, photo("1"), photo("2"), photo("3")))
        assertEquals(listOf("photos:1,2,3", "photos:+", "[Photos]"), typedCards(three, CardLayout(filters = files, sharesSomePhotos = true)).described())
    }

    @Test
    fun aFilesKindComesFromItsNameWhenItsSourceDoesNotSay() {
        assertEquals(FileKind.Audio, kindOf(FileItem("content://1", "Take.m4a", "audio/mp4")))
        assertEquals(FileKind.Spreadsheet, kindOf(FileItem("content://2", "Plan", kind = FileKind.Spreadsheet)))
        assertEquals(CardKind.Photos, cardKindOf(file("Clip.mp4", "video/mp4")))
        assertEquals(CardKind.Files, cardKindOf(document("Manual.pdf")))
    }

    @Test
    fun noMatchOffersOtherPlacesWithTheWebNearestTheFieldAndOnEnter() {
        val sections = withSearchElsewhere(listOf(section(ResultSectionKind.Web, webSearch)), all, isSettled = true, webSearch, listOf(maps, play))

        assertEquals(webSearch, searchTarget("ma", sections, "ma").armed)
        assertEquals(listOf("ma/Last/elsewhere", "ma/Middle/elsewhere", "ma/First/elsewhere", "[no match]"), typedCards(sections).described())
    }

    @Test
    fun noMatchUnderAFilterOffersAResetEvenWithOnlyTheWebToSearch() {
        val files = only(ResultFilter.Files)
        val sections = withSearchElsewhere(emptyList(), files, isSettled = true, webSearch, emptyList())
        assertEquals(
            listOf("ma/Only/elsewhere", "[search with]", "nothing in Files"),
            typedCards(sections, CardLayout(filters = files)).described(),
        )
    }

    @Test
    fun noMatchUnderAFilterSaysWhatWasLookedThrough() {
        val files = only(ResultFilter.Files)
        // The filter took the web row out; it comes back for want of anything else.
        val sections = withSearchElsewhere(emptyList(), files, isSettled = true, webSearch, listOf(play))

        assertEquals(webSearch, searchTarget("ma", sections, "ma").armed)
        assertEquals(
            listOf("ma/Last/elsewhere", "ma/First/elsewhere", "[search with]", "nothing in Files"),
            typedCards(sections, CardLayout(filters = files)).described(),
        )
        assertEquals("while a source still looks", listOf("nothing in Files"), typedCards(emptyList(), CardLayout(filters = files)).described())
    }

    @Test
    fun aMatchOrAnUnfinishedSearchIsNotANoMatch() {
        val web = section(ResultSectionKind.Web, webSearch)
        fun kept(sections: List<ResultSection>, filters: SearchFilters = all, isSettled: Boolean = true) =
            assertSame(sections, withSearchElsewhere(sections, filters, isSettled, webSearch, listOf(play)))

        kept(listOf(web), isSettled = false)
        kept(listOf(results(app("Maps")), web))
        kept(listOf(section(ResultSectionKind.Web, link, webSearch)))
        kept(listOf(section(ResultSectionKind.QuickActions, QuickActionResult(QuickAction.Call("555 0100"), "555 0100", takesEnter = true)), web))
        kept(listOf(section(ResultSectionKind.Answer, answer), web))
        kept(listOf(web), filters = only(ResultFilter.Actions))
        val asking = withSearchElsewhere(listOf(section(ResultSectionKind.Contacts, access), web), all, true, webSearch, listOf(play))
        assertTrue("an access row is no match", typedCards(asking).described().containsAll(listOf("access", "[no match]")))
    }

    @Test
    fun onlyTheStartOfAWordIsDrawnHeavier() {
        assertEquals(listOf(0..1), wordStartHighlights("Maps", listOf(0..1)))
        assertEquals(listOf(8..9), wordStartHighlights("Hotspot maps", listOf(8..9)))
        assertEquals(emptyList<IntRange>(), wordStartHighlights("Roadmap", listOf(4..5)))
        assertEquals("a range past the end is cut to the title", listOf(0..3), wordStartHighlights("Maps", listOf(0..9, 7..9)))
    }

    @Test
    fun aDateLeafReadsAllDayEventsInUtc() {
        val midnight = Instant.parse("2024-12-26T00:00:00Z").toEpochMilli()
        val west = ZoneId.of("America/Los_Angeles")

        assertEquals(DateLeaf("Thu", "26"), dateLeaf(midnight, allDay = true, west, Locale.UK))
        assertEquals(DateLeaf("Wed", "25"), dateLeaf(midnight, allDay = false, west, Locale.UK))
    }

    @Test
    fun aContactShowsOneNumberAndCountsTheOthers() {
        val phones = listOf("+44 20 7946 0101", "+44 20 7946 0102")
        assertEquals(ContactLine(phones[0], 1), contactLine(ContactItem("a", "u", "Ann", phones = phones)))
        assertEquals(ContactLine("+44 20 7946 0103", 0), contactLine(ContactItem("a", "u", "Ann", phones = phones, numbers = listOf(ContactNumber("+44 20 7946 0103")))))
        assertEquals(ContactLine("ann@example.com", 0), contactLine(ContactItem("a", "u", "Ann", emails = listOf("ann@example.com"))))
    }
}
