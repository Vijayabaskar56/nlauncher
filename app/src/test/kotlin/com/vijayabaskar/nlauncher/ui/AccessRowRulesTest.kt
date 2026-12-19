package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ContactItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When Search shows the one row that asks for access; Robolectric only to build an app row. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccessRowRulesTest {
    private val maps = AppResult(
        InstalledApp(
            component = ComponentName("com.example.maps", ".MainActivity"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = "Maps",
        ),
    )
    private val results = listOf(ResultSection(ResultSectionKind.Results, listOf(maps)))

    @Test
    fun anAppWhoseNameStartsWithTheQueryIsAStrongMatch() {
        assertTrue(hasStrongAppMatch(results, " MA "))
    }

    @Test
    fun aMatchInsideTheNameIsNotStrong() {
        assertFalse(hasStrongAppMatch(results, "aps"))
    }

    @Test
    fun aContactIsNotAnApp() {
        val maya = ContactResult(ContactItem(lookupKey = "k1", lookupUri = "content://contacts/k1", name = "Maya"))
        assertFalse(hasStrongAppMatch(listOf(ResultSection(ResultSectionKind.Contacts, listOf(maya))), "ma"))
    }

    @Test
    fun noRowsIsNoMatch() {
        assertFalse(hasStrongAppMatch(emptyList(), "ma"))
        assertFalse(hasStrongAppMatch(results, "  "))
    }
}
