package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.vijayabaskar.nlauncher.apps.InstalledApp

/**
 * What a long press on a row opens. For now an app goes straight to its customise sheet and other
 * rows have no actions.
 */
@Composable
fun ResultActionPanel(
    result: LauncherResult,
    onCustomize: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(result) {
        if (result is AppResult) onCustomize(result.app)
        onDismiss()
    }
}
