package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.files.FileAccess
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Search says that documents need access to all files. */
class FileAccessAsksTest {
    private val everything = SearchFilters.fromDefaults(emptySet())
    private val filesOnly = everything.toggled(ResultFilter.Files)
    private val photo = FileResult(FileItem("content://media/external/images/media/1", "beach.jpg", kind = FileKind.Image))
    private val maya = ContactResult(ContactItem(lookupKey = "k1", lookupUri = "content://contacts/k1", name = "Maya"))
    private val found = listOf(ResultSection(ResultSectionKind.Photos, listOf(photo)))

    private fun offers(
        filters: SearchFilters = filesOnly,
        sections: List<ResultSection> = found,
        access: FileAccess = FileAccess.Media,
        sdkInt: Int = 35,
    ) = offersDocumentsAccess(filters, sections, access, sdkInt)

    @Test
    fun itShowsWhileOnlyFilesShowAndSomeMatched() {
        assertTrue(offers())
        assertTrue(offers(sdkInt = 30))
    }

    @Test
    fun itStaysAwayWhileOtherKindsShowToo() {
        assertFalse(offers(filters = everything))
        assertFalse(offers(filters = filesOnly.toggled(ResultFilter.Apps)))
    }

    @Test
    fun itStaysAwayWhenNoFileMatched() {
        assertFalse(offers(sections = emptyList()))
        assertFalse(offers(sections = listOf(ResultSection(ResultSectionKind.Contacts, listOf(maya)))))
    }

    @Test
    fun itShowsOnlyWhenMediaCanBeReadAndDocumentsCannot() {
        assertFalse(offers(access = FileAccess.None))
        assertFalse(offers(access = FileAccess.SomePhotos))
        assertFalse(offers(access = FileAccess.MediaAndDocuments))
    }

    @Test
    fun androidBefore11HasNoSuchAccessToOffer() {
        assertFalse(offers(sdkInt = 29))
    }
}
