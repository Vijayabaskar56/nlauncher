package com.vijayabaskar.nlauncher.contacts

import com.vijayabaskar.nlauncher.localsearch.FieldMatch
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.bestOf
import com.vijayabaskar.nlauncher.localsearch.matchField

/** What a row of the contacts data table holds. */
enum class ContactDataKind { Name, Nickname, Phone, Email }

enum class PhoneKind { Mobile, Home, Work, Other }

/** One row of the contacts data table, as the source reads it. Several raw contacts can share a contact. */
data class ContactDataRow(
    val contactId: Long,
    val lookupKey: String,
    val displayName: String?,
    val photoThumbnailUri: String?,
    val kind: ContactDataKind,
    /** The name, nickname, number or address, as saved. */
    val value: String?,
    /** A phone number in E.164 form, when the system worked it out. */
    val normalizedNumber: String? = null,
    val phoneKind: PhoneKind = PhoneKind.Other,
    val isPrimary: Boolean = false,
    /** The number the user chose as the default for the whole contact. */
    val isSuperPrimary: Boolean = false,
    /** A phone number's type as the contacts provider codes it, finer than [phoneKind]; null when it has none. */
    val phoneType: Int? = null,
    /** The user's own word for the type, when they wrote one. */
    val phoneLabel: String? = null,
)

data class ContactPhone(
    /** As saved, formatting kept, for display and dialling. */
    val number: String,
    val kind: PhoneKind,
    internal val isPrimary: Boolean = false,
    internal val isSuperPrimary: Boolean = false,
    /** See [ContactDataRow.phoneType] and [ContactDataRow.phoneLabel]: what the type's name is made from. */
    val type: Int? = null,
    val label: String? = null,
)

/** One contact, its raw contacts merged. */
data class Contact(
    val id: Long,
    /** Stable across contact syncs and merges, unlike [id]: the key to remember a contact by. */
    val lookupKey: String,
    val displayName: String,
    val photoThumbnailUri: String?,
    val phones: List<ContactPhone>,
    val emails: List<String>,
    val nicknames: List<String>,
) {
    /** The number a tap calls: the user's default, else a primary, else a mobile, else the first. */
    val primaryPhone: ContactPhone? = phones.firstOrNull(ContactPhone::isSuperPrimary)
        ?: phones.firstOrNull(ContactPhone::isPrimary)
        ?: phones.firstOrNull { phone -> phone.kind == PhoneKind.Mobile }
        ?: phones.firstOrNull()

    /** Every number, [primaryPhone] first, so a row's subtitle and its Call agree. */
    val phonesPrimaryFirst: List<ContactPhone>
        get() {
            val primary = primaryPhone ?: return emptyList()
            return listOf(primary) + phones.filter { phone -> phone !== primary }
        }

    /** Whether the user chose a default among the numbers, so nothing has to ask which one. */
    val hasDefaultPhone: Boolean get() = phones.any(ContactPhone::isSuperPrimary)
}

/**
 * Below this many digits a number query matches no numbers: one or two digits are in nearly every
 * number, so they would list the whole address book.
 */
internal const val MIN_PHONE_QUERY_DIGITS = 3

private val PHONE_FORMATTING = setOf(' ', '+', '-', '(', ')', '.', '/')

/** True when [query] is a phone number as typed: digits, with only the usual formatting between them. */
fun isPhoneQuery(query: String): Boolean {
    val trimmed = query.trim()
    return trimmed.any(Char::isDigit) && trimmed.all { char -> char.isDigit() || char in PHONE_FORMATTING }
}

internal fun digitsOf(number: String): String = number.filter(Char::isDigit)

/**
 * Merges data rows into one [Contact] per contact id, in the order contacts first appear. The same
 * number or email saved in two raw contacts (an account and a messenger app, say) shows once.
 * A contact without a display name is dropped.
 */
fun assembleContacts(rows: List<ContactDataRow>): List<Contact> =
    rows.groupBy(ContactDataRow::contactId).values.mapNotNull(::assembleContact)

