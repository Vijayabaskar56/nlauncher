package com.vijayabaskar.nlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldLineRulesTest {
    private val choice = FieldLineChoice()

    private fun line(
        query: String = "ma",
        mode: SearchListMode = SearchListMode.Matches,
        hasActions: Boolean = true,
        hasFilters: Boolean = true,
    ) = fieldLine(query, mode, hasActions, hasFilters, choice.wantsFilters(query))

    @Test
    fun nothingTypedHidesTheLine() {
        assertEquals(FieldLine.Hidden, line(query = ""))
        assertEquals(FieldLine.Hidden, line(query = "  "))
    }

    @Test
    fun actionsComeFirstAndFiltersFillInWithoutThem() {
        assertEquals(FieldLine.Actions, line())
        assertEquals(FieldLine.Filters, line(hasActions = false))
    }

    @Test
    fun theFirstLetterWaitsForItsResultsInsteadOfFlashingTheFilters() {
        assertEquals(FieldLine.Waiting, line(query = "m", mode = SearchListMode.Browse, hasActions = false))
    }

    @Test
    fun withoutFiltersOnlyActionsShow() {
        assertEquals(FieldLine.Actions, line(hasFilters = false))
        choice.showFilters()
        assertEquals(FieldLine.Actions, line(hasFilters = false))
        assertEquals(FieldLine.Hidden, line(hasActions = false, hasFilters = false))
    }

    @Test
    fun theButtonSwapsWhileThereAreActionsAndOpensTheSheetOtherwise() {
        assertEquals(FieldLineButton.ShowFilters, fieldLineButton(FieldLine.Actions, hasActions = true))
        assertEquals(FieldLineButton.ShowActions, fieldLineButton(FieldLine.Filters, hasActions = true))
        assertEquals(FieldLineButton.OpenSheet, fieldLineButton(FieldLine.Filters, hasActions = false))
        assertEquals(FieldLineButton.OpenSheet, fieldLineButton(FieldLine.Waiting, hasActions = false))
    }

    @Test
    fun theUserSwapsToTheFiltersAndBack() {
        line()
        choice.showFilters()
        assertEquals(FieldLine.Filters, line())
        choice.showActions()
        assertEquals(FieldLine.Actions, line())
    }

    @Test
    fun aNewQueryGoesBackToTheActionsEvenWhenItIsTypedBack() {
        choice.typed("ma")
        choice.showFilters()
        choice.typed("map")
        assertEquals(FieldLine.Actions, line(query = "map"))
        choice.typed("ma")
        assertEquals(FieldLine.Actions, line())
    }

    @Test
    fun aQueryChangedFromOutsideTheFieldGoesBackToTheActionsToo() {
        choice.typed("ma")
        choice.showFilters()
        assertFalse(choice.wantsFilters("12:30"))
    }

    @Test
    fun theFieldRepeatingItsTextKeepsTheFilters() {
        choice.typed("ma")
        choice.showFilters()
        choice.typed("ma")
        assertTrue(choice.wantsFilters("ma"))
    }

    @Test
    fun actionsThatAFilterTapBringsBackDoNotTakeTheFiltersPlace() {
        // "Apps only" left the query without actions, so the filters show by themselves.
        assertEquals(FieldLine.Filters, line(hasActions = false))
        choice.showFilters()
        assertEquals(FieldLine.Filters, line(hasActions = true))
    }
}
