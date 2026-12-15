package com.vijayabaskar.nlauncher.backup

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
        addAll(settings.appOverrides.keys)
    }
    return RestorePreview(
        backup = this,
        appsNotInstalled = referencedAppIds.count { appId -> appId !in installedAppIds },
        widgetsRemovedHere = currentWidgetCount,
    )
}
