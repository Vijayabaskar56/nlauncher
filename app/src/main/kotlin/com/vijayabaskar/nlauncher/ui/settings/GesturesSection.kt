package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.home.gestureActionLabel
import com.vijayabaskar.nlauncher.ui.home.withGestureAction

/** What each gesture on the launcher's screen does. */
@Composable
internal fun GesturesSection(home: HomeSettings, onHomeChange: HomeChange) {
    var choosingFor by rememberSaveable { mutableStateOf<HomeGesture?>(null) }

    SettingsSection(title = stringResource(R.string.settings_section_gestures)) {
        HomeGesture.entries.forEachIndexed { index, gesture ->
            if (index > 0) SettingsDivider()
            NavigationRow(
                label = stringResource(gestureLabel(gesture)),
                description = stringResource(gestureActionLabel(home.actionFor(gesture))),
                onClick = { choosingFor = gesture },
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

/** Four actions are too wide for one segmented row, so each gets a radio row in a dialog. */
@Composable
private fun GestureActionDialog(
    gesture: HomeGesture,
    selected: GestureAction,
    onSelect: (GestureAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LauncherTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_cancel),
                    style = LauncherTheme.typography.title,
                    color = colors.textSecondary,
                )
            }
        },
        title = { Text(text = stringResource(gestureLabel(gesture)), style = LauncherTheme.typography.heading) },
        text = {
            RadioGroup {
                gestureWhere(gesture)?.let { where ->
                    Text(text = stringResource(where), style = LauncherTheme.typography.subtitle)
                }
                GestureAction.entries.forEach { action ->
                    RadioRow(
                        label = stringResource(gestureActionLabel(action)),
                        selected = action == selected,
                        onClick = { onSelect(action) },
                    )
                }
            }
        },
        shape = LauncherTheme.shapes.panel,
        containerColor = colors.backgroundSecondary,
        titleContentColor = colors.text,
        textContentColor = colors.textSecondary,
    )
}

private fun gestureLabel(gesture: HomeGesture): Int = when (gesture) {
    HomeGesture.PullDown -> R.string.gesture_pull_down
    HomeGesture.SwipeLeft -> R.string.gesture_swipe_left
    HomeGesture.SwipeRight -> R.string.gesture_swipe_right
    HomeGesture.DoubleTap -> R.string.gesture_double_tap
    HomeGesture.LongPress -> R.string.gesture_long_press
}

/** Where on the screen a gesture works, when that is not obvious from its name. */
private fun gestureWhere(gesture: HomeGesture): Int? = when (gesture) {
    HomeGesture.PullDown -> R.string.gesture_pull_down_description
    HomeGesture.DoubleTap, HomeGesture.LongPress -> R.string.gesture_empty_space_description
    HomeGesture.SwipeLeft, HomeGesture.SwipeRight -> null
}
