package com.vijayabaskar.nlauncher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderRulesTest {
    @Test
    fun theMediaStoresFolderIsNamedAsTheStorageProviderNamesIt() {
        assertEquals("primary:Download/Work", folderDocumentId("external_primary", "Download/Work/"))
        assertEquals("primary:", folderDocumentId("external_primary", "/"))
        assertEquals("1A2B-3C4D:DCIM", folderDocumentId("1a2b-3c4d", "DCIM/"))
    }

    @Test
    fun anOlderPhonesPathGivesTheSameId() {
        assertEquals("primary:Download/Work", folderDocumentIdOfPath("/storage/emulated/0/Download/Work/plan.pdf"))
        assertEquals("primary:", folderDocumentIdOfPath("/storage/emulated/0/plan.pdf"))
        assertEquals("1A2B-3C4D:DCIM", folderDocumentIdOfPath("/storage/1A2B-3C4D/DCIM/a.jpg"))
        assertEquals("1A2B-3C4D:", folderDocumentIdOfPath("/storage/1A2B-3C4D/a.jpg"))
        assertNull(folderDocumentIdOfPath("/data/local/tmp/a.jpg"))
    }
}
