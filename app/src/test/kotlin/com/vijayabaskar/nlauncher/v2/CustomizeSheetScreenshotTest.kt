package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.ui.AppCustomizeSheet
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.ResultRenameSheet
import com.vijayabaskar.nlauncher.ui.RowIcons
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

    /** An app that publishes shortcuts, which can be kept out of Search. */
    @Test
    fun customiseShortcutsDark() = capture("item-customise-shortcuts-dark", ThemeMode.Dark, isLoading = false, hasShortcuts = true)

    @Test
    fun renameDark() = V2Screenshot.capture(rule = composeRule, screen = "item-rename-dark") { RenameSheetFixture(ThemeMode.Dark) }

    @Test
    fun renameLight() = V2Screenshot.capture(rule = composeRule, screen = "item-rename-light") { RenameSheetFixture(ThemeMode.Light) }

    private fun capture(screen: String, mode: ThemeMode, isLoading: Boolean, hasShortcuts: Boolean = false) =
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            // The pack is read off the main thread, which waiting for idle does not cover.
            interact = { if (!isLoading) waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("icon 1").fetchSemanticsNodes().isNotEmpty() } },
        ) { CustomizeSheetFixture(mode, isLoading, hasShortcuts) }
}

private const val PACK = "com.example.pack"
private val IconColors = listOf(0xFF34A853, 0xFF1A73E8, 0xFF7E57C2, 0xFFEA4335, 0xFFFBBC04, 0xFF5F6368, 0xFFFF7043).map(Long::toInt)

private fun disc(color: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(24f, 24f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap.asImageBitmap()
}

@Composable
private fun RenameSheetFixture(mode: ThemeMode) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            ResultRenameSheet(
                result = ContactResult(ContactItem(lookupKey = "k", lookupUri = "content://contacts/k", name = "Maya Patel")),
                savedName = "Sis",
                icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                iconStyleKey = 0,
                onSave = {},
                onDismiss = {},
            )
        }
    }
}

@Composable
private fun CustomizeSheetFixture(mode: ThemeMode, isLoading: Boolean, hasShortcuts: Boolean) {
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
                hasShortcuts = hasShortcuts,
                onSave = {},
                onDismiss = {},
            )
        }
    }
}
