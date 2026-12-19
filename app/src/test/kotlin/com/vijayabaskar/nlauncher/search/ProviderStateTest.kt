package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderStateTest {
    @Test
    fun aSwitchedOffProviderIsOffWhateverElseHolds() {
        SearchProviderId.entries.forEach { id ->
            assertEquals(ProviderState.Off, providerState(id, enabled = false, onlineResults = true, granted = RequiredAccess.entries.toSet()))
        }
    }

    @Test
    fun anOnlineProviderWaitsForTheOnlineSwitchBeforeAskingForAccess() {
        assertEquals(
            ProviderState.NeedsOnline,
            providerState(SearchProviderId.Places, enabled = true, onlineResults = false, granted = emptySet()),
        )
        assertEquals(
            ProviderState.NeedsAccess(RequiredAccess.Location),
            providerState(SearchProviderId.Places, enabled = true, onlineResults = true, granted = emptySet()),
        )
    }

    @Test
    fun aLocalProviderNeedsItsAccessAndNothingElse() {
        assertEquals(
            ProviderState.NeedsAccess(RequiredAccess.Contacts),
            providerState(SearchProviderId.Contacts, enabled = true, onlineResults = false, granted = setOf(RequiredAccess.Calendar)),
        )
        assertEquals(
            ProviderState.Ready,
            providerState(SearchProviderId.Contacts, enabled = true, onlineResults = false, granted = setOf(RequiredAccess.Contacts)),
        )
    }

    @Test
    fun aProviderThatNeedsNoAccessIsReadyOnceSwitchedOn() {
        assertEquals(ProviderState.Ready, providerState(SearchProviderId.QuickActions, enabled = true, onlineResults = false, granted = emptySet()))
        assertEquals(ProviderState.Ready, providerState(SearchProviderId.Wikipedia, enabled = true, onlineResults = true, granted = emptySet()))
    }

    @Test
    fun localProvidersAreOnByDefaultAndOnlineOnesAreMarkedOnline() {
        assertTrue(listOf(SearchProviderId.Contacts, SearchProviderId.Calendar, SearchProviderId.Files).all { id -> id.defaultEnabled && !id.online })
        assertTrue(listOf(SearchProviderId.Wikipedia, SearchProviderId.Websites, SearchProviderId.Currency, SearchProviderId.Places).all(SearchProviderId::online))
        assertFalse(SearchProviderId.QuickActions.online)
    }
}
