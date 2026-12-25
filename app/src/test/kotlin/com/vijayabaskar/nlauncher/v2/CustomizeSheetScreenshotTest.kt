package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AppCustomizeSheet
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The customise sheet with an icon chosen, in dark and light, and while a pack is read: the two
 * differ only inside the picker. Re-record with
 * `scripts/gate.sh :app:recordRoborazziDebug --tests '*CustomizeSheetScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class CustomizeSheetScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun customiseDark() = capture("item-customise-dark", ThemeMode.Dark, isLoading = false)

    @Test
    fun customiseLight() = capture("item-customise-light", ThemeMode.Light, isLoading = false)

    @Test
    fun customiseLoadingDark() = capture("item-customise-loading-dark", ThemeMode.Dark, isLoading = true)

    private fun capture(screen: String, mode: ThemeMode, isLoading: Boolean) =
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            interact = { if (!isLoading) waitForIcons() },
        ) { CustomizeSheetFixture(mode, isLoading) }

    /** The picker filters its icons on a background thread, which `waitForIdle` does not wait for. */
    private fun ComposeContentTestRule.waitForIcons() {
        val loading = ApplicationProvider.getApplicationContext<Context>().getString(R.string.customize_loading_icons)
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(loading).fetchSemanticsNodes().isEmpty() }
    }
}

private const val PACK = "com.example.pack"
private val IconColors = listOf(0xFF34A853, 0xFF1A73E8, 0xFF7E57C2, 0xFFEA4335, 0xFFFBBC04, 0xFF5F6368, 0xFFFF7043).map(Long::toInt)

private fun disc(color: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(24f, 24f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap.asImageBitmap()
}

@Composable
private fun CustomizeSheetFixture(mode: ThemeMode, isLoading: Boolean) {
    val discs = IconColors.map(::disc)
    val packIcons = List(40) { index -> IconRef(PACK, "icon_$index") }
    val iconOf: (IconRef) -> ImageBitmap = { icon -> discs[packIcons.indexOf(icon).mod(discs.size)] }
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            AppCustomizeSheet(
                app = InstalledApp(
                    component = ComponentName("com.example.maps", ".MainActivity"),
                    user = UserHandle.getUserHandleForUid(0),
                    userSerial = 0L,
                    label = "Maps",
                ),
                override = AppOverride(label = "Maps", icon = packIcons[9]),
                iconPacks = listOf(IconPack(PACK, "Line icons"), IconPack("com.example.other", "Round icons")),
                preferredPack = null,
                loadAppIcon = { _, _ -> discs.first() },
                cachedAppIcon = { _, _ -> discs.first() },
                packIcons = { if (isLoading) awaitCancellation() else packIcons },
                loadPackIcon = { icon, _ -> iconOf(icon) },
                cachedPackIcon = { icon, _ -> iconOf(icon) },
                onSave = {},
                onDismiss = {},
            )
        }
    }
}
