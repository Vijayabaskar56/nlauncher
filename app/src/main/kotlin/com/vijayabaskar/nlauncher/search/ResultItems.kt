package com.vijayabaskar.nlauncher.search

import com.vijayabaskar.nlauncher.files.FileKind

// What each search provider hands back, as plain data. The launcher draws a row for each and opens
// it; a provider only fills these in. Text the user sees and the provider has to format, such as an
// event's time, comes in [detail]-style fields already formatted for the user's locale.

/** One of a contact's numbers, with its type as the user reads it, such as `Mobile`; null when it has none. */
data class ContactNumber(val number: String, val label: String? = null)

/** A person from the phone's contacts. */
data class ContactItem(
    /** `ContactsContract.Contacts.LOOKUP_KEY`: survives a re-sync, so it is this contact's [ResultKey] value. */
    val lookupKey: String,
    /** `ContactsContract.Contacts.getLookupUri`, as text; opening it shows the contact. */
    val lookupUri: String,
    val name: String,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    /** A content URI of the contact's photo, or null when they have none. */
    val photoUri: String? = null,
    /** [phones] in the same order, each with its type. Empty when the source gives no types. */
    val numbers: List<ContactNumber> = emptyList(),
    /** Whether the user set a default number for this contact, so a call never asks which. */
    val hasDefaultNumber: Boolean = false,
)

/** One occurrence of a calendar event. */
data class EventItem(
    val eventId: Long,
    val title: String,
    val beginMs: Long,
    val endMs: Long,
    val allDay: Boolean = false,
    /** When and where, formatted for the row, such as `Tue 14:00 · Room 3`. */
    val detail: String? = null,
    /** The calendar's colour as ARGB, or null to draw it in theme colours. */
    val colorArgb: Int? = null,
    /** Where it is, for directions; null when the event names no place. */
    val place: String? = null,
)

/** A file the phone's media store knows. */
data class FileItem(
    /** A content URI; opening it hands read access to the app that opens it. */
    val contentUri: String,
    val name: String,
    val mimeType: String? = null,
    /** Folder, size or date, formatted for the row. */
    val detail: String? = null,
    val kind: FileKind = FileKind.Other,
    /** Size and date apart, formatted for the locale, such as `3.4 MB` and `Yesterday 18:00`. */
    val sizeLabel: String? = null,
    val dateLabel: String? = null,
    /** How long a recording, song or video is; null when unknown. */
    val durationMs: Long? = null,
)

/** A summary from an encyclopedia such as Wikipedia. */
data class ArticleItem(
    val title: String,
    /** The intro, a sentence or two. */
    val summary: String? = null,
    val url: String,
    val imageUrl: String? = null,
    /** Which wiki it came from, such as `Wikipedia`. */
    val source: String,
    /** A few words on what the article is about, such as `Planet in the Solar System`. */
    val description: String? = null,
)

/** A preview of a site the query names. */
data class WebsiteItem(
    val url: String,
    val title: String,
    val description: String? = null,
    val iconUrl: String? = null,
)
