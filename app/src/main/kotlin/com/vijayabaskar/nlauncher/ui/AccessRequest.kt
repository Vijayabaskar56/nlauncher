package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.system.AccessAskStep
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.system.SystemActions

/**
 * Returns what a tap on "Allow" runs: the system dialog for an access, or this app's settings page
 * once the system has stopped showing that dialog. The shared [Permissions] state updates when it
 * closes, so every screen that reads it moves on. Also looks again each time the screen resumes,
 * since the user can grant or take back a permission in system settings.
 */
@Composable
internal fun rememberAccessRequester(): (RequiredAccess) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permissions = remember(context) { Permissions.getInstance(context) }
    var asking by rememberSaveable { mutableStateOf<RequiredAccess?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asking?.let { access -> permissions.onAsked(access, activity) }
        asking = null
    }
    LifecycleResumeEffect(permissions) {
        permissions.refresh()
        onPauseOrDispose {}
    }
    return remember(permissions, launcher, activity) {
        { access ->
            when (permissions.askStep(access, activity)) {
                AccessAskStep.Refresh -> permissions.refresh()
                AccessAskStep.Request -> {
                    asking = access
                    launcher.launch(permissions.permissionsFor(access).toTypedArray())
                }
                AccessAskStep.OpenSettings -> SystemActions(context).openAppDetails()
            }
        }
    }
}
