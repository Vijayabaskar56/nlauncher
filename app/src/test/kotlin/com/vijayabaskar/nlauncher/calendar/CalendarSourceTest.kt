package com.vijayabaskar.nlauncher.calendar

import android.Manifest
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.RecordingProvider
import com.vijayabaskar.nlauncher.localsearch.cursorOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarSourceTest {
    private lateinit var provider: RecordingProvider
    private val context = RuntimeEnvironment.getApplication()
    private val now = Instant.parse("2025-02-26T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val granted = PermissionChecker { permission -> permission == Manifest.permission.READ_CALENDAR }

    private val instanceColumns = listOf(
        Instances.EVENT_ID, Instances.CALENDAR_ID, Instances.TITLE, Instances.EVENT_LOCATION, Instances.DESCRIPTION,
        Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.DISPLAY_COLOR,
    )

    private fun instance(eventId: Long, title: String, begin: String, allDay: Int = 0, calendarId: Long = 1) = mapOf(
        Instances.EVENT_ID to eventId,
        Instances.CALENDAR_ID to calendarId,
        Instances.TITLE to title,
        Instances.BEGIN to Instant.parse(begin).toEpochMilli(),
        Instances.END to Instant.parse(begin).plusSeconds(3600).toEpochMilli(),
        Instances.ALL_DAY to allDay,
        Instances.DISPLAY_COLOR to 0xFF336699.toInt(),
    )

    @Before
    fun setUp() {
        provider = RecordingProvider.install(CalendarContract.AUTHORITY)
        provider.answer = { query ->
            if (query.uri.pathSegments.firstOrNull() == "calendars") {
                cursorOf(
                    listOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_COLOR, Calendars.VISIBLE),
                    listOf(
                        mapOf(Calendars._ID to 1L, Calendars.CALENDAR_DISPLAY_NAME to "Personal", Calendars.ACCOUNT_NAME to "me@example.com", Calendars.VISIBLE to 1),
                        mapOf(Calendars._ID to 4L, Calendars.CALENDAR_DISPLAY_NAME to "Holidays", Calendars.VISIBLE to 0),
                    ),
                )
            } else {
                cursorOf(
                    instanceColumns,
                    listOf(
                        instance(1, "Dentist", "2025-02-20T09:00:00Z"),
                        instance(2, "Dentist follow-up", "2025-03-04T09:00:00Z"),
                        instance(3, "Holiday", "2025-03-01T00:00:00Z", calendarId = 4),
                    ),
                )
            }
        }
    }

    private fun source(permissions: PermissionChecker = granted, excluded: Set<Long> = emptySet()) =
        CalendarSource(context.contentResolver, permissions, excludedCalendarIds = { excluded }, clock = clock)

    @Test
    fun `events come back ranked with their fields`() = runTest {
        val events = source().search("dentist", limit = 10)

        assertEquals(listOf(2L, 1L), events.map(CalendarEvent::eventId))
        val upcoming = events.first()
        assertEquals("Dentist follow-up", upcoming.title)
        assertEquals(Instant.parse("2025-03-04T09:00:00Z"), upcoming.begin)
        assertEquals(0xFF336699.toInt(), upcoming.color)
        assertFalse(upcoming.isAllDay)
    }

    @Test
    fun `the query reads only the window around now`() = runTest {
        source().search("dentist", limit = 10)

        val segments = provider.queries.single().uri.pathSegments
        assertEquals(Instant.parse("2025-02-19T12:00:00Z").toEpochMilli().toString(), segments[segments.size - 2])
        assertEquals(Instant.parse("2025-05-27T12:00:00Z").toEpochMilli().toString(), segments.last())
    }

    @Test
    fun `excluded calendars are filtered in the query and after it`() = runTest {
        val events = source(excluded = setOf(4L)).search("holiday", limit = 10)

        assertTrue(events.isEmpty())
        assertTrue(provider.queries.single().selection.orEmpty().contains("NOT IN (4)"))
    }

    @Test
    fun `calendars are listed for the exclusion setting`() = runTest {
        val calendars = source().calendars()

        assertEquals(listOf("Personal", "Holidays"), calendars.map(CalendarInfo::displayName))
        assertEquals("me@example.com", calendars.first().accountName)
        assertFalse(calendars.last().isVisible)
    }

    @Test
    fun `without the permission nothing is read`() = runTest {
        val source = source(permissions = { false })

        assertTrue(source.search("dentist", limit = 10).isEmpty())
        assertTrue(source.calendars().isEmpty())
        assertTrue(provider.queries.isEmpty())
    }
}
