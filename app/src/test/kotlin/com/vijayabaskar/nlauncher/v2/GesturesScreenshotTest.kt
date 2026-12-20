package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.GestureAppChoices
import com.vijayabaskar.nlauncher.ui.settings.GesturesSection
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings → Gestures with several slots set, the action picker (also as an Android 8 phone sees
 * it) and the app chooser, in each theme. Opt-in:
 * `./gradlew :app:recordRoborazziDebug --tests '*GesturesScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class GesturesScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "Gestures screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private val suffix = theme.name.lowercase()
    private val user = Process.myUserHandle()
    private val apps = listOf("Calculator", "Camera", "Chrome", "Clock", "Contacts", "Files").map { label ->
        InstalledApp(ComponentName("com.example.${label.lowercase()}", ".Main"), user, 0L, label)
    }
    private val shortcuts = listOf(
        AppShortcut("com.example.chrome", "incognito", user, 0L, "New incognito tab", null),
        AppShortcut("com.example.camera", "selfie", user, 0L, "Take a selfie", null),
    )
    private val choices = GestureAppChoices(
        apps = apps,
        shortcuts = shortcuts,
        loadAppIcon = { _, _ -> null },
        cachedAppIcon = { _, _ -> null },
        loadShortcutIcon = { _, _ -> null },
        cachedShortcutIcon = { _, _ -> null },
    )
    private val home = HomeSettings(
        gestures = mapOf(
            HomeGesture.DoubleTap to GestureAction.LaunchResult,
            HomeGesture.SwipeFromLeftEdge to GestureAction.LockScreen,
            HomeGesture.TwoFingerSwipeDown to GestureAction.QuickSettings,
            HomeGesture.PinchIn to GestureAction.WidgetPicker,
        ),
        gestureTargets = mapOf(HomeGesture.DoubleTap to ResultKey(ResultKind.App, apps[2].id).serialized),
    )

    @Composable
    private fun Page(sdkInt: Int = 35) {
        NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
            Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
                V2StatusBar()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    SettingsSectionPage(title = "Gestures", onBack = {}) {
                        GesturesSection(
                            home = home,
                            onHomeChange = {},
                            showTitle = false,
                            appChoices = choices,
                            sdkInt = sdkInt,
                            accessGranted = false,
                        )
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h1460dp-mdpi")
    fun page() {
        composeRule.setContent { Page() }
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile("gestures-page-$suffix").path)
    }

    @Test
    fun actionPicker() {
        composeRule.setContent { Page() }
        composeRule.onNode(hasText("Double tap")).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile("gestures-picker-$suffix").path)
    }

    @Test
    fun actionPickerOnAndroid8() {
        composeRule.setContent { Page(sdkInt = 26) }
        composeRule.onNode(hasText("Swipe up")).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile("gestures-picker-android8-$suffix").path)
    }

    @Test
    fun appChooser() {
        composeRule.setContent { Page() }
        composeRule.onNode(hasText("Double tap")).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Open an app or shortcut")).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile("gestures-app-chooser-$suffix").path)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun parameters(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}
