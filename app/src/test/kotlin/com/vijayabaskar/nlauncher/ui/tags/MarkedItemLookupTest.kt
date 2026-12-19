package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.ProviderResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkedItemLookupTest {
    private val ada = ContactResult(ContactItem("k1", "content://c/k1", "Ada Lovelace", phones = listOf("+44 20 7946 0102")))
    private val report = FileResult(FileItem("content://media/external/file/7", "Report.pdf"))
    private val event = ResultKey(ResultKind.Event, "42@1000").serialized

    private class Fake(private val rows: List<ProviderResult>) : MarkedItemLookup {
        val asked = mutableListOf<List<ResultKey>>()

        override suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult> {
            asked += keys
            return rows.filter { row -> row.key in keys }
        }
    }

    private class Broken : MarkedItemLookup {
        override suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult> = throw IllegalStateException("revoked")
    }

    @Test
    fun onlyReadyProvidersAreAskedAndEachForItsOwnKeys() = runTest {
        val contacts = Fake(listOf(ada))
        val files = Fake(listOf(report))
        val states = mapOf(
            SearchProviderId.Contacts to ProviderState.Ready,
            SearchProviderId.Files to ProviderState.Off,
            SearchProviderId.Calendar to ProviderState.NeedsAccess(RequiredAccess.Calendar),
        )

        val found = lookUpMarked(
            listOf(ada.id, report.id, event, "1:app:com.example/.Main#0"),
            states,
            mapOf(SearchProviderId.Contacts to contacts, SearchProviderId.Files to files),
        )

        assertEquals(mapOf(ada.id to ada), found)
        assertEquals(listOf(listOf(ada.key)), contacts.asked)
        assertEquals(emptyList<List<ResultKey>>(), files.asked)
    }

    @Test
    fun aProviderThatThrowsCostsOnlyItsOwnRows() = runTest {
        val states = mapOf(SearchProviderId.Contacts to ProviderState.Ready, SearchProviderId.Files to ProviderState.Ready)

        val found = lookUpMarked(
            listOf(ada.id, report.id),
            states,
            mapOf(SearchProviderId.Contacts to Broken(), SearchProviderId.Files to Fake(listOf(report))),
        )

        assertEquals(mapOf(report.id to report), found)
    }
}
