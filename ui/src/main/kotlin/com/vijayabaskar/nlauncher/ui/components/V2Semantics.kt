package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role

/**
 * One accessible leaf button node carrying [label], [role] and the click action.
 *
 * Compose splits a non-leaf clickable node with `role` or `contentDescription` into a fake
 * accessibility child as soon as any descendant is its own semantics boundary (a cleared icon or
 * text). Clearing the whole subtree on the clickable node itself keeps the button as one node;
 * the semantics block re-states the role and action because `clearAndSetSemantics` replaces the
 * clickable node's configuration.
 *
 * It draws only a focus ring by default, for a button that answers with [v2PressScale] before it;
 * pass a [V2FillIndication] when the button is a whole row or area.
 */
fun Modifier.v2NamedButton(
    label: String,
    onClickAction: () -> Unit,
    role: Role = Role.Button,
    indication: Indication? = V2FocusRing,
    enabled: Boolean = true,
): Modifier = this
    .clickable(interactionSource = null, indication = indication, enabled = enabled, role = role, onClick = onClickAction)
    .clearAndSetSemantics {
        contentDescription = label
        this.role = role
        if (enabled) {
            onClick {
                onClickAction()
                true
            }
        } else {
            disabled()
        }
    }
