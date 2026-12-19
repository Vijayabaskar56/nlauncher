package com.vijayabaskar.nlauncher.contacts

import android.Manifest
import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import com.vijayabaskar.nlauncher.localsearch.LIKE_ESCAPE_CLAUSE
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.intOrNull
import com.vijayabaskar.nlauncher.localsearch.likeContains
import com.vijayabaskar.nlauncher.localsearch.longOrNull
import com.vijayabaskar.nlauncher.localsearch.queryOrNull
import com.vijayabaskar.nlauncher.localsearch.stringOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * At most this many contacts are read for one query. The store's `LIKE` prefilter is loose, so a
 * one-letter query can match nearly everyone; the cap bounds the second read.
 */
private const val MAX_CANDIDATE_CONTACTS = 200

/** Searches the address book. Returns nothing until the user grants `READ_CONTACTS`; it never asks. */
class ContactSource(
    private val contentResolver: ContentResolver,
    private val permissions: PermissionChecker,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The contacts [query] finds, best first, at most [limit]. See [rankContacts] for the order. */
    suspend fun search(query: String, limit: Int): List<Contact> {
        if (limit <= 0) return emptyList()
        val localQuery = LocalQuery.of(query) ?: return emptyList()
        if (!permissions.isGranted(Manifest.permission.READ_CONTACTS)) return emptyList()
        return withContext(ioDispatcher) {
            val contactIds = candidateContactIds(query, localQuery)
            if (contactIds.isEmpty()) return@withContext emptyList()
            rankContacts(assembleContacts(dataRows(contactIds)), query, limit)
        }
    }

    /** Contacts whose name, nickname, email or number might match: a superset the rules narrow down. */
    private suspend fun candidateContactIds(query: String, localQuery: LocalQuery): Set<Long> {
        val textPattern = likeContains(localQuery.longestRawWord)
        var selection = "${Data.DISPLAY_NAME} LIKE ? $LIKE_ESCAPE_CLAUSE" +
            " OR (${Data.MIMETYPE} IN (?, ?) AND ${Data.DATA1} LIKE ? $LIKE_ESCAPE_CLAUSE)"
        val selectionArgs = mutableListOf(textPattern, Nickname.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, textPattern)

        val queryDigits = if (isPhoneQuery(query)) digitsOf(query) else ""
        if (queryDigits.length >= MIN_PHONE_QUERY_DIGITS) {
            // "%5%5%5%" finds the digits in order whatever formatting sits between them.
            selection += " OR (${Data.MIMETYPE} = ? AND ${Data.DATA1} LIKE ?)"
            selectionArgs += Phone.CONTENT_ITEM_TYPE
            selectionArgs += queryDigits.toList().joinToString(separator = "%", prefix = "%", postfix = "%")
        }

        return contentResolver.queryOrNull(
            uri = Data.CONTENT_URI,
            projection = arrayOf(Data.CONTACT_ID),
            selection = selection,
            selectionArgs = selectionArgs.toTypedArray(),
            sortOrder = null,
        ) { cursor ->
            val ids = LinkedHashSet<Long>()
            val idColumn = cursor.getColumnIndexOrThrow(Data.CONTACT_ID)
            while (ids.size < MAX_CANDIDATE_CONTACTS && cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                ids.add(cursor.getLong(idColumn))
            }
            ids
        }.orEmpty()
    }

    /** Every name, nickname, number and email row of [contactIds], so each result shows all its numbers. */
    private suspend fun dataRows(contactIds: Set<Long>): List<ContactDataRow> = contentResolver.queryOrNull(
        uri = Data.CONTENT_URI,
        projection = DATA_PROJECTION,
        // Ids are longs read back from the provider, so inlining them is safe.
        selection = "${Data.CONTACT_ID} IN (${contactIds.joinToString()}) AND ${Data.MIMETYPE} IN (?, ?, ?, ?)",
        selectionArgs = arrayOf(
            StructuredName.CONTENT_ITEM_TYPE,
            Nickname.CONTENT_ITEM_TYPE,
            Phone.CONTENT_ITEM_TYPE,
            Email.CONTENT_ITEM_TYPE,
        ),
        sortOrder = "${Data.CONTACT_ID}, ${Data.RAW_CONTACT_ID}, ${Data._ID}",
    ) { cursor ->
        val rows = ArrayList<ContactDataRow>(cursor.count.coerceAtLeast(0))
        while (cursor.moveToNext()) {
            currentCoroutineContext().ensureActive()
            cursor.toDataRow()?.let(rows::add)
        }
        rows
    }.orEmpty()

    private fun Cursor.toDataRow(): ContactDataRow? {
        val contactId = longOrNull(Data.CONTACT_ID) ?: return null
        val lookupKey = stringOrNull(Data.LOOKUP_KEY) ?: return null
        val kind = when (stringOrNull(Data.MIMETYPE)) {
            StructuredName.CONTENT_ITEM_TYPE -> ContactDataKind.Name
            Nickname.CONTENT_ITEM_TYPE -> ContactDataKind.Nickname
            Phone.CONTENT_ITEM_TYPE -> ContactDataKind.Phone
            Email.CONTENT_ITEM_TYPE -> ContactDataKind.Email
            else -> return null
        }
        return ContactDataRow(
            contactId = contactId,
            lookupKey = lookupKey,
            displayName = stringOrNull(Data.DISPLAY_NAME),
            photoThumbnailUri = stringOrNull(Data.PHOTO_THUMBNAIL_URI),
            kind = kind,
            value = stringOrNull(Data.DATA1),
            normalizedNumber = if (kind == ContactDataKind.Phone) stringOrNull(Phone.NORMALIZED_NUMBER) else null,
            phoneKind = if (kind == ContactDataKind.Phone) phoneKindOf(intOrNull(Phone.TYPE)) else PhoneKind.Other,
            isPrimary = intOrNull(Data.IS_PRIMARY) == 1,
            isSuperPrimary = intOrNull(Data.IS_SUPER_PRIMARY) == 1,
        )
    }

    private companion object {
        val DATA_PROJECTION = arrayOf(
            Data.CONTACT_ID,
            Data.LOOKUP_KEY,
            Data.DISPLAY_NAME,
            Data.PHOTO_THUMBNAIL_URI,
            Data.MIMETYPE,
            Data.DATA1,
            Phone.NORMALIZED_NUMBER,
            Phone.TYPE,
            Data.IS_PRIMARY,
            Data.IS_SUPER_PRIMARY,
        )

        fun phoneKindOf(type: Int?): PhoneKind = when (type) {
            Phone.TYPE_MOBILE -> PhoneKind.Mobile
            Phone.TYPE_HOME -> PhoneKind.Home
            Phone.TYPE_WORK, Phone.TYPE_WORK_MOBILE -> PhoneKind.Work
            else -> PhoneKind.Other
        }
    }
}

/** The URI that opens this contact in the contacts app and survives a contacts sync. */
val Contact.lookupUri: Uri
    get() = ContactsContract.Contacts.getLookupUri(id, lookupKey)
