package com.vijayabaskar.nlauncher.apps

import android.app.Activity
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LaunchOriginTest {
    /** A view that starts 30 px in and 40 px down in its window. */
    private fun view(): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val root = FrameLayout(activity)
        val view = View(activity)
        root.addView(view)
        activity.setContentView(root)
        view.layout(30, 40, 230, 340)
        return view
    }

    @Test
    fun theAppOpensFromTheIconsPlaceOnTheScreen() {
        val view = view()
        val inWindow = IntArray(2).also(view::getLocationInWindow)
        val onScreen = IntArray(2).also(view::getLocationOnScreen)
        val icon = Rect(100, 200, 160, 260)
        val origin = launchOrigin(view, icon, animationsDisabled = false)
        val expected = Rect(icon).apply { offset(onScreen[0] - inWindow[0], onScreen[1] - inWindow[1]) }
        assertEquals(expected, origin.bounds)
        assertNotNull("the window grows out of the icon", origin.options)
        assertEquals("the window's own icon is left alone", Rect(100, 200, 160, 260), icon)
    }

    @Test
    fun withAnimationsOffNoneIsAskedFor() {
        val origin = launchOrigin(view(), Rect(100, 200, 160, 260), animationsDisabled = true)
        assertNull(origin.options)
        assertEquals("the app still learns where it came from", 60, origin.bounds.width())
    }
}
