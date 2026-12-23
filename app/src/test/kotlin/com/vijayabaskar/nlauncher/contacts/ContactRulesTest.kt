package com.vijayabaskar.nlauncher.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun row(
    contactId: Long,
    kind: ContactDataKind,
    value: String?,
    displayName: String? = "Contact $contactId",
    lookupKey: String = "lookup-$contactId",
    photo: String? = null,
    normalizedNumber: String? = null,
    phoneKind: PhoneKind = PhoneKind.Other,
    isPrimary: Boolean = false,
    isSuperPrimary: Boolean = false,
) = ContactDataRow(
    contactId = contactId,
    lookupKey = lookupKey,
    displayName = displayName,
    photoThumbnailUri = photo,
    kind = kind,
    value = value,
    normalizedNumber = normalizedNumber,
    phoneKind = phoneKind,
    isPrimary = isPrimary,
    isSuperPrimary = isSuperPrimary,
)

private fun contact(
    id: Long,
    name: String,
    phones: List<String> = emptyList(),
    emails: List<String> = emptyList(),
    nicknames: List<String> = emptyList(),
): Contact = assembleContacts(
    listOf(row(id, ContactDataKind.Name, name, displayName = name)) +
        phones.map { number -> row(id, ContactDataKind.Phone, number, displayName = name) } +
        emails.map { address -> row(id, ContactDataKind.Email, address, displayName = name) } +
        nicknames.map { nickname -> row(id, ContactDataKind.Nickname, nickname, displayName = name) },
).single()

private fun List<Contact>.names() = map(Contact::displayName)

class ContactRulesTest {
    @Test
    fun `rows of one contact become one entry with its numbers, emails and photo`() {
        val contacts = assembleContacts(
            listOf(
                row(1, ContactDataKind.Name, "Anna Lee", displayName = "Anna Lee", photo = "content://photo/1"),
                row(1, ContactDataKind.Phone, "+1 555-0100", displayName = "Anna Lee", phoneKind = PhoneKind.Mobile),
                row(1, ContactDataKind.Email, "anna@example.com", displayName = "Anna Lee"),
                row(2, ContactDataKind.Phone, "555-0199", displayName = "Ben"),
            ),
        )

        assertEquals(listOf("Anna Lee", "Ben"), contacts.names())
        val anna = contacts.first()
        assertEquals("lookup-1", anna.lookupKey)
        assertEquals("content://photo/1", anna.photoThumbnailUri)
        assertEquals(listOf("+1 555-0100"), anna.phones.map(ContactPhone::number))
        assertEquals(listOf("anna@example.com"), anna.emails)
    }

