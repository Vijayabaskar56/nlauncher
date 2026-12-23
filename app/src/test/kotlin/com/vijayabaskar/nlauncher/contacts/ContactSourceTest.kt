package com.vijayabaskar.nlauncher.contacts

import android.Manifest
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.RecordingProvider
import com.vijayabaskar.nlauncher.localsearch.cursorOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContactSourceTest {
    private lateinit var provider: RecordingProvider
    private val context = RuntimeEnvironment.getApplication()
    private val granted = PermissionChecker { permission -> permission == Manifest.permission.READ_CONTACTS }

    private val dataColumns = listOf(
        Data.CONTACT_ID, Data.LOOKUP_KEY, Data.DISPLAY_NAME, Data.PHOTO_THUMBNAIL_URI, Data.MIMETYPE,
        Data.DATA1, Phone.NORMALIZED_NUMBER, Phone.TYPE, Phone.LABEL, Data.IS_PRIMARY, Data.IS_SUPER_PRIMARY,
    )

    private fun dataRow(contactId: Long, name: String, mimeType: String, value: String, extra: Map<String, Any?> = emptyMap()) =
        mapOf(
            Data.CONTACT_ID to contactId,
            Data.LOOKUP_KEY to "key$contactId",
            Data.DISPLAY_NAME to name,
            Data.MIMETYPE to mimeType,
            Data.DATA1 to value,
        ) + extra

    @Before
    fun setUp() {
        provider = RecordingProvider.install(ContactsContract.AUTHORITY)
        provider.answer = {
            cursorOf(
                dataColumns,
                listOf(
                    dataRow(7, "Anna Lee", StructuredName.CONTENT_ITEM_TYPE, "Anna Lee", mapOf(Data.PHOTO_THUMBNAIL_URI to "content://photo/7")),
                    dataRow(7, "Anna Lee", Phone.CONTENT_ITEM_TYPE, "555 0100", mapOf(Phone.TYPE to Phone.TYPE_HOME)),
                    dataRow(7, "Anna Lee", Phone.CONTENT_ITEM_TYPE, "555 0111", mapOf(Phone.TYPE to Phone.TYPE_MOBILE)),
                    dataRow(7, "Anna Lee", Email.CONTENT_ITEM_TYPE, "anna@example.com"),
                    dataRow(8, "Joanna", StructuredName.CONTENT_ITEM_TYPE, "Joanna"),
                    dataRow(9, "José Álvarez", StructuredName.CONTENT_ITEM_TYPE, "José Álvarez"),
                ),
            )
        }
    }

    private fun source(permissions: PermissionChecker = granted) =
        ContactSource(context.contentResolver, permissions)

    @Test
    fun `contacts come back merged, with their numbers`() = runTest {
        val contacts = source().readAll().orEmpty()

        assertEquals(listOf("Anna Lee", "Joanna", "José Álvarez"), contacts.map(Contact::displayName))
        val anna = contacts.first()
        assertEquals("key7", anna.lookupKey)
        assertEquals("content://photo/7", anna.photoThumbnailUri)
        assertEquals(listOf("555 0100", "555 0111"), anna.phones.map(ContactPhone::number))
        assertEquals("555 0111", anna.primaryPhone?.number)
        assertEquals(listOf(Phone.TYPE_HOME, Phone.TYPE_MOBILE), anna.phones.map(ContactPhone::type))
        assertEquals("neither was chosen as the default", false, anna.hasDefaultPhone)
        assertEquals(listOf("anna@example.com"), anna.emails)
    }

    @Test
    fun `one read covers names, nicknames, numbers and emails`() = runTest {
        source().readAll()

        val query = provider.queries.single()
        assertEquals(
            listOf(StructuredName.CONTENT_ITEM_TYPE, Nickname.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE),
            query.selectionArgs,
        )
    }

    @Test
    fun `a contact found by number keeps its other numbers and email`() = runTest {
        val anna = rankContacts(source().readAll().orEmpty(), "555-0111", limit = 10).single()

        assertEquals(listOf("555 0100", "555 0111"), anna.phones.map(ContactPhone::number))
        assertEquals(listOf("anna@example.com"), anna.emails)
    }

    @Test
    fun `an accented name is found without its accents`() = runTest {
        val found = rankContacts(source().readAll().orEmpty(), "jose", limit = 10)

        assertEquals(listOf("José Álvarez"), found.map(Contact::displayName))
    }

    @Test
    fun `without the permission nothing is read`() = runTest {
        assertNull(source(permissions = { false }).readAll())
        assertTrue(provider.queries.isEmpty())
    }

    @Test
    fun `a revoked permission reads as a failed read, not an empty address book`() = runTest {
        provider.answer = { throw SecurityException("revoked") }

        assertNull(source().readAll())
    }
}
