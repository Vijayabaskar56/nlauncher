package com.vijayabaskar.nlauncher.backup

import android.app.Application
import android.content.ContentResolver
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.widgets.ReconcileOutcome
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "BackupViewModel"

/**
 * Runs a backup save or restore off the main thread so it survives rotation. The settings
 * document itself is only written or read through the activity's pickers; this holds no file
 * handles between calls.
 */
class BackupViewModel(application: Application) : AndroidViewModel(application) {
    var pending by mutableStateOf<RestorePreview?>(null)
        private set

    var message by mutableStateOf<BackupMessage?>(null)
        private set

    var isBusy by mutableStateOf(false)
        private set

    /** Saves the current settings, waiting for them to be read so a return from the picker never no-ops. */
    fun save(uri: Uri, readSettings: suspend () -> LauncherSettings) {
        if (isBusy) return
        isBusy = true
        val app = getApplication<Application>()
        val createdAtMs = System.currentTimeMillis()
        val suggestedName = backupFileName(LocalDateTime.now())
        viewModelScope.launch {
            try {
                val settings = try {
                    readSettings()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "Settings unavailable for backup", error)
                    null
                }
                if (settings == null) {
                    show(BackupMessage.SaveFailed)
                    withContext(Dispatchers.IO) { deleteDocumentQuietly(app.contentResolver, uri) }
                    return@launch
                }
                val savedName = withContext(Dispatchers.IO) {
                    writeBackup(app, uri, settings, createdAtMs, suggestedName)
                }
                if (savedName != null) {
                    show(BackupMessage.Saved(savedName))
                } else {
                    show(BackupMessage.SaveFailed)
                    withContext(Dispatchers.IO) { deleteDocumentQuietly(app.contentResolver, uri) }
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun read(uri: Uri, installedAppIds: Set<String>, currentWidgetCount: Int) {
        if (isBusy) return
        isBusy = true
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { readLimited(resolver, uri) }
                if (bytes == null) {
                    show(BackupMessage.ReadFailed)
                    return@launch
                }
                when (val read = BackupFile.decode(bytes)) {
                    is BackupRead.Read -> pending = read.backup.previewAgainst(installedAppIds, currentWidgetCount)
                    is BackupRead.Refused -> show(BackupMessage.Refused(read.reason))
                }
            } finally {
                isBusy = false
            }
        }
    }

    /**
     * Finishes a confirmed restore in the view model's scope so rotating mid-reconcile cannot cut
     * it in half. [apply] reconciles the host and writes the restored settings before returning.
     */
    fun restore(preview: RestorePreview, apply: suspend (LauncherSettings) -> ReconcileOutcome) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                val imported = preview.backup.settings
                val outcome = apply(imported)
                show(restoredCounts(imported.home.widgets, outcome))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not finish restoring the backup", error)
            } finally {
                isBusy = false
            }
        }
    }

    /** Takes the preview waiting for confirmation, clearing it so a second confirm does nothing. */
    fun takePending(): RestorePreview? {
        val preview = pending
        pending = null
        return preview
    }

    fun cancelPending() {
        pending = null
    }

    fun show(newMessage: BackupMessage) {
        message = newMessage
    }

    fun messageShown() {
        message = null
    }
}

/** Reads at most one byte past the limit, so decode can refuse an oversized file without loading it. */
private fun readLimited(resolver: ContentResolver, uri: Uri): ByteArray? = try {
    resolver.openInputStream(uri)?.use(::readAtMost)
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

private fun readAtMost(stream: InputStream): ByteArray {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val bytes = ByteArrayOutputStream()
    var remaining = MAX_BACKUP_BYTES + 1
    while (remaining > 0) {
        val count = stream.read(buffer, 0, minOf(buffer.size, remaining))
        if (count < 0) break
        bytes.write(buffer, 0, count)
        remaining -= count
    }
    return bytes.toByteArray()
}

/** Writes the backup and returns the name the provider gave it, or null when the write failed. */
private fun writeBackup(
    app: Application,
    uri: Uri,
    settings: LauncherSettings,
    createdAtMs: Long,
    suggestedName: String,
): String? {
    val bytes = BackupFile.encode(settings, createdAtMs, appVersion(app))
    val resolver = app.contentResolver
    try {
        val stream = openOutputStream(resolver, uri) ?: throw IOException("No document stream for $uri")
        stream.use { output -> output.write(bytes) }
    } catch (_: IOException) {
        return null
    } catch (_: SecurityException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    return displayName(resolver, uri, suggestedName)
}

/**
 * Opens the new document for writing. Some providers reject the "wt" mode a new document does not
 * need; retry once with plain "w" before treating the failure as a failed save.
 */
private fun openOutputStream(resolver: ContentResolver, uri: Uri): OutputStream? = try {
    resolver.openOutputStream(uri, "wt")
} catch (_: FileNotFoundException) {
    resolver.openOutputStream(uri, "w")
} catch (_: IllegalArgumentException) {
    resolver.openOutputStream(uri, "w")
}

private fun deleteDocumentQuietly(resolver: ContentResolver, uri: Uri) {
    try {
        DocumentsContract.deleteDocument(resolver, uri)
    } catch (_: Exception) {
        // Best effort: a provider may refuse to delete a document that was never created.
    }
}

private fun displayName(resolver: ContentResolver, uri: Uri, fallback: String): String = try {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (column >= 0 && cursor.moveToFirst()) cursor.getString(column)?.takeIf { it.isNotBlank() } ?: fallback else fallback
    } ?: fallback
} catch (_: SecurityException) {
    fallback
} catch (_: IllegalArgumentException) {
    fallback
}

private fun appVersion(app: Application): String = try {
    @Suppress("DEPRECATION") // PackageInfoFlags needs API 33; one call for every supported API.
    app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
} catch (_: PackageManager.NameNotFoundException) {
    ""
}