    @Test
    fun `a number saved in two raw contacts shows once, however it is formatted`() {
        val contacts = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "+1 (555) 010-0100", normalizedNumber = "+15550100100"),
                row(1, ContactDataKind.Phone, "+15550100100", normalizedNumber = "+15550100100"),
                row(1, ContactDataKind.Phone, "555 0199"),
                row(1, ContactDataKind.Phone, "555-0199"),
            ),
        )

        assertEquals(listOf("+1 (555) 010-0100", "555 0199"), contacts.single().phones.map(ContactPhone::number))
    }

    @Test
    fun `an email saved twice shows once, ignoring case`() {
        val contacts = assembleContacts(
            listOf(
                row(1, ContactDataKind.Email, "Anna@Example.com"),
                row(1, ContactDataKind.Email, "anna@example.com"),
            ),
        )

        assertEquals(listOf("Anna@Example.com"), contacts.single().emails)
    }

    @Test
    fun `a contact with no name is dropped`() {
        assertTrue(assembleContacts(listOf(row(1, ContactDataKind.Phone, "555", displayName = " "))).isEmpty())
    }

    @Test
    fun `the primary number is the default one, then a mobile, then the first`() {
        val superPrimary = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "111", isPrimary = true),
                row(1, ContactDataKind.Phone, "222", isPrimary = true, isSuperPrimary = true),
                row(1, ContactDataKind.Phone, "333", phoneKind = PhoneKind.Mobile),
            ),
        ).single()
        assertEquals("222", superPrimary.primaryPhone?.number)

        val primary = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "111", phoneKind = PhoneKind.Mobile),
                row(1, ContactDataKind.Phone, "222", isPrimary = true),
            ),
        ).single()
        assertEquals("222", primary.primaryPhone?.number)

        val mobile = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "111", phoneKind = PhoneKind.Home),
                row(1, ContactDataKind.Phone, "222", phoneKind = PhoneKind.Mobile),
            ),
        ).single()
        assertEquals("222", mobile.primaryPhone?.number)

        val first = assembleContacts(
            listOf(row(1, ContactDataKind.Phone, "111"), row(1, ContactDataKind.Phone, "222")),
        ).single()
        assertEquals("111", first.primaryPhone?.number)
    }

    @Test
    fun `a duplicate number keeps the default flag of either copy`() {
        val contact = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "111"),
                row(1, ContactDataKind.Phone, "222"),
                row(1, ContactDataKind.Phone, "2 2 2", isSuperPrimary = true),
            ),
        ).single()

        assertEquals("222", contact.primaryPhone?.number)
    }

    @Test
    fun `a contact without numbers has no primary number`() {
        assertNull(contact(1, "Anna").primaryPhone)
    }

    @Test
    fun `a name prefix beats a word start, which beats a match inside a word`() {
        val contacts = listOf(
            contact(1, "Joanna Smith"),
            contact(2, "Lee Anna"),
            contact(3, "Anna Lee"),
        )

        assertEquals(listOf("Anna Lee", "Lee Anna", "Joanna Smith"), rankContacts(contacts, "ann", limit = 10).names())
    }

    @Test
    fun `equal matches are in name order`() {
        val contacts = listOf(contact(1, "Annie"), contact(2, "Anna"))

        assertEquals(listOf("Anna", "Annie"), rankContacts(contacts, "ann", limit = 10).names())
    }

    @Test
    fun `a name match beats the same match in a nickname or email`() {
        val contacts = listOf(
            contact(1, "Robert Brown", emails = listOf("bob.brown@example.com")),
            contact(2, "Robert Green", nicknames = listOf("Bob")),
            contact(3, "Bobby Tables"),
        )

        assertEquals(
            listOf("Bobby Tables", "Robert Green", "Robert Brown"),
            rankContacts(contacts, "bob", limit = 10).names(),
        )
    }

    @Test
    fun `an email matches on its name part, not its domain`() {
        val contacts = listOf(contact(1, "Anna Lee", emails = listOf("anna@gmail.com")))

        assertTrue(rankContacts(contacts, "gmail", limit = 10).isEmpty())
        assertEquals(1, rankContacts(contacts, "anna", limit = 10).size)
    }

    @Test
    fun `a digit query matches phone numbers, ignoring formatting`() {
        val contacts = listOf(
            contact(1, "Anna Lee", phones = listOf("+1 (555) 010-0100")),
            contact(2, "Ben Ng", phones = listOf("555 0199")),
            contact(3, "Cara", phones = listOf("777 1234")),
        )

        assertEquals(listOf("Anna Lee"), rankContacts(contacts, "0100100", limit = 10).names())
        assertEquals(listOf("Anna Lee"), rankContacts(contacts, "010-0100", limit = 10).names())
        assertEquals(listOf("Ben Ng", "Anna Lee"), rankContacts(contacts, "555", limit = 10).names())
    }

    @Test
    fun `a number that starts with the digits beats one that only contains them`() {
        val contacts = listOf(
            contact(1, "Anna", phones = listOf("+44 555 1234")),
            contact(2, "Zed", phones = listOf("555 9876")),
        )

        assertEquals(listOf("Zed", "Anna"), rankContacts(contacts, "555", limit = 10).names())
    }

    @Test
    fun `a digit query shorter than three digits matches no numbers`() {
        val contacts = listOf(contact(1, "Anna", phones = listOf("555 1234")))

        assertTrue(rankContacts(contacts, "55", limit = 10).isEmpty())
    }

    @Test
    fun `a query with letters never matches a number`() {
        assertFalse(isPhoneQuery("555a"))
        assertTrue(isPhoneQuery("+1 (555) 010"))
        val contacts = listOf(contact(1, "Anna", phones = listOf("555 1234")))

        assertTrue(rankContacts(contacts, "555a", limit = 10).isEmpty())
    }

    @Test
    fun `results stop at the limit`() {
        val contacts = (1L..5L).map { id -> contact(id, "Anna $id") }

        assertEquals(2, rankContacts(contacts, "anna", limit = 2).size)
        assertTrue(rankContacts(contacts, "anna", limit = 0).isEmpty())
    }

    @Test
    fun `a blank query finds nothing`() {
        assertTrue(rankContacts(listOf(contact(1, "Anna")), " ", limit = 10).isEmpty())
    }

    @Test
    fun `the number a tap calls is listed first, the rest keep their order`() {
        val contact = assembleContacts(
            listOf(
                row(1, ContactDataKind.Phone, "111", phoneKind = PhoneKind.Home),
                row(1, ContactDataKind.Phone, "222", phoneKind = PhoneKind.Work),
                row(1, ContactDataKind.Phone, "333", phoneKind = PhoneKind.Mobile),
            ),
        ).single()

        assertEquals(listOf("333", "111", "222"), contact.phonesPrimaryFirst.map(ContactPhone::number))
    }

    @Test
    fun `a contact without numbers lists none`() {
        assertTrue(contact(1, "Anna").phonesPrimaryFirst.isEmpty())
    }
}
