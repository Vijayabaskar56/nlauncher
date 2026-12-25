package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.PaletteColors
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupPreviewTest {
    private val colors = PaletteColors(
        0xFF101010.toInt(),
        0xFF202020.toInt(),
        0xFF303030.toInt(),
        0xFF404040.toInt(),
        0xFF505050.toInt(),
        0xFF606060.toInt(),
        0xFF707070.toInt(),
        0xFF808080.toInt(),
        0xFF909090.toInt(),
        0xFFA0A0A0.toInt(),
        0xFFB0B0B0.toInt(),
        0xFFC0C0C0.toInt(),
    )

    private fun backupOf(settings: LauncherSettings): Backup = when (
        val read = BackupFile.decode(BackupFile.encode(settings, 0L, ""))
    ) {
        is BackupRead.Read -> read.backup
        is BackupRead.Refused -> throw AssertionError("Expected a backup, was refused as ${read.reason}")
    }

    @Test
    fun countsMatchEveryGroup() {
        val settings = LauncherSettings(
            theme = ThemeSettings(
                customPalettes = listOf("custom:one", "custom:two", "custom:three").map { id ->
                    CustomPalette(id = id, name = id, isDark = true, colors = colors)
                },
            ),
            appOverrides = mapOf("app/override" to AppOverride(label = "Mine")),
            favoriteApps = listOf("app/a", "app/b"),
            hiddenApps = setOf("app/c"),
            appTags = mapOf("app/a" to listOf("work"), "app/d" to listOf("chat")),
            home = HomeSettings(
                showClock = false,
                widgets = listOf(
                    PlacedWidget(appWidgetId = 1, provider = "p/.A"),
                    PlacedWidget(appWidgetId = 2, provider = "p/.B"),
                ),
                gestures = mapOf(HomeGesture.PullDown to GestureAction.QuickSettings),
            ),
        )

        val backup = backupOf(settings)

        assertEquals(
            BackupCounts(
                favorites = 2,
                hiddenItems = 1,
                taggedItems = 2,
                appOverrides = 1,
                customPalettes = 3,
                widgets = 2,
                changedGestures = 1,
                homeTiles = 2,
            ),
            backup.counts,
        )
    }

    @Test
    fun appsNotInstalledCountsDistinctIdsAcrossTheFourGroups() {
        val settings = LauncherSettings(
            favoriteApps = listOf("a", "b", "c"),
            hiddenApps = setOf("b", "d"),
            appTags = mapOf("a" to listOf("work"), "e" to listOf("work")),
            appOverrides = mapOf("f" to AppOverride(label = "F"), "missing" to AppOverride(label = "M")),
        )
        val backup = backupOf(settings)

        val preview = backup.previewAgainst(setOf("a", "b", "installed-other"), currentWidgetCount = 3)

        assertEquals(5, preview.appsNotInstalled)
        assertEquals(backup, preview.backup)
    }

    @Test
    fun widgetsRemovedHerePassesThrough() {
        val backup = backupOf(LauncherSettings())

        assertEquals(0, backup.previewAgainst(setOf("a"), currentWidgetCount = 0).widgetsRemovedHere)
        assertEquals(4, backup.previewAgainst(setOf("a"), currentWidgetCount = 4).widgetsRemovedHere)
    }

    @Test
    fun `apps referenced only by home tiles and folder members count as not installed`() {
        val settings = LauncherSettings(
            home = HomeSettings(
                showClock = false,
                showMedia = false,
                tiles = listOf(
                    HomeTile(kind = TileKind.App, page = 0, x = 0, y = 0, appId = "app/tile"),
                    HomeTile(
                        kind = TileKind.Folder,
                        page = 0,
                        x = 1,
                        y = 0,
                        folder = HomeFolder(id = "f", appIds = listOf("app/one", "app/two")),
                    ),
                ),
            ),
        )
        val backup = backupOf(settings)

        val preview = backup.previewAgainst(setOf("app/tile", "app/one"), currentWidgetCount = 0)

        assertEquals(1, preview.appsNotInstalled)
    }
}
