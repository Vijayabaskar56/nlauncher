package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture

/**
 * Reports the home page gestures: a vertical drag past the threshold anywhere on the page, and a
 * double tap or long press on empty space. [accessibilityActions] are put on the page for screen
 * readers. F0 stub: installs only the accessibility actions; WP-B implements the detectors.
 */
internal fun Modifier.homePageGestures(
    gestures: Map<HomeGesture, GestureAction>,
    accessibilityActions: List<CustomAccessibilityAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
): Modifier = this.semantics { customActions = accessibilityActions }

/** One custom accessibility action per thing the gestures do, so none is reachable only by a gesture. */
@Composable
internal fun gestureAccessibilityActions(
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
): List<CustomAccessibilityAction> {
    // Several gestures may share an action; a screen reader needs it once.
    val firstGestureForAction = gestureActions.entries.distinctBy { (_, action) -> action }
    val labels = firstGestureForAction.map { (_, action) -> stringResource(gestureActionLabel(action)) }
    return remember(firstGestureForAction, labels, onGesture) {
        firstGestureForAction.zip(labels) { (gesture, _), label ->
            CustomAccessibilityAction(label) {
                onGesture(gesture, null)
                true
            }
        }
    }
}

internal fun gestureActionLabel(action: GestureAction): Int = when (action) {
    GestureAction.None -> R.string.gesture_action_none
    GestureAction.Notifications -> R.string.gesture_action_notifications
    GestureAction.QuickSettings -> R.string.gesture_action_quick_settings
    GestureAction.LauncherSettings -> R.string.gesture_action_launcher_settings
    GestureAction.LockScreen -> R.string.gesture_action_lock_screen
    GestureAction.OpenSearch -> R.string.gesture_action_open_search
    GestureAction.HomeMenu -> R.string.gesture_action_home_menu
}
