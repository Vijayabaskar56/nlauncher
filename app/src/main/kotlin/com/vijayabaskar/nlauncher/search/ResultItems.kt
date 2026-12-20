package com.vijayabaskar.nlauncher.search

// What each search provider hands back, as plain data. The launcher draws a row for each and opens
// it; a provider only fills these in. Text the user sees and the provider has to format, such as an
// event's time, comes in [detail]-style fields already formatted for the user's locale.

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
)

/** A file the phone's media store knows. */
data class FileItem(
    /** A content URI; opening it hands read access to the app that opens it. */
    val contentUri: String,
    val name: String,
    val mimeType: String? = null,
    /** Folder, size or date, formatted for the row. */
    val detail: String? = null,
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

/** A place near the user or one the query names. */
data class PlaceItem(
    /** Stable for this place at its source, such as an OpenStreetMap id; its [ResultKey] value. */
    val placeId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Address, kind or distance, formatted for the row. */
    val detail: String? = null,
)
