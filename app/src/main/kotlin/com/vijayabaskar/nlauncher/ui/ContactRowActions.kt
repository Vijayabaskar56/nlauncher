package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/**
 * The plate behind each button: smaller than the 48 dp target, so neighbours read as two buttons.
 * Drawn here and not by V2IconButton, which starts an effect per button to watch its glyph: a
 * contact row composes while a query is typed, and these glyphs never change.
 */
private val ActionPlate = V2Spacing.smallIcon

/**
 * A contact row's quick buttons: call and text its main number, email it when it has no number.
 * Email alone stays in the long press when there is a number, so the name keeps its room. Each
 * button runs its quick action through [onLaunch], like a typed number's row.
 */
@Composable
internal fun ContactRowActions(result: ContactResult, onLaunch: (LauncherResult) -> Unit) {
    val actions = contactRowButtons(result.contact)
    if (actions.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        actions.forEach { action ->
            val quickAction = contactQuickActionResult(result.contact, action) ?: return@forEach
            ContactActionButton(quickAction = quickAction, onLaunch = onLaunch)
        }
    }
}

@Composable
private fun ContactActionButton(quickAction: QuickActionResult, onLaunch: (LauncherResult) -> Unit) {
    val colors = LauncherTheme.colors
    val spoken = stringResource(R.string.quick_action_description, stringResource(quickActionLabel(quickAction.action.kind)), quickAction.display)
    Box(
        modifier = Modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = { onLaunch(quickAction) })
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(ActionPlate).background(colors.glass2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(quickActionGlyph(quickAction.action.kind), V2Spacing.actionGlyph, colors.text)
        }
    }
}
