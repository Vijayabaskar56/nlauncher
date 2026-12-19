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
import com.vijayabaskar.nlauncher.system.accessAskPlan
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
    val askAll = rememberAccessListRequester()
    return remember(askAll) { { access -> askAll(listOf(access)) } }
}

/**
 * Like [rememberAccessRequester], for several accesses from one tap: every one whose dialog can
 * still show goes in one request, and Android shows their dialogs one after another. The settings
 * page opens only when no dialog is left to show (see [accessAskPlan]).
 */
@Composable
internal fun rememberAccessListRequester(): (List<RequiredAccess>) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permissions = remember(context) { Permissions.getInstance(context) }
    // Names joined by commas, so the ask survives the activity being recreated behind the dialog.
    var asking by rememberSaveable { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asking.split(',')
            .mapNotNull { name -> RequiredAccess.entries.firstOrNull { access -> access.name == name } }
            .forEach { access -> permissions.onAsked(access, activity) }
        asking = ""
    }
    LifecycleResumeEffect(permissions) {
        permissions.refresh()
        onPauseOrDispose {}
    }
    return remember(permissions, launcher, activity) {
        { accesses ->
            val plan = accessAskPlan(accesses.associateWith { access -> permissions.askStep(access, activity) })
            permissions.refresh()
            when {
                plan.request.isNotEmpty() -> {
                    asking = plan.request.joinToString(",") { access -> access.name }
                    launcher.launch(plan.request.flatMap(permissions::permissionsFor).distinct().toTypedArray())
                }
                plan.openSettings -> SystemActions(context).openAppDetails()
            }
        }
    }
}
