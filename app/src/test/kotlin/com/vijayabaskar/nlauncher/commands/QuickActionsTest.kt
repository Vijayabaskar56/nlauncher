package com.vijayabaskar.nlauncher.commands

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickActionsTest {
    private val today = LocalDate.of(2026, 12, 20)

    private fun offered(
        query: String,
        order: List<QuickActionKind> = defaultQuickActionOrder,
    ): List<OfferedQuickAction> {
        val kind = classifyQuery(query, today) ?: return emptyList()
        return quickActionsFor(query, kind, order, webSearch(query), ZoneOffset.UTC)
    }

    private fun kinds(query: String, order: List<QuickActionKind> = defaultQuickActionOrder) =
        offered(query, order).map { offer -> offer.action.kind }

    @Test
    fun defaultOrderHoldsEveryKindOnce() {
        assertEquals(QuickActionKind.entries.toSet(), defaultQuickActionOrder.toSet())
        assertEquals(QuickActionKind.entries.size, defaultQuickActionOrder.size)
    }

    @Test
    fun numberOffersCallMessageAndSaveContact() {
        assertEquals(
            listOf(QuickAction.Call("5550142"), QuickAction.Message("5550142"), QuickAction.AddContact(phone = "5550142"), QuickAction.Share("5550142")),
            offered("5550142").map(OfferedQuickAction::action),
        )
    }

    @Test
    fun addressOffersEmailAndSaveContact() {
        assertEquals(
            listOf(QuickActionKind.Email, QuickActionKind.AddContact, QuickActionKind.Share),
            kinds("maya@example.com"),
        )
        assertEquals(QuickAction.AddContact(email = "maya@example.com"), offered("maya@example.com")[1].action)
    }

    @Test
    fun timeOffersAnAlarm() {
        assertEquals(listOf(QuickAction.SetAlarm(hour = 7, minute = 30)), offered("7:30am").map(OfferedQuickAction::action))
    }

    @Test
    fun durationOffersATimer() {
        assertEquals(listOf(QuickAction.StartTimer(seconds = 600)), offered("10 min").map(OfferedQuickAction::action))
    }

    @Test
    fun dayOffersAnAllDayEventWithTheWordsAsItsTitle() {
        val event = offered("dinner tomorrow").first().action
        val begin = LocalDate.of(2026, 12, 21).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        assertEquals(QuickAction.ScheduleEvent(title = "dinner", beginMs = begin, endMs = begin + DAY_MS, allDay = true), event)
        assertEquals(listOf(QuickActionKind.ScheduleEvent, QuickActionKind.SearchWeb, QuickActionKind.Share), kinds("dinner tomorrow"))
    }

    @Test
    fun plainTextOffersAnEventTheWebAMapAndSharing() {
        assertEquals(
            listOf(
                QuickAction.ScheduleEvent(title = "pizza near me"),
                QuickAction.SearchWeb(url = "https://www.google.com/search?q=pizza%20near%20me", engineName = "Google"),
                QuickAction.ShowOnMap(query = "pizza near me"),
                QuickAction.Share("pizza near me"),
            ),
            offered("pizza near me").map(OfferedQuickAction::action),
        )
    }

    @Test
    fun linkOffersToOpenAndShareIt() {
        assertEquals(
            listOf(QuickAction.OpenLink("https://example.com"), QuickAction.Share("example.com")),
            offered("example.com").map(OfferedQuickAction::action),
        )
    }

    @Test
    fun coordinatesOfferAPinOnTheMap() {
        assertEquals(QuickAction.ShowOnMap(query = "48.8584, 2.2945", latitude = 48.8584, longitude = 2.2945), offered("48.8584, 2.2945").first().action)
    }

    @Test
    fun theUsersOrderDecides() {
        val order = listOf(QuickActionKind.Message, QuickActionKind.Share, QuickActionKind.Call)

        assertEquals(listOf(QuickActionKind.Message, QuickActionKind.Share, QuickActionKind.Call), kinds("5550142", order))
    }

    @Test
    fun aKindLeftOutOfTheOrderIsNotOffered() {
        val order = defaultQuickActionOrder - QuickActionKind.Call

        assertEquals(listOf(QuickActionKind.Message, QuickActionKind.AddContact, QuickActionKind.Share), kinds("5550142", order))
    }

    @Test
    fun displayIsTheQueryAsTyped() {
        assertTrue(offered("  +44 20 7946 0958 ").all { offer -> offer.display == "+44 20 7946 0958" })
    }

    // Enter.

    @Test
    fun firstActionOfASpecificQueryTakesEnter() {
        listOf("5550142", "maya@example.com", "7am", "10 min", "48.8584, 2.2945").forEach { query ->
            assertTrue(query, offered(query).first().takesEnter)
            assertTrue(query, offered(query).drop(1).none(OfferedQuickAction::takesEnter))
        }
    }

    @Test
    fun firstActionTakesEnterAfterTheUsersOrder() {
        val order = listOf(QuickActionKind.Message, QuickActionKind.Call)

        assertEquals(listOf(true, false), offered("5550142", order).map(OfferedQuickAction::takesEnter))
    }

    @Test
    fun aShortNumberShowsItsPillsButLeavesEnterToTheWebSearch() {
        // A zip code or an order number is too often not something to call.
        val offers = offered("90210")

        assertEquals(QuickActionKind.Call, offers.first().action.kind)
        assertTrue(offers.none(OfferedQuickAction::takesEnter))
    }

    @Test
    fun textLinksAndDaysNeverTakeEnter() {
        listOf("pizza near me", "example.com", "dinner tomorrow", "24 dec").forEach { query ->
            assertTrue(query, offered(query).none(OfferedQuickAction::takesEnter))
        }
    }

    // Searching inside an app, and the user's own intents.

    private val youTube = SearchableApp(packageName = "com.google.android.youtube", label = "YouTube")
    private val play = SearchableApp(packageName = "com.android.vending", label = "Play Store")
    private val ddg = CustomIntentAction(id = "d", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}")
    private val maps = CustomIntentAction(id = "m", label = "Maps", uriTemplate = "geo:0,0?q={query}", packageName = "com.google.android.apps.maps")

    private fun offeredWith(
        query: String,
        order: List<QuickActionKind> = defaultQuickActionOrder,
        apps: List<SearchableApp> = listOf(youTube, play),
        custom: List<CustomIntentAction> = listOf(ddg, maps),
    ): List<OfferedQuickAction> {
        val kind = classifyQuery(query, today) ?: return emptyList()
        return quickActionsFor(query, kind, order, webSearch(query), ZoneOffset.UTC, apps, custom)
    }

    @Test
    fun everyAddedAppOffersASearchInItsOwnOrder() {
        val searches = offeredWith("lofi beats").map(OfferedQuickAction::action).filterIsInstance<QuickAction.SearchInApp>()

        assertEquals(
            listOf(
                QuickAction.SearchInApp(packageName = "com.google.android.youtube", appLabel = "YouTube", query = "lofi beats"),
                QuickAction.SearchInApp(packageName = "com.android.vending", appLabel = "Play Store", query = "lofi beats"),
            ),
            searches,
        )
    }

    @Test
    fun appSearchesAndCustomActionsShowForEveryKindOfQuery() {
        listOf("lofi beats", "5550142", "7am", "example.com", "maya@example.com").forEach { query ->
            val kinds = offeredWith(query).map { offer -> offer.action.kind }
            assertEquals(query, 2, kinds.count { kind -> kind == QuickActionKind.SearchInApp })
            assertEquals(query, 2, kinds.count { kind -> kind == QuickActionKind.CustomIntent })
        }
    }

    @Test
    fun nothingIsAddedByDefault() {
        assertTrue(offeredWith("lofi beats", apps = emptyList(), custom = emptyList()).none { offer -> offer.action is QuickAction.SearchInApp || offer.action is QuickAction.CustomIntent })
    }

    @Test
    fun customActionsFillTheirTemplatesInTheUsersOrder() {
        val custom = offeredWith("red panda").map(OfferedQuickAction::action).filterIsInstance<QuickAction.CustomIntent>()

        assertEquals(listOf("https://duckduckgo.com/?q=red%20panda", "geo:0,0?q=red%20panda"), custom.map(QuickAction.CustomIntent::uri))
        assertEquals(listOf(null, "com.google.android.apps.maps"), custom.map(QuickAction.CustomIntent::packageName))
    }

    @Test
    fun anInvalidCustomActionIsSkipped() {
        val broken = ddg.copy(id = "x", uriTemplate = "no placeholder")

        assertEquals(1, offeredWith("cats", custom = listOf(broken, maps)).count { offer -> offer.action is QuickAction.CustomIntent })
    }

    @Test
    fun theNewKindsSitAfterTheWebSearchByDefault() {
        val kinds = offeredWith("lofi beats").map { offer -> offer.action.kind }.distinct()

        assertEquals(
            listOf(
                QuickActionKind.ScheduleEvent,
                QuickActionKind.SearchWeb,
                QuickActionKind.SearchInApp,
                QuickActionKind.CustomIntent,
                QuickActionKind.ShowOnMap,
                QuickActionKind.Share,
            ),
            kinds,
        )
    }

    @Test
    fun aGroupSwitchedOffOffersNoneOfItsRows() {
        val order = defaultQuickActionOrder - QuickActionKind.SearchInApp

        assertTrue(offeredWith("lofi beats", order).none { offer -> offer.action.kind == QuickActionKind.SearchInApp })
    }

    @Test
    fun appSearchesAndCustomActionsNeverTakeEnter() {
        val first = listOf(QuickActionKind.SearchInApp, QuickActionKind.CustomIntent)
        val order = first + (defaultQuickActionOrder - first.toSet())

        val offers = offeredWith("5550142", order)

        assertTrue(offers.filter { offer -> offer.action.kind in first }.none(OfferedQuickAction::takesEnter))
        // Enter still calls a typed number, even with the app searches moved ahead of Call.
        assertEquals(listOf(QuickActionKind.Call), offers.filter(OfferedQuickAction::takesEnter).map { offer -> offer.action.kind })
    }

    @Test
    fun eachRowHasItsOwnIdentityThatNeverHoldsTheQuery() {
        val offers = offeredWith("secret words")
        val identities = offers.map { offer -> offer.action.identity }

        assertEquals(identities.size, identities.distinct().size)
        assertTrue(identities.none { identity -> "secret" in identity })
    }

    @Test
    fun aNewNoteIsOfferedForAnyQueryOnlyWithAnAppToTakeItAndNeverTakesEnter() {
        listOf("buy milk", "5550142", "7am", "example.com").forEach { query ->
            val kind = classifyQuery(query, today) ?: error("no kind for $query")
            val order = listOf(QuickActionKind.NewNote) + (defaultQuickActionOrder - QuickActionKind.NewNote)
            val offers = quickActionsFor(query, kind, order, webSearch(query), ZoneOffset.UTC, noteTaker = "com.example.notes")

            assertEquals(QuickAction.NewNote("com.example.notes", query), offers.first().action)
            assertFalse(query, offers.first().takesEnter)
            assertTrue(query, offered(query).none { offer -> offer.action is QuickAction.NewNote })
        }
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
