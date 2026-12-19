package com.vijayabaskar.nlauncher.settings

import kotlinx.serialization.Serializable

/**
 * One of the user's tags, in their order. A tag can exist with nothing tagged yet, so it is stored
 * apart from the items' tags. [pinned] tags show as chips at the top of the empty Search screen.
 */
@Serializable
data class TagEntry(
    val name: String,
    val pinned: Boolean = true,
)

/**
 * What a marked result looked like when the user tagged, starred or hid it. Search can only find a
 * contact, event or file while something is typed, so favourites, a tag's items and the hidden
 * list draw and open such a result from this. Apps, shortcuts and settings are read live instead;
 * for those only [title] is kept, to name one that is gone.
 */
@Serializable
data class SavedResult(
    val title: String,
    val subtitle: String? = null,
    /** What opens it: a contact's lookup URI, a file's content URI, an article's or a site's address. */
    val uri: String? = null,
    val mimeType: String? = null,
    /** An event's end; its id and start are in the key. */
    val endMs: Long? = null,
    val allDay: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** A contact's photo or a site's icon, as a URI. */
    val imageUri: String? = null,
    val colorArgb: Int? = null,
    /** Where an article came from, such as `Wikipedia`. */
    val source: String? = null,
)
