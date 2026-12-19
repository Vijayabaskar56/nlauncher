package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.ui.SettingRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.system.hasLockScreenAccess
import com.vijayabaskar.nlauncher.system.openLockScreenAccessSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.home.gestureActionLabel
import com.vijayabaskar.nlauncher.ui.home.gestureActionsOn
import com.vijayabaskar.nlauncher.ui.home.readyGestures
import com.vijayabaskar.nlauncher.ui.home.withGestureAction

/** What each gesture on the launcher's screen does. */
@Composable
internal fun GesturesSection(home: HomeSettings, onHomeChange: HomeChange, showTitle: Boolean = true) {
    var choosingFor by rememberSaveable { mutableStateOf<HomeGesture?>(null) }
    val context = LocalContext.current
    var hasLockAccess by remember { mutableStateOf(hasLockScreenAccess(context)) }
    // The user turns the service on in system settings, so look again whenever they come back.
    LifecycleResumeEffect(context) {
        hasLockAccess = hasLockScreenAccess(context)
        onPauseOrDispose {}
    }
    val locksScreen = HomeGesture.entries.any { gesture -> home.actionFor(gesture) == GestureAction.LockScreen }

    SettingsSection(title = stringResource(R.string.settings_section_gestures), showTitle = showTitle) {
        if (locksScreen && !hasLockAccess) {
            NavigationRow(
                label = stringResource(R.string.settings_lock_screen_access),
                description = stringResource(R.string.settings_lock_screen_access_missing),
                onClick = { openLockScreenAccessSettings(context) },
                needsAttention = true,
                leading = { SettingsRowIcon(SettingRow.LockScreenAccess) },
            )
            SettingsDivider()
        }
        readyGestures.forEachIndexed { index, gesture ->
            if (index > 0) SettingsDivider()
            NavigationRow(
                label = stringResource(gestureLabel(gesture)),
                description = stringResource(gestureActionLabel(home.actionFor(gesture))),
                onClick = { choosingFor = gesture },
                leading = { SettingsRowIcon(gestureRow(gesture)) },
            )
        }
    }

    choosingFor?.let { gesture ->
        GestureActionDialog(
            gesture = gesture,
            selected = home.actionFor(gesture),
            onSelect = { action ->
                onHomeChange { current -> current.withGestureAction(gesture, action) }
                choosingFor = null
            },
            onDismiss = { choosingFor = null },
        )
    }
}

/** The actions are too wide for one segmented row, so each gets a radio row in a dialog. */
@Composable
private fun GestureActionDialog(
    gesture: HomeGesture,
    selected: GestureAction,
    onSelect: (GestureAction) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(gestureLabel(gesture)),
        dismissButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_cancel),
                onClick = onDismiss,
                style = V2ActionStyle.Secondary,
            )
        },
        text = {
            RadioGroup {
                gestureWhere(gesture)?.let { where ->
                    Text(text = stringResource(where), style = LauncherTheme.typography.subtitle)
                }
                gestureActionsOn(Build.VERSION.SDK_INT).forEach { action ->
                    RadioRow(
                        label = stringResource(gestureActionLabel(action)),
                        selected = action == selected,
                        onClick = { onSelect(action) },
                    )
                }
            }
        },
    )
}

private fun gestureRow(gesture: HomeGesture): SettingRow = when (gesture) {
    HomeGesture.PullDown -> SettingRow.PullDown
    HomeGesture.SwipeUp -> SettingRow.SwipeUp
    HomeGesture.DoubleTap -> SettingRow.DoubleTap
    HomeGesture.LongPress -> SettingRow.LongPress
    HomeGesture.EdgeSwipeLeft -> SettingRow.EdgeSwipeLeft
    HomeGesture.EdgeSwipeRight -> SettingRow.EdgeSwipeRight
    HomeGesture.HomeButton -> SettingRow.HomeButton
}

private fun gestureLabel(gesture: HomeGesture): Int = when (gesture) {
    HomeGesture.PullDown -> R.string.gesture_pull_down
    HomeGesture.SwipeUp -> R.string.gesture_swipe_up
    HomeGesture.DoubleTap -> R.string.gesture_double_tap
    HomeGesture.LongPress -> R.string.gesture_long_press
    HomeGesture.EdgeSwipeLeft -> R.string.gesture_swipe_left
    HomeGesture.EdgeSwipeRight -> R.string.gesture_swipe_right
    HomeGesture.HomeButton -> R.string.gesture_home_button
}

/** Where on the screen a gesture works, when that is not obvious from its name. */
private fun gestureWhere(gesture: HomeGesture): Int? = when (gesture) {
    HomeGesture.PullDown, HomeGesture.SwipeUp -> R.string.gesture_pull_down_description
    HomeGesture.DoubleTap, HomeGesture.LongPress -> R.string.gesture_empty_space_description
    HomeGesture.EdgeSwipeLeft -> R.string.gesture_swipe_left_description
    HomeGesture.EdgeSwipeRight -> R.string.gesture_swipe_right_description
    HomeGesture.HomeButton -> R.string.gesture_home_button_description
}
