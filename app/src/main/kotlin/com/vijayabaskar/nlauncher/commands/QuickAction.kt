package com.vijayabaskar.nlauncher.commands

import kotlinx.serialization.Serializable

/**
 * A kind of action a query can offer, such as calling a typed number. Its name is stored in the
 * user's quick-action list, so an entry is never renamed; a new one goes at the end.
 */
@Serializable
enum class QuickActionKind {
    Call,
    Message,
    Email,
    AddContact,
    SetAlarm,
    StartTimer,
    ScheduleEvent,
    ShowOnMap,
    Share,
    SearchWeb,
    OpenLink,
}

/**
 * One action worked out from the query, ready to hand to the system. Plain data: the launcher
 * turns it into an intent with `SystemActions`, so nothing is sent until the user picks the row.
 */
sealed interface QuickAction {
    val kind: QuickActionKind

    data class Call(val number: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.Call
    }

    data class Message(val number: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.Message
    }

    data class Email(val address: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.Email
    }

    /** A new contact with the typed number or address filled in; either may be null, not both. */
    data class AddContact(val phone: String? = null, val email: String? = null) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.AddContact
    }

    /** An alarm at [hour] (0..23) and [minute] (0..59), with an optional label. */
    data class SetAlarm(val hour: Int, val minute: Int, val label: String? = null) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.SetAlarm
    }

    data class StartTimer(val seconds: Int, val label: String? = null) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.StartTimer
    }

    /** A new calendar event; a null [beginMs] lets the calendar app choose. */
    data class ScheduleEvent(val title: String?, val beginMs: Long? = null, val endMs: Long? = null, val allDay: Boolean = false) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.ScheduleEvent
    }

    /** A place by name or address, or a point when [latitude] and [longitude] are set. */
    data class ShowOnMap(val query: String, val latitude: Double? = null, val longitude: Double? = null) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.ShowOnMap
    }

    data class Share(val text: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.Share
    }

    /** A web search already worked out, on the engine named [engineName]. */
    data class SearchWeb(val url: String, val engineName: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.SearchWeb
    }

    /** A typed web address, with its scheme. */
    data class OpenLink(val url: String) : QuickAction {
        override val kind: QuickActionKind get() = QuickActionKind.OpenLink
    }
}
