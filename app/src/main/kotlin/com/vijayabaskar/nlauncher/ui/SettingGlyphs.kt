package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory

/**
 * One line glyph per [SettingCategory], drawn in the palette's stroke like [LauncherGlyphs], so a
 * setting's row shows what kind of page it opens without loading the Settings app's icons.
 */
internal object SettingGlyphs {
    /** A globe: the internet and the networks that reach it. */
    val Network: ImageVector = glyph("setting_network") {
        moveTo(12f, 4f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, 16f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(4f, 12f)
        lineTo(20f, 12f)
        moveTo(12f, 4f)
        arcToRelative(3.5f, 8f, 0f, false, false, 0f, 16f)
        arcToRelative(3.5f, 8f, 0f, false, false, 0f, -16f)
    }

    /** The Bluetooth rune: nearby devices and short-range links. */
    val Connections: ImageVector = glyph("setting_connections") {
        moveTo(7f, 7.5f)
        lineTo(16.5f, 16f)
        lineTo(12f, 20f)
        lineTo(12f, 4f)
        lineTo(16.5f, 8f)
        lineTo(7f, 16.5f)
    }

    /** A sun, as on a brightness slider. */
    val Display: ImageVector = glyph("setting_display") {
        moveTo(12f, 8.5f)
        arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f)
        arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f)
        moveTo(12f, 3.5f)
        lineTo(12f, 5.5f)
        moveTo(12f, 18.5f)
        lineTo(12f, 20.5f)
        moveTo(3.5f, 12f)
        lineTo(5.5f, 12f)
        moveTo(18.5f, 12f)
        lineTo(20.5f, 12f)
        moveTo(16.6f, 7.4f)
        lineTo(18f, 6f)
        moveTo(6f, 18f)
        lineTo(7.4f, 16.6f)
        moveTo(6f, 6f)
        lineTo(7.4f, 7.4f)
        moveTo(16.6f, 16.6f)
        lineTo(18f, 18f)
    }

    /** A speaker with two sound waves. */
    val Sound: ImageVector = glyph("setting_sound") {
        moveTo(4f, 9.5f)
        lineTo(7.5f, 9.5f)
        lineTo(12f, 5.5f)
        lineTo(12f, 18.5f)
        lineTo(7.5f, 14.5f)
        lineTo(4f, 14.5f)
        close()
        moveTo(15.5f, 9f)
        arcToRelative(4f, 4f, 0f, false, true, 0f, 6f)
        moveTo(18f, 6.5f)
        arcToRelative(7.5f, 7.5f, 0f, false, true, 0f, 11f)
    }

    /** A battery on its side, part charged. */
    val Battery: ImageVector = glyph("setting_battery") {
        roundedRect(left = 3f, top = 7.5f, width = 16f, height = 9f, radius = 2f)
        moveTo(21.5f, 10.5f)
        lineTo(21.5f, 13.5f)
        moveTo(6.5f, 12f)
        lineTo(11f, 12f)
    }

    /** A disk stack, the usual sign for stored data. */
    val Storage: ImageVector = glyph("setting_storage") {
        moveTo(5f, 6f)
        arcToRelative(7f, 2.5f, 0f, true, true, 14f, 0f)
        arcToRelative(7f, 2.5f, 0f, true, true, -14f, 0f)
        moveTo(5f, 6f)
        lineTo(5f, 18f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
        lineTo(19f, 6f)
        moveTo(5f, 12f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
    }

    /** Four tiles, like an app grid. */
    val Apps: ImageVector = glyph("setting_apps") {
        roundedRect(left = 4f, top = 4f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 14f, top = 4f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 4f, top = 14f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 14f, top = 14f, width = 6f, height = 6f, radius = 1.5f)
    }

    /** A shield with a tick: security, privacy, location and accounts. */
    val Privacy: ImageVector = glyph("setting_privacy") {
        moveTo(12f, 3.5f)
        lineTo(19f, 6.5f)
        lineTo(19f, 11.5f)
        curveTo(19f, 16f, 16f, 19f, 12f, 20.5f)
        curveTo(8f, 19f, 5f, 16f, 5f, 11.5f)
        lineTo(5f, 6.5f)
        close()
        moveTo(9f, 12f)
        lineTo(11.2f, 14.2f)
        lineTo(15f, 10.2f)
    }

    /** A phone: pages about the device itself, its language, input and time. */
    val System: ImageVector = glyph("setting_system") {
        roundedRect(left = 7f, top = 3f, width = 10f, height = 18f, radius = 2f)
        moveTo(11f, 17.5f)
        lineTo(13f, 17.5f)
    }

    /** A prompt in a window: this launcher, which is typed into. */
    val Launcher: ImageVector = glyph("setting_launcher") {
        roundedRect(left = 3f, top = 5f, width = 18f, height = 14f, radius = 2.5f)
        moveTo(7f, 10f)
        lineTo(9.5f, 12f)
        lineTo(7f, 14f)
        moveTo(12f, 14f)
        lineTo(16f, 14f)
    }

    fun forCategory(category: SettingCategory): ImageVector = when (category) {
        SettingCategory.Network -> Network
        SettingCategory.Connections -> Connections
        SettingCategory.Display -> Display
        SettingCategory.Sound -> Sound
        SettingCategory.Battery -> Battery
        SettingCategory.Storage -> Storage
        SettingCategory.Apps -> Apps
        SettingCategory.Privacy -> Privacy
        SettingCategory.System -> System
        SettingCategory.Launcher -> Launcher
    }
}

/** A closed rectangle with rounded corners, drawn clockwise from the top-left corner's end. */
private fun PathBuilder.roundedRect(left: Float, top: Float, width: Float, height: Float, radius: Float) {
    val straightWidth = width - 2 * radius
    val straightHeight = height - 2 * radius
    moveTo(left + radius, top)
    horizontalLineToRelative(straightWidth)
    arcToRelative(radius, radius, 0f, false, true, radius, radius)
    verticalLineToRelative(straightHeight)
    arcToRelative(radius, radius, 0f, false, true, -radius, radius)
    horizontalLineToRelative(-straightWidth)
    arcToRelative(radius, radius, 0f, false, true, -radius, -radius)
    verticalLineToRelative(-straightHeight)
    arcToRelative(radius, radius, 0f, false, true, radius, -radius)
    close()
}
