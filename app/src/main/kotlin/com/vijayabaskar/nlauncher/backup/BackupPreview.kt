package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.TileKind

data class RestorePreview(
    val backup: Backup,
    val appsNotInstalled: Int,
    val widgetsRemovedHere: Int,
)

/** What restoring this backup would change here, against the installed apps and current widgets. */
fun Backup.previewAgainst(installedAppIds: Set<String>, currentWidgetCount: Int): RestorePreview {
    val referencedAppIds = buildSet {
        addAll(settings.favoriteApps)
        addAll(settings.hiddenApps)
        addAll(settings.appTags.keys)
        (settings.favoriteResults + settings.resultTags.keys).forEach { key ->
            ResultKey.parse(key)?.takeIf { parsed -> parsed.kind == ResultKind.App }?.let { parsed -> add(parsed.value) }
        }
        addAll(settings.appOverrides.keys)
        settings.home.tiles.orEmpty().forEach { tile ->
            when (tile.kind) {
                TileKind.App -> tile.appId?.takeIf { appId -> appId.isNotBlank() }?.let(::add)
                TileKind.Folder -> tile.folder?.appIds?.filter { appId -> appId.isNotBlank() }?.let(::addAll)
            }
        }
    }
    return RestorePreview(
        backup = this,
        appsNotInstalled = referencedAppIds.count { appId -> appId !in installedAppIds },
        widgetsRemovedHere = currentWidgetCount,
    )
}
