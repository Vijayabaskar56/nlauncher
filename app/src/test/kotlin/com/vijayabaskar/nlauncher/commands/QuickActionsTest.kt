package com.vijayabaskar.nlauncher.commands

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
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

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
