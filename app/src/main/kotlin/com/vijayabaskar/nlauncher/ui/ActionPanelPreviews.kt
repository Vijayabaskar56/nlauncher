package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2SheetTheme

private const val PREVIEW_WIDTH_DP = 411
private const val PANEL_HEIGHT_DP = 620
private const val SHORT_PANEL_HEIGHT_DP = 260
private const val TAG_EDITOR_HEIGHT_DP = 360

/**
 * The sheet's fill and shape around a preview. A modal sheet draws in its own window, which a
 * static preview does not show, so these previews draw its content on the same surface instead.
 */
@Composable
private fun PreviewSheet(mode: ThemeMode, content: @Composable () -> Unit) {
    NLauncherTheme(ThemeSettings(mode = mode)) {
        V2SheetTheme {
            Box(modifier = Modifier.fillMaxWidth().background(LauncherTheme.colors.bg, LauncherTheme.shapes.sheet)) {
                content()
            }
        }
    }
}

/** Stands in for an app icon, which previews cannot load. */
@Composable
private fun PreviewIcon() {
    Box(
        modifier = Modifier
            .size(LauncherTheme.metrics.rowIconSize)
            .clip(LauncherTheme.shapes.chip)
            .background(LauncherTheme.colors.surfaceVariant),
    )
}

@Composable
private fun AppPanelPreview(mode: ThemeMode, isFavorite: Boolean, isSystemApp: Boolean, isUpdatedSystemApp: Boolean) {
    PreviewSheet(mode) {
        ActionPanelContent(
            title = "Camera",
            subtitle = null,
            actions = resultActions(
                kind = ActionTargetKind.App,
                isFavorite = isFavorite,
                isSystemApp = isSystemApp,
                isUpdatedSystemApp = isUpdatedSystemApp,
            ).map(::ActionEntry),
            onAction = {},
            icon = { PreviewIcon() },
        )
    }
}

@Preview(name = "Action panel, app, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = PANEL_HEIGHT_DP)
@Composable
private fun AppPanelDarkPreview() =
    AppPanelPreview(ThemeMode.Dark, isFavorite = false, isSystemApp = false, isUpdatedSystemApp = false)

@Preview(name = "Action panel, favourite system app, light", widthDp = PREVIEW_WIDTH_DP, heightDp = PANEL_HEIGHT_DP)
@Composable
private fun AppPanelLightPreview() =
    AppPanelPreview(ThemeMode.Light, isFavorite = true, isSystemApp = true, isUpdatedSystemApp = true)

@Preview(name = "Action panel, shortcut, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = SHORT_PANEL_HEIGHT_DP)
@Composable
private fun ShortcutPanelPreview() {
    PreviewSheet(ThemeMode.Dark) {
        ActionPanelContent(
            title = "New incognito tab",
            subtitle = "Chrome",
            actions = resultActions(ActionTargetKind.Shortcut, hasOwnerApp = true).map(::ActionEntry),
            onAction = {},
            icon = { PreviewIcon() },
        )
    }
}

@Composable
private fun TagEditorPreview(mode: ThemeMode, tags: List<String>) {
    PreviewSheet(mode) {
        TagEditorContent(
            itemLabel = "Maps",
            state = remember { TagEditorState(tags) },
            onSave = {},
            onCancel = {},
            focusFieldOnOpen = false,
        )
    }
}

@Preview(name = "Tag editor, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = TAG_EDITOR_HEIGHT_DP)
@Composable
private fun TagEditorDarkPreview() = TagEditorPreview(ThemeMode.Dark, listOf("navigation", "travel", "directions"))

@Preview(name = "Tag editor, light, no tags", widthDp = PREVIEW_WIDTH_DP, heightDp = TAG_EDITOR_HEIGHT_DP)
@Composable
private fun TagEditorEmptyPreview() = TagEditorPreview(ThemeMode.Light, emptyList())
