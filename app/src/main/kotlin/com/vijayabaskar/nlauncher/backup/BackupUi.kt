package com.vijayabaskar.nlauncher.backup

sealed interface BackupMessage {
    data class Saved(val fileName: String) : BackupMessage
    data object SaveFailed : BackupMessage
    data object ReadFailed : BackupMessage
    data class Refused(val reason: BackupRefusal) : BackupMessage
    data class Restored(val widgetsBack: Int, val widgetsNotInstalled: Int, val widgetsToAddAgain: Int) : BackupMessage
}

data class BackupUi(
    /** Non-null shows the confirm dialog. */
    val pending: RestorePreview? = null,
    /** Non-null shows a snackbar once. */
    val message: BackupMessage? = null,
    val isBusy: Boolean = false,
    val onSave: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onConfirmRestore: () -> Unit = {},
    val onCancelRestore: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)
