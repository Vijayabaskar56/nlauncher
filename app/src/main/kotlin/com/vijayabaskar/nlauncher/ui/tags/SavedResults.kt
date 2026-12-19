package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.PlaceResult
import com.vijayabaskar.nlauncher.ui.ProviderResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.ShortcutResult
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import com.vijayabaskar.nlauncher.ui.resultKey

/** The separator in an event's key value, `<eventId>@<beginMs>`; see [EventResult.key]. */
private const val EVENT_KEY_SEPARATOR = '@'

/**
 * Whether the user can tag, star or hide this row. A quick action, a command and an access row are
 * worked out from the query, so there is nothing lasting to mark.
 */
val LauncherResult.isMarkable: Boolean
    get() = resultKey != null && this !is QuickActionResult

/** What to store when this row is marked: enough to draw and open it with nothing typed. Null for an app, which is read live. */
fun LauncherResult.toSavedResult(): SavedResult? = when (this) {
    is AppResult, is QuickActionResult, is CommandResult, is AccessResult -> null
    is ShortcutResult -> SavedResult(title = title, subtitle = subtitle)
    is SettingResult -> SavedResult(title = title)
    is ContactResult -> SavedResult(title = title, subtitle = subtitle, uri = contact.lookupUri, imageUri = contact.photoUri)
    is EventResult -> SavedResult(
        title = title,
        subtitle = event.detail,
        endMs = event.endMs,
        allDay = event.allDay,
        colorArgb = event.colorArgb,
    )
    is FileResult -> SavedResult(title = title, subtitle = file.detail, uri = file.contentUri, mimeType = file.mimeType)
    is ArticleResult -> SavedResult(
        title = title,
        subtitle = article.summary,
        uri = article.url,
        imageUri = article.imageUrl,
        source = article.source,
    )
    is WebsiteResult -> SavedResult(title = title, subtitle = website.description, uri = website.url, imageUri = website.iconUrl)
    is PlaceResult -> SavedResult(title = title, subtitle = place.detail, latitude = place.latitude, longitude = place.longitude)
}

/**
 * The row [saved] was taken from, for a kind search only finds while something is typed. Null for
 * the kinds read live (apps, shortcuts, settings) and for a snapshot missing what opens it.
 */
fun savedProviderResult(key: ResultKey, saved: SavedResult): ProviderResult? = when (key.kind) {
    ResultKind.Contact -> saved.uri?.let { lookupUri ->
        // The row shows one way to reach the contact; it was a number unless it was an address.
        val detail = saved.subtitle
        val isEmail = detail != null && '@' in detail
        ContactResult(
            ContactItem(
                lookupKey = key.value,
                lookupUri = lookupUri,
                name = saved.title,
                phones = if (isEmail) emptyList() else listOfNotNull(detail),
                emails = if (isEmail) listOfNotNull(detail) else emptyList(),
                photoUri = saved.imageUri,
            ),
        )
    }
    ResultKind.Event -> {
        val eventId = key.value.substringBefore(EVENT_KEY_SEPARATOR).toLongOrNull()
        val beginMs = key.value.substringAfter(EVENT_KEY_SEPARATOR, missingDelimiterValue = "").toLongOrNull()
        if (eventId == null || beginMs == null) {
            null
        } else {
            EventResult(
                EventItem(
                    eventId = eventId,
                    title = saved.title,
                    beginMs = beginMs,
                    endMs = saved.endMs ?: beginMs,
                    allDay = saved.allDay,
                    detail = saved.subtitle,
                    colorArgb = saved.colorArgb,
                ),
            )
        }
    }
    ResultKind.File -> FileResult(FileItem(contentUri = key.value, name = saved.title, mimeType = saved.mimeType, detail = saved.subtitle))
    ResultKind.Article -> ArticleResult(
        ArticleItem(title = saved.title, summary = saved.subtitle, url = key.value, imageUrl = saved.imageUri, source = saved.source.orEmpty()),
    )
    ResultKind.Website -> WebsiteResult(WebsiteItem(url = key.value, title = saved.title, description = saved.subtitle, iconUrl = saved.imageUri))
    ResultKind.Place -> {
        val latitude = saved.latitude
        val longitude = saved.longitude
        if (latitude == null || longitude == null) {
            null
        } else {
            PlaceResult(PlaceItem(placeId = key.value, name = saved.title, latitude = latitude, longitude = longitude, detail = saved.subtitle))
        }
    }
    ResultKind.App, ResultKind.Shortcut, ResultKind.Setting, ResultKind.QuickAction -> null
}
