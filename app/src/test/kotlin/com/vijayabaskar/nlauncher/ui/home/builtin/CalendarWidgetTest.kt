package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.calendar.AgendaDay
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Calendar widget: when it reads again, what a tap opens, and that a new state shows at once. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class CalendarWidgetTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 20)
    private val format = AgendaFormat(zone, Locale.UK, is24Hour = true, now = today.atTime(9, 20).atZone(zone).toInstant())
    private var dayOpens = 0
    private val opened = mutableListOf<CalendarEvent>()

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun event(id: Long, title: String, time: LocalTime?): CalendarEvent {
        val begin = if (time == null) today.atStartOfDay(ZoneOffset.UTC).toInstant() else today.atTime(time).atZone(zone).toInstant()
        return CalendarEvent(id, 1, title, null, null, begin, begin.plusSeconds(3_600), isAllDay = time == null, color = null)
    }

    private fun ready(vararg events: CalendarEvent) =
        CalendarWidgetState.Ready(if (events.isEmpty()) emptyList() else listOf(AgendaDay(today, events.toList())))

    private fun setWidget(start: CalendarWidgetState): MutableState<CalendarWidgetState> {
        val state = mutableStateOf(start)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                Box(Modifier.size(364.dp, 220.dp)) {
                    CalendarWidgetContent(state.value, format, onAllow = {}, onOpen = { opened += it }, onOpenDay = { dayOpens++ })
                }
            }
        }
        rule.waitForIdle()
        return state
    }

    private fun change(write: () -> Unit) {
        rule.runOnUiThread(write)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    // When it reads again

    private fun delayAt(time: LocalDateTime) = agendaRefreshDelayMs(time.atZone(zone).toInstant(), zone)

    @Test
    fun itReadsEveryFiveMinutesAndAtMidnight() {
        assertEquals(300_000L, delayAt(today.atTime(9, 20)))
        assertEquals(120_000L, delayAt(today.atTime(23, 58)))
    }

    @Test
    fun atAndJustBeforeMidnightItNeverSpins() {
        assertEquals(300_000L, delayAt(today.atStartOfDay()))
        assertEquals(1_000L, delayAt(today.atTime(23, 59, 59, 999_900_000)))
    }

    @Test
    fun aDayThatStartsLateForDaylightSavingEndsWhereTheNextBegins() {
        // Sao Paulo's clocks went from 23:59 to 01:00 as 4 November 2018 began.
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val now = LocalDateTime.of(2018, 11, 3, 23, 59).atZone(saoPaulo).toInstant()
        assertEquals(60_000L, agendaRefreshDelayMs(now, saoPaulo))
    }

    // Taps

    @Test
    fun theDateOpensTheDayAndAnEventOpensItself() {
        setWidget(ready(event(1, "Lunch", LocalTime.of(13, 30))))
        rule.onNodeWithText("SUNDAY").performClick()
        assertEquals(1, dayOpens)
        rule.onNodeWithContentDescription("Lunch, Today 13:30").performClick()
        assertEquals(1, dayOpens)
        assertEquals(listOf("Lunch"), opened.map(CalendarEvent::title))
    }

    @Test
    fun anEmptyWeekOpensTheDayFromAnywhere() {
        setWidget(ready())
        rule.onNodeWithText("Nothing in the next week").performClick()
        assertEquals(1, dayOpens)
    }

    @Test
    fun tappingThePlateCyclesToBigDateWhileTheDateAndEventsStillOpen() {
        val face = mutableStateOf(WidgetFace.CalendarAgenda)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark)) {
                Box(Modifier.size(364.dp, 220.dp)) {
                    CalendarWidgetContent(
                        state = ready(event(1, "Lunch", LocalTime.of(13, 30))),
                        format = format,
                        onAllow = {},
                        onOpen = { opened += it },
                        onOpenDay = { dayOpens++ },
                        face = face.value,
                        onCycleFace = {
                            face.value = if (face.value == WidgetFace.CalendarAgenda) WidgetFace.CalendarDate else WidgetFace.CalendarAgenda
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("SUNDAY").performClick()
        assertEquals(1, dayOpens)
        assertEquals(WidgetFace.CalendarAgenda, face.value)
        rule.onNodeWithContentDescription("Lunch, Today 13:30").performClick()
        assertEquals(listOf("Lunch"), opened.map(CalendarEvent::title))
        assertEquals(WidgetFace.CalendarAgenda, face.value)

        rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(350f, 210f)) }
        rule.waitForIdle()
        assertEquals(WidgetFace.CalendarDate, face.value)
        rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(180f, 110f)) }
        rule.waitForIdle()
        assertEquals(WidgetFace.CalendarAgenda, face.value)
    }

    @Test
    fun titlesLineUpBesideAnAllDayEvent() {
        setWidget(ready(event(1, "Birthday", null), event(2, "Lunch", LocalTime.of(13, 30))))
        val allDay = rule.onNodeWithText("Birthday", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        val timed = rule.onNodeWithText("Lunch", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(allDay.value, timed.value, 0.5f)
    }

    // State change

    @Test
    fun theAgendaTheMessageAndNewEventsAreEachThereInOneFrame() {
        val state = setWidget(CalendarWidgetState.NoAccess)
        rule.mainClock.autoAdvance = false
        change { state.value = ready(event(1, "Lunch", LocalTime.of(13, 30))) }
        rule.onNodeWithText("See your events").assertDoesNotExist()
        assertTrue(rule.onNodeWithContentDescription("Lunch, Today 13:30").getUnclippedBoundsInRoot().bottom <= 220.dp)

        change { state.value = ready(event(2, "Dinner", LocalTime.of(20, 0))) }
        rule.onAllNodesWithContentDescription("Lunch, Today 13:30").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Dinner, Today 20:00").assertCountEquals(1)

        change { state.value = CalendarWidgetState.NoAccess }
        rule.onNodeWithText("See your events").assertExists()
        rule.onAllNodesWithContentDescription("Dinner, Today 20:00").assertCountEquals(0)
    }
}
