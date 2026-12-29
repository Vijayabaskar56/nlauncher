package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.icons.ProfileBadge
import com.vijayabaskar.nlauncher.pinning.PinConfirmContent
import com.vijayabaskar.nlauncher.pinning.PinConfirmSheet
import com.vijayabaskar.nlauncher.pinning.PinKind
import com.vijayabaskar.nlauncher.pinning.PinOffer
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2SheetTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2SheetHandle
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.ProfilesSection
import com.vijayabaskar.nlauncher.ui.settings.ProfilesUi
import com.vijayabaskar.nlauncher.ui.settings.SearchTileSection
import com.vijayabaskar.nlauncher.ui.settings.SettingsScrollPage

// Profiles, pinning and the Search tile, for batch 9's screenshots. Every name here is made up.

private const val ICON_PX = 96

private fun roundIcon(color: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawCircle(ICON_PX / 2f, ICON_PX / 2f, ICON_PX / 2f - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap
}

/** A wide widget preview: a card with two text bars, as a weather or calendar preview looks. */
private fun widgetPreview(): ImageBitmap {
    val bitmap = Bitmap.createBitmap(560, 220, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xFF3D7BD9.toInt()
    canvas.drawRoundRect(RectF(0f, 0f, 560f, 220f), 36f, 36f, paint)
    paint.color = 0xCCFFFFFF.toInt()
    canvas.drawRoundRect(RectF(36f, 48f, 300f, 92f), 22f, 22f, paint)
    paint.color = 0x88FFFFFF.toInt()
    canvas.drawRoundRect(RectF(36f, 120f, 420f, 150f), 15f, 15f, paint)
    return bitmap.asImageBitmap()
}

@Composable
private fun ProfilesPageSurface(mode: ThemeMode, content: @Composable () -> Unit) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            V2GestureBar()
        }
    }
}

/** Settings → Profiles on a phone with a paused work profile and an unlocked private space. */
@Composable
fun ProfilesPageFixture(mode: ThemeMode, privateLocked: Boolean = false) {
    val profiles = listOf(
        LauncherProfile(serial = 0, kind = ProfileKind.Personal, isLocked = false),
        LauncherProfile(serial = 10, kind = ProfileKind.Work, isLocked = true),
        LauncherProfile(serial = 11, kind = ProfileKind.Private, isLocked = privateLocked),
    )
    ProfilesPageSurface(mode) {
        SettingsScrollPage(title = "Profiles", onBack = {}) {
            ProfilesSection(
                profiles = ProfilesUi(profiles = profiles),
                hiddenFromSearch = setOf(ProfileKind.Work.token),
                onShowInSearchChange = { _, _ -> },
            )
        }
    }
}

/** The Search tile row at the foot of Settings → Search. */
@Composable
fun SearchTileRowFixture(mode: ThemeMode) {
    ProfilesPageSurface(mode) {
        SettingsScrollPage(title = "Search", onBack = {}) {
            SearchTileSection()
        }
    }
}

/** The confirm sheet's panel over the Home wallpaper, as it rests once risen. */
@Composable
fun PinSheetFixture(mode: ThemeMode, kind: PinKind) {
    val offer = when (kind) {
        PinKind.Shortcut -> PinOffer(
            kind = PinKind.Shortcut,
            label = "Navigate home",
            appLabel = "Atlas Maps",
            icon = roundIcon(0xFF34A853.toInt()).asImageBitmap(),
        )
        PinKind.Widget -> PinOffer(
            kind = PinKind.Widget,
            label = "Today's forecast",
            appLabel = "Skyline Weather",
            icon = roundIcon(0xFF3D7BD9.toInt()).asImageBitmap(),
            preview = widgetPreview(),
        )
    }
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        val colors = LauncherTheme.colors
        Box(Modifier.fillMaxSize().background(colors.scrimGlass)) {
            V2SheetTheme {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(LauncherTheme.colors.bg, LauncherTheme.shapes.sheet)
                        .padding(bottom = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    V2SheetHandle()
                    PinConfirmContent(offer = offer, onAdd = {}, onCancel = {})
                }
            }
        }
    }
}

/** The production sheet, scrim and panel as `PinRequests` shows them over Home. */
@Composable
fun RealPinSheetFixture(mode: ThemeMode) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        PinConfirmSheet(
            offer = PinOffer(
                kind = PinKind.Shortcut,
                label = "Navigate home",
                appLabel = "Atlas Maps",
                icon = roundIcon(0xFF34A853.toInt()).asImageBitmap(),
            ),
            onAdd = {},
            onDismiss = {},
        )
    }
}

/** Search for "chat" with the same app in the personal and the work profile: two rows, the work one badged. */
@Composable
fun WorkBadgedRowFixture(mode: ThemeMode) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Launcher) {
        val colors = LauncherTheme.colors
        val plate = colors.text.toArgb()
        val glyph = colors.backgroundSecondary.toArgb()
        val user = UserHandle.getUserHandleForUid(0)
        fun app(packageName: String, label: String, serial: Long, kind: ProfileKind) = InstalledApp(
            component = ComponentName(packageName, ".Main"),
            user = user,
            userSerial = serial,
            label = label,
            profile = kind,
        )
        val personalChat = app("com.example.chat", "Team Chat", 0, ProfileKind.Personal)
        val workChat = app("com.example.chat", "Team Chat", 10, ProfileKind.Work)
        val workMail = app("com.example.mail", "Mail", 10, ProfileKind.Work)
        val privateBank = app("com.example.bank", "Bank", 11, ProfileKind.Private)
        val bitmaps = mapOf(
            personalChat.id to roundIcon(0xFF7E57C2.toInt()),
            workChat.id to ProfileBadge.draw(roundIcon(0xFF7E57C2.toInt()), ProfileKind.Work, plate, glyph),
            workMail.id to ProfileBadge.draw(roundIcon(0xFFF4F4F5.toInt()), ProfileKind.Work, plate, glyph),
            privateBank.id to ProfileBadge.draw(roundIcon(0xFF0F9D58.toInt()), ProfileKind.Private, plate, glyph),
        ).mapValues { (_, bitmap) -> bitmap.asImageBitmap() }
        val icons = RowIcons(cached = { result, _ -> bitmaps[result.id] }, lastShown = { null }, load = { _, _ -> null })
        LauncherScreen(
            query = "chat",
            sections = listOf(
                ResultSection(
                    ResultSectionKind.Applications,
                    listOf(AppResult(personalChat), AppResult(workChat), AppResult(workMail), AppResult(privateBank)),
                ),
            ),
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 0.dp,
            focusReady = false,
        )
    }
}
