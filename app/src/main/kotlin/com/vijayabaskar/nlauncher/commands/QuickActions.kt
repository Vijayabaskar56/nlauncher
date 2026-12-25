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
    QuickActionKind.NewNote,
    QuickActionKind.SearchWeb,
    QuickActionKind.SearchInApp,
    QuickActionKind.CustomIntent,
    QuickActionKind.ShowOnMap,
    QuickActionKind.Share,
)

/**
 * One action a query offers. [display] is what it acts on, as typed. [takesEnter] marks the one
 * action Enter may run: the first that reads the query itself, and only for a query that is
 * plainly a number, an address, a time, a span or a place, so Enter on plain text, a link or a day
 * still runs the web rows. An app search or a custom action never takes Enter.
 */
data class OfferedQuickAction(
    val action: QuickAction,
    val display: String,
    val takesEnter: Boolean,
)

/**
 * The actions [query], read as [kind], offers, in [order]: the user's enabled kinds, first to
 * last. A kind missing from [order] is not offered. [webSearch] is the search the query asks for,
 * on the user's engine; [zone] places a typed day on the calendar. Any query also offers a search
 * in each of [searchApps] and each valid one of [customActions], in their order, where their kind
 * sits in [order], and a new note in the app [noteTaker] when there is one.
 */
fun quickActionsFor(
    query: String,
    kind: QueryKind,
    order: List<QuickActionKind>,
    webSearch: WebSearch?,
    zone: ZoneId,
    searchApps: List<SearchableApp> = emptyList(),
    customActions: List<CustomIntentAction> = emptyList(),
    noteTaker: String? = null,
): List<OfferedQuickAction> {
    val display = query.trim()
    val offered: Map<QuickActionKind, List<QuickAction>> = actionsFor(kind, display, webSearch, zone).groupBy(QuickAction::kind) +
        mapOf(
            QuickActionKind.SearchInApp to searchApps.map { app -> QuickAction.SearchInApp(app.packageName, app.label, display) },
            QuickActionKind.CustomIntent to customActions.mapNotNull { action -> action.actionFor(display) },
            QuickActionKind.NewNote to listOfNotNull(noteTaker?.let { packageName -> QuickAction.NewNote(packageName, display) }),
        )
    val ordered = order.distinct().flatMap { orderedKind -> offered[orderedKind].orEmpty() }
    val enterTarget = if (kind.isSpecific()) ordered.firstOrNull { action -> action.kind !in NEVER_ENTER } else null
    return ordered.map { action -> OfferedQuickAction(action, display, takesEnter = action === enterTarget) }
}

/** Kinds that act on any text, so a query that plainly means one thing keeps Enter for that. */
private val NEVER_ENTER = setOf(QuickActionKind.SearchInApp, QuickActionKind.CustomIntent, QuickActionKind.NewNote)

private const val DAY_MS = 86_400_000L

/** Every built-in action [kind] can offer, in no order; at most one per kind. */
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