private fun assembleContact(rows: List<ContactDataRow>): Contact? {
    val first = rows.first()
    val displayName = rows.firstNotNullOfOrNull { row -> row.displayName?.takeIf(String::isNotBlank) } ?: return null

    val phonesByKey = LinkedHashMap<String, ContactPhone>()
    val emailsByKey = LinkedHashMap<String, String>()
    val nicknames = LinkedHashSet<String>()
    for (row in rows) {
        val value = row.value?.trim()?.takeIf(String::isNotEmpty) ?: continue
        when (row.kind) {
            ContactDataKind.Name -> Unit
            ContactDataKind.Nickname -> nicknames.add(value)
            ContactDataKind.Email -> emailsByKey.putIfAbsent(value.lowercase(), value)
            ContactDataKind.Phone -> {
                val key = digitsOf(row.normalizedNumber ?: value).ifEmpty { value }
                val phone = ContactPhone(value, row.phoneKind, row.isPrimary, row.isSuperPrimary, row.phoneType, row.phoneLabel)
                phonesByKey[key] = phonesByKey[key]?.let { kept ->
                    kept.copy(
                        isPrimary = kept.isPrimary || phone.isPrimary,
                        isSuperPrimary = kept.isSuperPrimary || phone.isSuperPrimary,
                    )
                } ?: phone
            }
        }
    }

    return Contact(
        id = first.contactId,
        lookupKey = first.lookupKey,
        displayName = displayName,
        photoThumbnailUri = rows.firstNotNullOfOrNull(ContactDataRow::photoThumbnailUri),
        phones = phonesByKey.values.toList(),
        emails = emailsByKey.values.toList(),
        nicknames = nicknames.toList(),
    )
}

/** Which part of a contact matched. Of two equal matches, the earlier field wins. */
private enum class MatchedField { Name, Nickname, Phone, Email }

private class RankedContact(val contact: Contact, val match: FieldMatch, val field: MatchedField)

private val rankedOrder: Comparator<RankedContact> = compareBy<RankedContact>(
    { ranked -> ranked.match },
    { ranked -> ranked.field },
    { ranked -> ranked.contact.displayName.lowercase() },
    { ranked -> ranked.contact.id },
)

/**
 * The contacts [query] finds, best first, at most [limit]. A match at the start of a name beats
 * one at the start of a later word, which beats one inside a word; then a name match beats a
 * nickname, number or email match; then names sort alphabetically. Emails match on the part
 * before the `@`, since every contact on one mail service shares the domain. A query that is a
 * phone number also matches numbers by their digits, whatever the formatting.
 */
fun rankContacts(contacts: List<Contact>, query: String, limit: Int): List<Contact> {
    if (limit <= 0) return emptyList()
    val localQuery = LocalQuery.of(query) ?: return emptyList()
    val queryDigits = if (isPhoneQuery(query)) digitsOf(query) else ""
    val matchesNumbers = queryDigits.length >= MIN_PHONE_QUERY_DIGITS

    val ranked = contacts.mapNotNull { contact ->
        val candidates = listOfNotNull(
            matchField(contact.displayName, localQuery)?.let { match -> match to MatchedField.Name },
            contact.nicknames.bestMatch { nickname -> matchField(nickname, localQuery) }
                ?.let { match -> match to MatchedField.Nickname },
            if (matchesNumbers) {
                contact.phones.bestMatch { phone -> matchDigits(phone.number, queryDigits) }
                    ?.let { match -> match to MatchedField.Phone }
            } else {
                null
            },
            contact.emails.bestMatch { email -> matchField(email.substringBefore('@'), localQuery) }
                ?.let { match -> match to MatchedField.Email },
        )
        val best = candidates.minWithOrNull(compareBy({ it.first }, { it.second })) ?: return@mapNotNull null
        RankedContact(contact, best.first, best.second)
    }
    return ranked.sortedWith(rankedOrder).take(limit).map(RankedContact::contact)
}

private inline fun <T> List<T>.bestMatch(match: (T) -> FieldMatch?): FieldMatch? =
    fold(null as FieldMatch?) { best, item -> bestOf(best, match(item)) }

private fun matchDigits(number: String, queryDigits: String): FieldMatch? {
    val digits = digitsOf(number)
    return when {
        digits.startsWith(queryDigits) -> FieldMatch.Prefix
        digits.contains(queryDigits) -> FieldMatch.Contains
        else -> null
    }
}
