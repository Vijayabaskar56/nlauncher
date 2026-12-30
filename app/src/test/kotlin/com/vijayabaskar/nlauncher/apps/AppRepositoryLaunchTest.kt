package com.vijayabaskar.nlauncher.apps

import android.app.Activity
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLauncherApps

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [RecordingLauncherAppsShadow::class])
class AppRepositoryLaunchTest {
    @Before
    fun clear() {
        RecordingLauncherAppsShadow.last = null
        RecordingLauncherAppsShadow.lastShortcut = null
    }

    @Test
    fun anAppOpenedFromAnIconTellsTheSystemItsBoundsAndOpeningOptions() {
        val context = Robolectric.buildActivity(Activity::class.java).setup().get().applicationContext
        val origin = origin(view())
        val app = InstalledApp(
            component = ComponentName("com.example.mail", "com.example.mail.Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = "Mail",
        )

        val launched = AppRepository(context).launch(app, origin)

        assertTrue(launched)
        val call = RecordingLauncherAppsShadow.last!!
        assertEquals(app.component, call.component)
        assertEquals(app.user, call.user)
        assertEquals(origin.bounds, call.sourceBounds)
        assertNotNull("a non-null options bundle grows the window out of the icon", call.options)
    }

    @Test
    fun aShortcutOpenedFromItsPinnedTileGetsTheSameOpeningOptions() {
        val context = Robolectric.buildActivity(Activity::class.java).setup().get().applicationContext
        val origin = origin(view())
        val user = UserHandle.getUserHandleForUid(0)
        val shortcut = AppShortcut(
            packageName = "com.example.chat",
            shortcutId = "new-chat",
            user = user,
            userSerial = 0L,
            label = "New chat",
            activity = ComponentName("com.example.chat", "com.example.chat.Main"),
        )

        val launched = ShortcutRepository(context).launch(shortcut, origin)

        assertTrue(launched)
        val call = RecordingLauncherAppsShadow.lastShortcut!!
        assertEquals(shortcut.packageName, call.packageName)
        assertEquals(shortcut.shortcutId, call.shortcutId)
        assertEquals(user, call.user)
        assertEquals(origin.bounds, call.sourceBounds)
        assertNotNull(call.options)
    }

    private fun view(): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val root = FrameLayout(activity)
        val view = View(activity)
        root.addView(view)
        activity.setContentView(root)
        view.layout(30, 40, 230, 340)
        return view
    }

    private fun origin(view: View) = launchOrigin(view, Rect(100, 200, 160, 260), animationsDisabled = false)
}

class LaunchCall(
    val component: ComponentName,
    val user: UserHandle,
    val sourceBounds: Rect?,
    val options: Bundle?,
)

class ShortcutLaunchCall(
    val packageName: String,
    val shortcutId: String,
    val sourceBounds: Rect?,
    val options: Bundle?,
    val user: UserHandle,
)

@Implements(LauncherApps::class)
class RecordingLauncherAppsShadow : ShadowLauncherApps() {
    companion object {
        var last: LaunchCall? = null
        var lastShortcut: ShortcutLaunchCall? = null
    }

    @Implementation
    fun startMainActivity(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) {
        last = LaunchCall(component, user, sourceBounds, opts)
    }

    @Implementation
    override fun startShortcut(packageName: String, shortcutId: String, sourceBounds: Rect?, options: Bundle?, user: UserHandle) {
        lastShortcut = ShortcutLaunchCall(packageName, shortcutId, sourceBounds, options, user)
    }
}
