package com.vijayabaskar.nlauncher.ui.settings

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.backup.Backup
import com.vijayabaskar.nlauncher.backup.BackupCounts
import com.vijayabaskar.nlauncher.backup.BackupMessage
import com.vijayabaskar.nlauncher.backup.BackupRefusal
import com.vijayabaskar.nlauncher.backup.BackupUi
import com.vijayabaskar.nlauncher.backup.RestorePreview
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val DISABLED_ALPHA = 0.38f
private const val PREVIEW_WIDTH_DP = 411
private const val PREVIEW_HEIGHT_DP = 640
private const val OPAQUE = 1f
private const val PREVIEW_CREATED_AT_MS = 1797250800000L

/** Saving a copy of the settings document and restoring one over it. */
@Composable
internal fun BackupSection(backup: BackupUi, showTitle: Boolean = true) {
    SettingsSection(title = stringResource(R.string.settings_section_backup), showTitle = showTitle) {
        BackupActionRow(
            label = stringResource(R.string.backup_save),
            description = stringResource(R.string.backup_save_description),
            enabled = !backup.isBusy,
            onClick = backup.onSave,
            leading = { V2Icon(V2Glyphs.Cloud, 22.dp, LauncherTheme.colors.text) },
        )
        SettingsDivider()
        BackupActionRow(
            label = stringResource(R.string.backup_restore),
            description = stringResource(R.string.backup_restore_description),
            enabled = !backup.isBusy,
            onClick = backup.onRestore,
            leading = { V2Icon(V2Glyphs.Cloud, 22.dp, LauncherTheme.colors.text) },
        )
        SettingsDivider()
        Box(modifier = Modifier.padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
            Text(
                text = stringResource(R.string.backup_not_saved_note),
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.textSecondary,
            )
        }
    }
    backup.pending?.let { preview ->
        RestoreConfirmDialog(
            preview = preview,
            onConfirm = backup.onConfirmRestore,
            onDismiss = backup.onCancelRestore,
        )
    }
}

/**
 * NavigationRow has no disabled state, so a busy backup row dims and ignores taps without
 * changing the shared row component.
 */
@Composable
private fun BackupActionRow(
    label: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val disabledModifier = if (enabled) {
        Modifier
    } else {
        Modifier.alpha(DISABLED_ALPHA).semantics { disabled() }
    }
    NavigationRow(
        label = label,
        description = description,
        onClick = { if (enabled) onClick() },
        showChevron = false,
        modifier = disabledModifier,
        leading = leading,
    )
}

@Composable
internal fun RestoreConfirmDialog(preview: RestorePreview, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    ConfirmDialog(
        title = stringResource(R.string.backup_restore_title),
        message = restoreDialogMessage(resources, preview),
        confirmLabel = stringResource(R.string.backup_restore_confirm),
        destructive = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

private fun restoreDialogMessage(resources: Resources, preview: RestorePreview): String {
    val backup = preview.backup
    val parts = buildList {
        if (backup.createdAtMs != 0L) {
            val date = Instant.ofEpochMilli(backup.createdAtMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            add(resources.getString(R.string.backup_restore_saved_on, date))
        }
        add(resources.getString(R.string.backup_restore_summary, countsText(resources, backup.counts)))
        if (preview.widgetsRemovedHere > 0) {
            add(
                resources.getQuantityString(
                    R.plurals.backup_restore_widgets_replaced,
                    preview.widgetsRemovedHere,
                    preview.widgetsRemovedHere,
                ),
            )
        }
        if (preview.appsNotInstalled > 0) {
            add(
                resources.getQuantityString(
                    R.plurals.backup_restore_apps_missing,
                    preview.appsNotInstalled,
                    preview.appsNotInstalled,
                ),
            )
        }
        if (backup.leftOutEntries > 0) {
            add(
                resources.getQuantityString(
                    R.plurals.backup_restore_entries_left_out,
                    backup.leftOutEntries,
                    backup.leftOutEntries,
                ),
            )
        }
        add(resources.getString(R.string.backup_restore_footnote))
    }
    return parts.joinToString(" ")
}

private fun countsText(resources: Resources, counts: BackupCounts): String {
    val entries = listOf(
        counts.favorites to R.plurals.backup_count_favorites,
        counts.hiddenApps to R.plurals.backup_count_hidden_apps,
        counts.taggedApps to R.plurals.backup_count_tagged_apps,
        counts.appOverrides to R.plurals.backup_count_app_overrides,
        counts.customPalettes to R.plurals.backup_count_custom_palettes,
        counts.widgets to R.plurals.backup_count_widgets,
        counts.changedGestures to R.plurals.backup_count_changed_gestures,
        counts.homeTiles to R.plurals.backup_count_home_tiles,
    ).mapNotNull { (count, plural) ->
        if (count == 0) null else resources.getQuantityString(plural, count, count)
    }
    return if (entries.isEmpty()) {
        resources.getString(R.string.backup_restore_default_settings)
    } else {
        entries.joinToString(", ")
    }
}

internal fun backupMessageText(resources: Resources, message: BackupMessage): String = when (message) {
    is BackupMessage.Saved -> resources.getString(R.string.backup_saved, message.fileName)
    BackupMessage.SaveFailed -> resources.getString(R.string.backup_save_failed)
    BackupMessage.ReadFailed -> resources.getString(R.string.backup_read_failed)
    is BackupMessage.Refused -> when (message.reason) {
        BackupRefusal.NotABackup -> resources.getString(R.string.backup_refused_not_a_backup)
        BackupRefusal.NewerFormat -> resources.getString(R.string.backup_refused_newer_format)
        BackupRefusal.TooLarge -> resources.getString(R.string.backup_refused_too_large)
        BackupRefusal.NotText -> resources.getString(R.string.backup_read_failed)
    }
    is BackupMessage.Restored -> restoredMessageText(resources, message)
}

private fun restoredMessageText(resources: Resources, message: BackupMessage.Restored): String {
    val extraSentences = buildList {
        if (message.widgetsToAddAgain > 0) {
            add(
                resources.getQuantityString(
                    R.plurals.backup_restored_widgets_add_again,
                    message.widgetsToAddAgain,
                    message.widgetsToAddAgain,
                ),
            )
        }
        if (message.widgetsNotInstalled > 0) {
            add(
                resources.getQuantityString(
                    R.plurals.backup_restored_widgets_not_installed,
                    message.widgetsNotInstalled,
                    message.widgetsNotInstalled,
                ),
            )
        }
    }
    if (extraSentences.isEmpty()) return resources.getString(R.string.backup_restored)
    return (listOf(resources.getString(R.string.backup_restored)) + extraSentences).joinToString(". ")
}

private val previewBackup = Backup(
    settings = LauncherSettings(),
    createdAtMs = PREVIEW_CREATED_AT_MS,
    appVersion = "0.1.0",
    counts = BackupCounts(
        favorites = 12,
        hiddenApps = 3,
        taggedApps = 4,
        appOverrides = 2,
        customPalettes = 1,
        widgets = 2,
        changedGestures = 1,
        homeTiles = 4,
    ),
    leftOutEntries = 1,
)

@Preview(name = "Restore backup, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun RestoreBackupDialogPreview() {
    val settings = LauncherSettings(theme = ThemeSettings(mode = ThemeMode.Dark))
    NLauncherTheme(settings.theme) {
        Box(modifier = Modifier.fillMaxSize().background(LauncherTheme.colors.background.copy(alpha = OPAQUE))) {
            RestoreConfirmDialog(
                preview = RestorePreview(backup = previewBackup, appsNotInstalled = 3, widgetsRemovedHere = 2),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
