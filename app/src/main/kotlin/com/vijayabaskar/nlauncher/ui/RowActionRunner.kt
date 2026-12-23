package com.vijayabaskar.nlauncher.ui

import android.content.Context
import android.text.format.DateUtils
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.system.SystemActions
import java.util.Formatter
import java.util.Locale

/**
 * Sends each action a row can ask for to whatever does it. [onQuickAction] calls, texts or emails a
 * contact; [onOwnAction] is for the rest, see [runOwnAction].
 */
internal fun resultRowActions(
    onQuickAction: (QuickActionResult) -> Unit,
    onSetFavorite: (LauncherResult, Boolean) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onOwnAction: (LauncherResult, ResultAction) -> Unit,
) = ResultRowActions { result, action, number ->
    when (action) {
        ResultAction.Call, ResultAction.Message, ResultAction.Email ->
            (result as? ContactResult)?.let { found -> contactQuickActionResult(found.contact, action, number) }?.let(onQuickAction)
        ResultAction.AddToFavourites, ResultAction.RemoveFromFavourites -> onSetFavorite(result, action == ResultAction.AddToFavourites)
        ResultAction.AppInfo -> (result as? AppResult)?.let { found -> onAppInfo(found.app) }
        else -> onOwnAction(result, action)
    }
}

/**
 * Runs one of the actions a found row or a link has of its own: share it, show its folder, copy its
 * address, or get directions to it. False when there is nothing to act on or no app takes it; the
 * caller says so.
 */
internal suspend fun SystemActions.runOwnAction(context: Context, result: LauncherResult, action: ResultAction): Boolean = when (action) {
    ResultAction.Share -> when (result) {
        is FileResult -> shareFile(result.file.contentUri, result.file.mimeType)
        is EventResult -> shareAbout(result.title, eventShareText(context, result.event))
        else -> result.linkUrl?.let { url -> shareAbout(result.title, url) } == true
    }
    ResultAction.ShowInFolder -> (result as? FileResult)?.let { found -> showInFolder(found.file.contentUri) } == true
    ResultAction.CopyLink -> result.linkUrl?.let { url ->
        copy(url)
        true
    } == true
    ResultAction.Directions -> (result as? EventResult)?.event?.place?.let(::directionsTo) == true
    else -> false
}

/**
 * An event as a message: its title, when and where, a line each. The time is written out in full:
 * the row's "Tomorrow" would be wrong by the time somebody reads it.
 */
internal fun eventShareText(context: Context, event: EventItem): String {
    val dateFlags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_YEAR
    val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
    // A whole-day event is stored from midnight to midnight UTC, whatever zone the phone is in.
    val time = if (event.allDay) {
        DateUtils.formatDateRange(context, Formatter(locale), event.beginMs, event.endMs, dateFlags, "UTC")
    } else {
        DateUtils.formatDateRange(context, Formatter(locale), event.beginMs, event.endMs, dateFlags or DateUtils.FORMAT_SHOW_TIME)
    }
    return listOfNotNull(event.title, time.toString(), event.place?.takeIf(String::isNotBlank)).joinToString("\n")
}
