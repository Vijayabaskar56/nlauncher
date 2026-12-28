package com.vijayabaskar.nlauncher.icons

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.theme.LauncherColors
import kotlinx.coroutines.flow.Flow

/** An installed icon pack. */
data class IconPack(
    val packageName: String,
    val label: String,
)

/**
 * How icons are drawn right now. Two equal styles must produce the same bitmap, so a screen can
 * use the style as the key that reloads its icons.
 */
data class IconStyle(
    val settings: IconSettings = IconSettings(),
    /** Plate colour of a themed icon, as ARGB. */
    val themedBackgroundArgb: Int = DEFAULT_THEMED_BACKGROUND_ARGB,
    /** Glyph colour of a themed icon, as ARGB. */
    val themedForegroundArgb: Int = DEFAULT_THEMED_FOREGROUND_ARGB,
) {
    companion object {
        const val DEFAULT_THEMED_BACKGROUND_ARGB = 0xFF27272A.toInt()
        const val DEFAULT_THEMED_FOREGROUND_ARGB = 0xFFF4F4F5.toInt()
    }
}

/**
 * The style for icons under [colors]. A themed icon's plate has to stand out from what it lies on:
 * the tile colour over the wallpaper or a page, and a shade more [onCard], where the card already
 * has the tile colour. Other icons bring their own background, so both grounds share one bitmap.
 */
fun iconStyleFor(settings: IconSettings, colors: LauncherColors, onCard: Boolean): IconStyle = IconStyle(
    settings = settings,
    themedBackgroundArgb = (if (onCard && settings.themedIcons) colors.tile2 else colors.tile).toArgb(),
    themedForegroundArgb = colors.text.toArgb(),
)

interface IconSource {
    /** Installed icon packs, sorted by label. Emits again when a pack is installed or removed. */
    val iconPacks: Flow<List<IconPack>>

    /**
     * The icon for [app] at [sizePx] square. The first of these that exists wins: [override], the
     * app's entry in the chosen icon pack, the app's own icon. Null when the app has no icon at
     * all, for example because it was uninstalled a moment ago.
     */
    suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef? = null): ImageBitmap?

    /**
     * The icon [loadIcon] would return, if it is already in memory. Cheap enough to call while
     * composing, so a row that scrolls in can draw its icon in its first frame.
     */
    fun cachedIcon(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef? = null): ImageBitmap?

    /** Every drawable [packPackage] offers, for the icon picker. Empty when the pack is gone. */
    suspend fun packIcons(packPackage: String): List<IconRef>

    /** One drawable from a pack, drawn as the pack ships it. Null when it no longer exists. */
    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap?

    /** The icon [loadPackIcon] would return, if it is already in memory. */
    fun cachedPackIcon(icon: IconRef, sizePx: Int): ImageBitmap?
}
