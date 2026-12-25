package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEnterExitScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/** Whether a key moved the focus, rather than code asking for it or clearing it. */
private val FocusEnterExitScope.isKeyMove: Boolean
    get() = requestedFocusDirection != FocusDirection.Enter && requestedFocusDirection != FocusDirection.Exit

/** While it [holds], Tab and the arrow keys cannot leave what is inside; code may still move the focus. */
fun Modifier.v2FocusBoundary(holds: Boolean = true): Modifier = this
    .focusProperties { onExit = { if (holds && isKeyMove) cancelFocusChange() } }
    .focusGroup()

/**
 * While something covers this layer, any focus that would reach it goes to [cover] instead: from Tab
 * and the arrow keys, and from Android, which gives it to the first thing in the window as a key is
 * first pressed. If [cover] cannot take it, nothing does.
 */
fun Modifier.v2FocusCoveredBy(cover: FocusRequester?): Modifier = this
    .focusProperties { onEnter = { if (cover != null && !cover.requestFocus()) cancelFocusChange() } }
    .focusGroup()

/**
 * The panel of a sheet, dialog or menu: it takes the focus as it is [open]ed and keeps it until it
 * closes. With [onlyFromKeys] a finger opening it moves no focus, so a field behind it that is
 * being typed in keeps its keyboard; the panel takes the focus once a key is pressed.
 */
@Composable
fun Modifier.v2ModalFocus(open: Boolean = true, onlyFromKeys: Boolean = false): Modifier {
    val panel = remember { FocusRequester() }
    val takesFocus = open && !(onlyFromKeys && LocalInputModeManager.current.inputMode == InputMode.Touch)
    LaunchedEffect(takesFocus) {
        // The panel may already be gone; then there is nothing to focus.
        if (takesFocus) runCatching { panel.requestFocus() }
    }
    return this
        .v2FocusBoundary(holds = open)
        .focusRequester(panel)
        .focusable()
}
