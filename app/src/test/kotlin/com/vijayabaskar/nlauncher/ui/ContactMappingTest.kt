package com.vijayabaskar.nlauncher.ui

import android.provider.ContactsContract.CommonDataKinds.Phone
import com.vijayabaskar.nlauncher.contacts.ContactDataKind
import com.vijayabaskar.nlauncher.contacts.ContactDataRow
import com.vijayabaskar.nlauncher.contacts.assembleContacts
import com.vijayabaskar.nlauncher.search.ContactNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What a contact read from the phone becomes as a row's item: its numbers, their types and whether one is the default. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB")
class ContactMappingTest {
    private fun number(value: String, type: Int?, label: String? = null, isDefault: Boolean = false) = ContactDataRow(
        contactId = 1,
        lookupKey = "k",
        displayName = "Anna",
        photoThumbnailUri = null,
        kind = ContactDataKind.Phone,
        value = value,
        phoneType = type,
        phoneLabel = label,
        isPrimary = isDefault,
        isSuperPrimary = isDefault,
    )

    private fun item(vararg rows: ContactDataRow) = assembleContacts(rows.toList()).single().toItem(RuntimeEnvironment.getApplication().resources)

    @Test
    fun theDefaultNumberComesFirstWithItsType() {
        val anna = item(
            number("+44 20 7946 0142", Phone.TYPE_WORK),
            number("+44 20 7946 0958", Phone.TYPE_MOBILE, isDefault = true),
        )
        assertEquals(listOf(ContactNumber("+44 20 7946 0958", "Mobile"), ContactNumber("+44 20 7946 0142", "Work")), anna.numbers)
        assertEquals("in the same order", anna.numbers.map(ContactNumber::number), anna.phones)
        assertTrue(anna.hasDefaultNumber)
    }

    @Test
    fun aTypeTheUserWroteIsShownAsWritten_andNoTypeAsNone() {
        val anna = item(
            number("+44 20 7946 0101", Phone.TYPE_CUSTOM, label = "Cabin"),
            number("+44 20 7946 0102", Phone.TYPE_CUSTOM, label = " "),
            number("+44 20 7946 0103", type = null),
        )
        assertEquals(listOf("Cabin", null, null), anna.numbers.map(ContactNumber::label))
        assertFalse(anna.hasDefaultNumber)
    }
}
