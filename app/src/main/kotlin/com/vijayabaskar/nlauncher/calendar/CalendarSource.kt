package com.vijayabaskar.nlauncher.calendar

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import com.vijayabaskar.nlauncher.localsearch.LIKE_ESCAPE_CLAUSE
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.intOrNull
import com.vijayabaskar.nlauncher.localsearch.likeContains
import com.vijayabaskar.nlauncher.localsearch.longOrNull
import com.vijayabaskar.nlauncher.localsearch.queryOrNull
import com.vijayabaskar.nlauncher.localsearch.stringOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

/** At most this many instances are read for one query, so a broad query on a busy calendar stays quick. */
private const val MAX_INSTANCES = 500

/**
 * Searches calendar events in [window] around now. Returns nothing until the user grants
 * `READ_CALENDAR`; it never asks. [excludedCalendarIds] is read on every search, so a settings
 * change applies to the next keystroke.
 */
class CalendarSource(
    private val contentResolver: ContentResolver,
    private val permissions: PermissionChecker,
    private val excludedCalendarIds: () -> Set<Long> = { emptySet() },
    private val window: CalendarWindow = CalendarWindow(),
    private val clock: Clock = Clock.systemDefaultZone(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The events [query] finds by title, location or description, best first, at most [limit]. See [rankEvents]. */
    suspend fun search(query: String, limit: Int): List<CalendarEvent> {
        if (limit <= 0) return emptyList()
        val localQuery = LocalQuery.of(query) ?: return emptyList()
        if (!permissions.isGranted(Manifest.permission.READ_CALENDAR)) return emptyList()
        val excluded = excludedCalendarIds()
        val now = clock.instant()
        return withContext(ioDispatcher) {
            val instances = readInstances(localQuery, excluded, now)
            rankEvents(instances, query, now, clock.zone, limit, excluded)
        }
    }

    /**
     * Every visible occurrence from the start of today through [days] days ahead, in begin order,
     * at most [limit], for the calendar widget; [agendaDays] drops the ones already over. Null
     * while `READ_CALENDAR` is not granted, so the widget can ask for it.
     */
    suspend fun upcoming(days: Long, limit: Int): List<CalendarEvent>? {
        if (!permissions.isGranted(Manifest.permission.READ_CALENDAR)) return null
        val now = clock.instant()
        // A day back, so an event that began yesterday and is still under way is read too.
        val start = now.atZone(clock.zone).toLocalDate().minusDays(1).atStartOfDay(clock.zone).toInstant()
        val end = now.plus(java.time.Duration.ofDays(days))
        val uri = Instances.CONTENT_URI.buildUpon().also { builder ->
            ContentUris.appendId(builder, start.toEpochMilli())
            ContentUris.appendId(builder, end.toEpochMilli())
        }.build()
        val excluded = excludedCalendarIds()
        var selection = "${Instances.VISIBLE} = 1"
        // Ids are longs, so inlining them is safe.
        if (excluded.isNotEmpty()) selection += " AND ${Instances.CALENDAR_ID} NOT IN (${excluded.joinToString()})"
        return withContext(ioDispatcher) {
            contentResolver.queryOrNull(
                uri = uri,
                projection = INSTANCE_PROJECTION,
                selection = selection,
                selectionArgs = null,
                sortOrder = "${Instances.BEGIN} ASC",
            ) { cursor ->
                val events = ArrayList<CalendarEvent>()
                while (events.size < limit && cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    cursor.toEvent()?.let(events::add)
                }
                events
            }.orEmpty()
        }
    }

    /**
     * The occurrence that starts at [beginMs] of each event in [occurrences] (event id to begin),
     * where it still exists. For the events the user tagged or starred, so they show as they are now.
     */
    suspend fun occurrences(occurrences: List<Pair<Long, Long>>): List<CalendarEvent> {
        if (occurrences.isEmpty()) return emptyList()
        if (!permissions.isGranted(Manifest.permission.READ_CALENDAR)) return emptyList()
        return withContext(ioDispatcher) {
            occurrences.distinct().mapNotNull { (eventId, beginMs) ->
                currentCoroutineContext().ensureActive()
                readOccurrence(eventId, beginMs)
            }
        }
    }

    private suspend fun readOccurrence(eventId: Long, beginMs: Long): CalendarEvent? {
        val uri = Instances.CONTENT_URI.buildUpon().also { builder ->
            ContentUris.appendId(builder, beginMs)
            ContentUris.appendId(builder, beginMs + 1)
        }.build()
        return contentResolver.queryOrNull(
            uri = uri,
            projection = INSTANCE_PROJECTION,
            selection = "${Instances.EVENT_ID} = ? AND ${Instances.BEGIN} = ?",
            selectionArgs = arrayOf(eventId.toString(), beginMs.toString()),
            sortOrder = null,
        ) { cursor -> if (cursor.moveToFirst()) cursor.toEvent() else null }
    }

    /** Every calendar on the device, for a settings page that excludes some from search. */
    suspend fun calendars(): List<CalendarInfo> {
        if (!permissions.isGranted(Manifest.permission.READ_CALENDAR)) return emptyList()
        return withContext(ioDispatcher) {
            contentResolver.queryOrNull(
                uri = Calendars.CONTENT_URI,
                projection = CALENDAR_PROJECTION,
                selection = null,
                selectionArgs = null,
                sortOrder = "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
            ) { cursor ->
                val calendars = ArrayList<CalendarInfo>(cursor.count.coerceAtLeast(0))
                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    cursor.toCalendarInfo()?.let(calendars::add)
                }
                calendars
            }.orEmpty()
        }
    }

    private suspend fun readInstances(localQuery: LocalQuery, excluded: Set<Long>, now: Instant): List<CalendarEvent> {
        val bounds = window.boundsAt(now)
        val uri = Instances.CONTENT_URI.buildUpon().also { builder ->
            ContentUris.appendId(builder, bounds.start.toEpochMilli())
            ContentUris.appendId(builder, bounds.endExclusive.toEpochMilli())
        }.build()

        val pattern = likeContains(localQuery.longestRawWord)
        var selection = "(${Instances.TITLE} LIKE ? $LIKE_ESCAPE_CLAUSE" +
            " OR ${Instances.EVENT_LOCATION} LIKE ? $LIKE_ESCAPE_CLAUSE" +
            " OR ${Instances.DESCRIPTION} LIKE ? $LIKE_ESCAPE_CLAUSE)" +
            " AND ${Instances.VISIBLE} = 1"
        // Ids are longs, so inlining them is safe.
        if (excluded.isNotEmpty()) selection += " AND ${Instances.CALENDAR_ID} NOT IN (${excluded.joinToString()})"

        return contentResolver.queryOrNull(
            uri = uri,
            projection = INSTANCE_PROJECTION,
            selection = selection,
            selectionArgs = arrayOf(pattern, pattern, pattern),
            sortOrder = "${Instances.BEGIN} ASC",
        ) { cursor ->
            val events = ArrayList<CalendarEvent>()
            while (events.size < MAX_INSTANCES && cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                cursor.toEvent()?.let(events::add)
            }
            events
        }.orEmpty()
    }

    private fun Cursor.toEvent(): CalendarEvent? {
        val eventId = longOrNull(Instances.EVENT_ID) ?: return null
        val begin = longOrNull(Instances.BEGIN) ?: return null
        return CalendarEvent(
            eventId = eventId,
            calendarId = longOrNull(Instances.CALENDAR_ID) ?: return null,
            title = stringOrNull(Instances.TITLE).orEmpty(),
            location = stringOrNull(Instances.EVENT_LOCATION)?.takeIf(String::isNotBlank),
            description = stringOrNull(Instances.DESCRIPTION)?.takeIf(String::isNotBlank),
            begin = Instant.ofEpochMilli(begin),
            end = Instant.ofEpochMilli(longOrNull(Instances.END) ?: begin),
            isAllDay = intOrNull(Instances.ALL_DAY) == 1,
            color = intOrNull(Instances.DISPLAY_COLOR),
        )
    }

    private fun Cursor.toCalendarInfo(): CalendarInfo? = CalendarInfo(
        id = longOrNull(Calendars._ID) ?: return null,
        displayName = stringOrNull(Calendars.CALENDAR_DISPLAY_NAME).orEmpty(),
        accountName = stringOrNull(Calendars.ACCOUNT_NAME),
        color = intOrNull(Calendars.CALENDAR_COLOR),
        isVisible = intOrNull(Calendars.VISIBLE) != 0,
    )

    private companion object {
        val INSTANCE_PROJECTION = arrayOf(
            Instances.EVENT_ID,
            Instances.CALENDAR_ID,
            Instances.TITLE,
            Instances.EVENT_LOCATION,
            Instances.DESCRIPTION,
            Instances.BEGIN,
            Instances.END,
            Instances.ALL_DAY,
            Instances.DISPLAY_COLOR,
        )

        val CALENDAR_PROJECTION = arrayOf(
            Calendars._ID,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.ACCOUNT_NAME,
            Calendars.CALENDAR_COLOR,
            Calendars.VISIBLE,
        )
    }
}

/** The event in the calendar app. To open one repeat, the caller adds its begin and end as extras. */
val CalendarEvent.contentUri: Uri
    get() = ContentUris.withAppendedId(Events.CONTENT_URI, eventId)
