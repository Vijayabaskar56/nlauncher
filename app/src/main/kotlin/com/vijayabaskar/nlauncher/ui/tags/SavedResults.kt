package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.online.places.parsePlaceKey
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.isNumberOrAddress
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

/**
 * Whether the user can tag, star or hide this row. A quick action, a command and an access row are
 * worked out from the query, so there is nothing lasting to mark.
 */
val LauncherResult.isMarkable: Boolean
    get() = resultKey != null && this !is QuickActionResult

/**
 * What to store when this row is marked: its name, for a placeholder row while it cannot be read
 * live. Null for an app, which is read live, and for a contact whose only name is a number or an
 * address, which must not reach the settings file.
 */
fun LauncherResult.toSavedResult(): SavedResult? = when (this) {
    is AppResult, is QuickActionResult, is CommandResult, is AccessResult -> null
    is ContactResult -> if (isNumberOrAddress(contact.name)) null else SavedResult(title)
    // The key holds only an event's id and start or a file's URI, so the saved name is what draws
    // the placeholder while the provider is off or lacks access.
    is EventResult, is FileResult -> SavedResult(title)
    is ShortcutResult, is SettingResult, is ArticleResult, is WebsiteResult, is PlaceResult -> SavedResult(title)
}

/**
 * The row for [key] built from the key and [title] alone, for the kinds whose key opens them: an
 * article's or a site's address, a place's position. Null for every other kind, which needs its provider.
 */
fun rowFromKey(key: ResultKey, title: String): ProviderResult? = when (key.kind) {
    ResultKind.Article -> ArticleResult(ArticleItem(title = title, url = key.value, source = ""))
    ResultKind.Website -> WebsiteResult(WebsiteItem(url = key.value, title = title))
    ResultKind.Place -> parsePlaceKey(key.value)?.let { place ->
        PlaceResult(PlaceItem(placeId = key.value, name = title, latitude = place.latitude, longitude = place.longitude))
    }
    ResultKind.App, ResultKind.Shortcut, ResultKind.Setting, ResultKind.Contact,
    ResultKind.Event, ResultKind.File, ResultKind.QuickAction -> null
}
