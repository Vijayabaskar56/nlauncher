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
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.intOrNull
import com.vijayabaskar.nlauncher.localsearch.longOrNull
import com.vijayabaskar.nlauncher.localsearch.queryOrNull
import com.vijayabaskar.nlauncher.localsearch.stringOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Searches the address book. Returns nothing until the user grants `READ_CONTACTS`; it never asks.
 *
 * Each search reads every name, nickname, number and email row and lets [rankContacts] decide.
 * A SQL `LIKE` prefilter would miss accented names ("jose" for "José") and numbers saved with
 * formatting, and a capped prefilter would drop real matches before ranking.
 */
class ContactSource(
    private val contentResolver: ContentResolver,
    private val permissions: PermissionChecker,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The contacts [query] finds, best first, at most [limit]. See [rankContacts] for the order. */
    suspend fun search(query: String, limit: Int): List<Contact> {
        if (limit <= 0) return emptyList()
        if (LocalQuery.of(query) == null) return emptyList()
        if (!permissions.isGranted(Manifest.permission.READ_CONTACTS)) return emptyList()
        return withContext(ioDispatcher) {
            rankContacts(assembleContacts(dataRows()), query, limit)
        }
    }

    private suspend fun dataRows(): List<ContactDataRow> = contentResolver.queryOrNull(
        uri = Data.CONTENT_URI,
        projection = DATA_PROJECTION,
        selection = "${Data.MIMETYPE} IN (?, ?, ?, ?)",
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
