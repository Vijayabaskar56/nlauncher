package com.vijayabaskar.nlauncher.commands

import java.time.ZoneId

/**
 * The order quick actions take until the user sets their own: opening a typed link, then what a
 * number or an address asks for, then the clock and the calendar, then what any text can do.
 * A kind added later goes where it fits here; its enum entry still goes at the end.
 */
val defaultQuickActionOrder: List<QuickActionKind> = listOf(
    QuickActionKind.OpenLink,
    QuickActionKind.Call,
    QuickActionKind.Message,
    QuickActionKind.Email,
    QuickActionKind.AddContact,
    QuickActionKind.SetAlarm,
    QuickActionKind.StartTimer,
    QuickActionKind.ScheduleEvent,
    QuickActionKind.SearchWeb,
    QuickActionKind.ShowOnMap,
    QuickActionKind.Share,
)

/**
 * One action a query offers. [display] is what it acts on, as typed. [takesEnter] marks the one
 * action Enter may run: the first, and only for a query that is plainly a number, an address, a
 * time, a span or a place, so Enter on plain text, a link or a day still runs the web rows.
 */
data class OfferedQuickAction(
    val action: QuickAction,
    val display: String,
    val takesEnter: Boolean,
)

/**
 * The actions [query], read as [kind], offers, in [order]: the user's enabled kinds, first to
 * last. A kind missing from [order] is not offered. [webSearch] is the search the query asks for,
 * on the user's engine; [zone] places a typed day on the calendar.
 */
fun quickActionsFor(
    query: String,
    kind: QueryKind,
    order: List<QuickActionKind>,
    webSearch: WebSearch?,
    zone: ZoneId,
): List<OfferedQuickAction> {
    val display = query.trim()
    val offered = actionsFor(kind, display, webSearch, zone).associateBy(QuickAction::kind)
    val ordered = order.distinct().mapNotNull(offered::get)
    val entersFirst = kind.isSpecific()
    return ordered.mapIndexed { index, action -> OfferedQuickAction(action, display, takesEnter = entersFirst && index == 0) }
}

private const val DAY_MS = 86_400_000L

/** Every action [kind] can offer, in no order; at most one per kind. */
private fun actionsFor(kind: QueryKind, display: String, webSearch: WebSearch?, zone: ZoneId): List<QuickAction> {
    val searchWeb = webSearch?.let { search -> QuickAction.SearchWeb(url = search.url, engineName = search.engineName) }
    return when (kind) {
        is QueryKind.PhoneNumber -> listOf(
            QuickAction.Call(kind.number),
            QuickAction.Message(kind.number),
            QuickAction.AddContact(phone = kind.number),
            QuickAction.Share(display),
        )
        is QueryKind.EmailAddress -> listOf(
            QuickAction.Email(kind.address),
            QuickAction.AddContact(email = kind.address),
            QuickAction.Share(display),
        )
        is QueryKind.Link -> listOf(QuickAction.OpenLink(kind.link.url), QuickAction.Share(display))
        is QueryKind.TimeOfDay -> listOf(QuickAction.SetAlarm(hour = kind.hour, minute = kind.minute))
        is QueryKind.Duration -> listOf(QuickAction.StartTimer(seconds = kind.seconds))
        is QueryKind.Day -> {
            val begin = kind.date.atStartOfDay(zone).toInstant().toEpochMilli()
            listOfNotNull(
                QuickAction.ScheduleEvent(title = kind.title, beginMs = begin, endMs = begin + DAY_MS, allDay = true),
                searchWeb,
                QuickAction.Share(display),
            )
        }
        is QueryKind.Coordinates -> listOf(
            QuickAction.ShowOnMap(query = display, latitude = kind.latitude, longitude = kind.longitude),
            QuickAction.Share(display),
        )
        is QueryKind.Text -> listOfNotNull(
            QuickAction.ScheduleEvent(title = kind.text),
            searchWeb,
            QuickAction.ShowOnMap(query = kind.text),
            QuickAction.Share(display),
        )
    }
}

/** Fewer digits than a local number has are more often a zip or an order number; they show pills but keep Enter off them. */
private const val MIN_ENTER_PHONE_DIGITS = 7

/** A query that can only mean one thing, so its first action may run on Enter. */
private fun QueryKind.isSpecific(): Boolean = when (this) {
    is QueryKind.PhoneNumber -> number.count(Char::isDigit) >= MIN_ENTER_PHONE_DIGITS
    is QueryKind.EmailAddress, is QueryKind.TimeOfDay, is QueryKind.Duration, is QueryKind.Coordinates -> true
    is QueryKind.Link, is QueryKind.Day, is QueryKind.Text -> false
}
