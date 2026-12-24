package com.vijayabaskar.nlauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.os.Parcel
import android.os.Process
import androidx.activity.ComponentActivity
import com.vijayabaskar.nlauncher.settings.HomeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** An add that ends with nothing on Home says so once, so the caller stops waiting for the widget. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetAdderTest {
    private lateinit var activity: ComponentActivity
    private lateinit var adder: WidgetAdder
    private var home = HomeSettings(showClock = false, widgets = emptyList(), tiles = emptyList())
    private var isHomeRead = true
    private val refused = mutableListOf<String>()

    private val widget = AvailableWidget(
        option = WidgetOption(
            provider = "com.example.widget/.Clock",
            packageName = "com.example.widget",
            userSerial = 0L,
            label = "Clock",
            appLabel = "Example",
            minWidthDp = 100,
            minHeightDp = 100,
        ),
        info = providerInfo(),
    )

    /**
     * A provider record that knows its profile. Only the system can fill that in, so this one arrives as
     * the system's do, through a parcel. In Android 15 four values follow the provider's own activity.
     */
    private fun providerInfo(): AppWidgetProviderInfo {
        val bare = Parcel.obtain()
        AppWidgetProviderInfo().apply { provider = ComponentName("com.example.widget", ".Clock") }.writeToParcel(bare, 0)
        val afterActivity = bare.dataSize() - 4 * Int.SIZE_BYTES
        val activityInfo = ActivityInfo().apply { applicationInfo = ApplicationInfo().apply { uid = Process.myUid() } }
        val filled = Parcel.obtain()
        filled.appendFrom(bare, 0, afterActivity - Int.SIZE_BYTES)
        filled.writeTypedObject(activityInfo, 0)
        filled.appendFrom(bare, afterActivity, 4 * Int.SIZE_BYTES)
        filled.setDataPosition(0)
        return AppWidgetProviderInfo.CREATOR.createFromParcel(filled)
    }

    @Before
    fun openHome() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        activity = controller.get()
        val placement = WidgetPlacement(
            currentHome = { home.takeIf { isHomeRead } },
            updateHome = { transform -> home = transform(home) },
        )
        adder = WidgetAdder(activity, WidgetHost(activity), placement)
        controller.start().resume()
    }

    private fun add(name: String) = adder.add(widget, onRefused = { refused += name })

    private fun answerPrompt(result: Int) {
        val prompt = shadowOf(activity).nextStartedActivityForResult
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, prompt.intent.action)
        // What the system's prompt does before it says yes.
        if (result == Activity.RESULT_OK) {
            val id = prompt.intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
            shadowOf(AppWidgetManager.getInstance(activity)).addBoundWidget(id, widget.info)
        }
        shadowOf(activity).receiveResult(prompt.intent, result, null)
    }

    @Test
    fun backingOutOfThePermissionPromptIsRefusedOnce() {
        add("first")
        assertEquals("still being asked", emptyList<String>(), refused)
        answerPrompt(Activity.RESULT_CANCELED)
        assertEquals(listOf("first"), refused)
        assertTrue(home.widgets.isEmpty())
        assertTrue("the id is free again", adder.pendingIds.isEmpty())
        adder.cancelPending()
        assertEquals("nothing left to refuse", listOf("first"), refused)
    }

    @Test
    fun aPlacedWidgetIsNotRefused() {
        add("first")
        answerPrompt(Activity.RESULT_OK)
        assertEquals(1, home.widgets.size)
        assertEquals(emptyList<String>(), refused)
    }

    @Test
    fun aSecondAddRefusesOnlyTheOneItReplaces() {
        add("first")
        add("second")
        assertEquals(listOf("first"), refused)
    }

    @Test
    fun aHomeThatCannotTakeItRefuses() {
        isHomeRead = false
        add("first")
        answerPrompt(Activity.RESULT_OK)
        assertEquals(listOf("first"), refused)
    }
}
