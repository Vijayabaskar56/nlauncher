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
        Data.DATA1, Phone.NORMALIZED_NUMBER, Phone.TYPE, Data.IS_PRIMARY, Data.IS_SUPER_PRIMARY,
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
    fun `contacts come back merged, ranked and with their numbers`() = runTest {
        val contacts = source().search("ann", limit = 10)

        assertEquals(listOf("Anna Lee", "Joanna"), contacts.map(Contact::displayName))
        val anna = contacts.first()
        assertEquals("key7", anna.lookupKey)
        assertEquals("content://photo/7", anna.photoThumbnailUri)
        assertEquals(listOf("555 0100", "555 0111"), anna.phones.map(ContactPhone::number))
        assertEquals("555 0111", anna.primaryPhone?.number)
        assertEquals(listOf("anna@example.com"), anna.emails)
    }

    @Test
    fun `one read covers names, nicknames, numbers and emails`() = runTest {
        source().search("ann", limit = 10)

        val query = provider.queries.single()
        assertEquals(
            listOf(StructuredName.CONTENT_ITEM_TYPE, Nickname.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE),
            query.selectionArgs,
        )
    }

    @Test
    fun `a contact found by number keeps its other numbers and email`() = runTest {
        val anna = source().search("555-0111", limit = 10).single()

        assertEquals(listOf("555 0100", "555 0111"), anna.phones.map(ContactPhone::number))
        assertEquals(listOf("anna@example.com"), anna.emails)
    }

    @Test
    fun `an accented name is found without its accents`() = runTest {
        assertEquals(listOf("José Álvarez"), source().search("jose", limit = 10).map(Contact::displayName))
    }

    @Test
    fun `without the permission nothing is read`() = runTest {
        val contacts = source(permissions = { false }).search("ann", limit = 10)

        assertTrue(contacts.isEmpty())
        assertTrue(provider.queries.isEmpty())
    }

    @Test
    fun `a revoked permission reads as no results`() = runTest {
        provider.answer = { throw SecurityException("revoked") }

        assertTrue(source().search("ann", limit = 10).isEmpty())
    }

    @Test
    fun `a blank query reads nothing`() = runTest {
        assertTrue(source().search("  ", limit = 10).isEmpty())
        assertTrue(provider.queries.isEmpty())
    }
}
