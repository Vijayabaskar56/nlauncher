package com.vijayabaskar.nlauncher.backup

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import com.vijayabaskar.nlauncher.widgets.WidgetAdder
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import com.vijayabaskar.nlauncher.widgets.applyingReconciliation
import java.time.LocalDateTime

/**
 * Connects the backup section to the system pickers and applies a confirmed restore. Built in
 * LauncherActivity.onCreate so both pickers are registered before the activity starts; the view
 * model it owns keeps the IO work alive across rotation.
 */
class BackupController(
    private val activity: ComponentActivity,
    private val launcherViewModel: LauncherViewModel,
    private val widgetHost: WidgetHost,
    private val widgetAdder: WidgetAdder,
) {
    private val viewModel: BackupViewModel = ViewModelProvider(activity)[BackupViewModel::class.java]
    private val settingsRepository = DataStoreSettingsRepository.getInstance(activity.applicationContext)

    private val saveLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        if (uri != null) saveTo(uri)
    }

    private val restoreLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readFrom(uri)
    }

    /** Read inside composition: the view model's state drives the dialog, snackbar and busy state. */
    fun ui(): BackupUi = BackupUi(
        pending = viewModel.pending,
        message = viewModel.message,
        isBusy = viewModel.isBusy,
        onSave = ::requestSave,
        onRestore = ::requestRestore,
        onConfirmRestore = ::applyRestore,
        onCancelRestore = viewModel::cancelPending,
        onMessageShown = viewModel::messageShown,
    )

    fun cancelPending() = viewModel.cancelPending()

    private fun requestSave() {
        saveLauncher.launch(backupFileName(LocalDateTime.now()))
    }

    private fun requestRestore() {
        restoreLauncher.launch(arrayOf("*/*"))
    }

    private fun saveTo(uri: Uri) {
        viewModel.save(uri) { launcherViewModel.settings.filterNotNull().first() }
    }

    private fun readFrom(uri: Uri) {
        val installedAppIds = launcherViewModel.allApps.value.mapTo(HashSet()) { app -> app.id }
        val currentWidgetCount = launcherViewModel.settings.value?.home?.widgets?.size ?: 0
        viewModel.read(uri, installedAppIds, currentWidgetCount)
    }

    private fun applyRestore() {
        val preview = viewModel.takePending() ?: return
        viewModel.restore(preview) { imported ->
            // Hold the widget lock across both reconcile and the settings write, so a rotation
            // cannot reconcile or write a different list in between.
            widgetHost.withReconcileLock {
                val outcome = widgetHost.reconcileLocked(imported.home.widgets, widgetAdder.pendingIds)
                val widgets = imported.home.widgets.applyingReconciliation(outcome.rebound, outcome.dropped)
                settingsRepository.update { _ ->
                    imported.copy(home = imported.home.copy(widgets = widgets))
                }
                outcome
            }
        }
    }
}
