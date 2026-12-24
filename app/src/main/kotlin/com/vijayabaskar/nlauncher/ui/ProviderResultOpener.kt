package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.system.SystemActions

/**
 * Hands [result] to the app that opens it. False when none would; [SystemActions] has already
 * told the user. A new result kind adds one branch here and nothing in the view model.
 */
internal fun SystemActions.open(result: ProviderResult): Boolean = when (result) {
    is ContactResult -> openContact(result.contact.lookupUri)
    is EventResult -> openEvent(result.event.eventId, result.event.beginMs, result.event.endMs)
    is FileResult -> openFile(result.file.contentUri, result.file.mimeType)
    is ArticleResult -> openLink(result.article.url)
    is WebsiteResult -> openLink(result.website.url)
    is NoteResult -> openNote(result.packageName, result.noteId)
    is QuickActionResult -> run(result.action)
}

internal fun SystemActions.run(action: QuickAction): Boolean = when (action) {
    is QuickAction.Call -> dial(action.number)
    is QuickAction.Message -> message(action.number)
    is QuickAction.Email -> email(action.address)
    is QuickAction.AddContact -> insertContact(phone = action.phone, email = action.email)
    is QuickAction.SetAlarm -> setAlarm(action.hour, action.minute, action.label)
    is QuickAction.StartTimer -> startTimer(action.seconds, action.label)
    is QuickAction.ScheduleEvent -> insertEvent(action.title, action.beginMs, action.endMs, action.allDay)
    is QuickAction.ShowOnMap -> showOnMap(action.query, action.latitude, action.longitude)
    is QuickAction.Share -> share(action.text)
    is QuickAction.SearchWeb -> openLink(action.url)
    is QuickAction.OpenLink -> openLink(action.url)
    is QuickAction.SearchInApp -> searchInApp(action.packageName, action.query)
    is QuickAction.CustomIntent -> startCustomIntent(action.intentAction, action.uri, action.packageName)
    is QuickAction.NewNote -> newNote(action.packageName, action.text)
}
