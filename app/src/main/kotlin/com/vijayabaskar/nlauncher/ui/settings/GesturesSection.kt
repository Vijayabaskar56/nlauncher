package com.vijayabaskar.nlauncher.ui.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.system.hasLockScreenAccess
import com.vijayabaskar.nlauncher.system.openLockScreenAccessSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.home.GestureActionBlock
import com.vijayabaskar.nlauncher.ui.home.GestureActionChoice
import com.vijayabaskar.nlauncher.ui.home.gestureActionChoices
import com.vijayabaskar.nlauncher.ui.home.gestureActionLabel
import com.vijayabaskar.nlauncher.ui.home.needsAccessService
import com.vijayabaskar.nlauncher.ui.home.withGestureAction
import com.vijayabaskar.nlauncher.ui.home.withGestureTarget

/** The apps and shortcuts "Open an app" can choose from, with their icons. */
class GestureAppChoices(
    val apps: List<InstalledApp>,
    val shortcuts: List<AppShortcut>,
    val loadAppIcon: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val cachedAppIcon: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val loadShortcutIcon: suspend (AppShortcut, sizePx: Int) -> ImageBitmap?,
    val cachedShortcutIcon: (AppShortcut, sizePx: Int) -> ImageBitmap?,
) {
    /** The name of the app or shortcut [serialized] names, or null when it is gone or unread. */
    fun labelOf(serialized: String?): String? {
        val key = serialized?.let(ResultKey::parse) ?: return null
        return when (key.kind) {
            ResultKind.App -> apps.firstOrNull { app -> app.id == key.value }?.label
            ResultKind.Shortcut -> shortcuts.firstOrNull { shortcut -> shortcut.id == key.value }?.label
            else -> null
        }
    }

    companion object {
        /** For previews and pages with no app list. */
        val None = GestureAppChoices(
            apps = emptyList(),
            shortcuts = emptyList(),
            loadAppIcon = { _, _ -> null },
            cachedAppIcon = { _, _ -> null },
            loadShortcutIcon = { _, _ -> null },
            cachedShortcutIcon = { _, _ -> null },
        )
    }
}

/** The Gestures page's groups, in order: what each slot is, where it is made. */
private enum class GestureGroup(val title: Int, val gestures: List<HomeGesture>) {
    Swipes(
        R.string.gesture_group_swipes,
        listOf(
            HomeGesture.SwipeUp,
            HomeGesture.PullDown,
            HomeGesture.EdgeSwipeRight,
            HomeGesture.EdgeSwipeLeft,
            HomeGesture.SwipeFromLeftEdge,
            HomeGesture.SwipeFromRightEdge,
        ),
    ),
    Taps(R.string.gesture_group_taps, listOf(HomeGesture.DoubleTap, HomeGesture.LongPress, HomeGesture.HomeButton)),
    TwoFingers(
        R.string.gesture_group_two_fingers,
        listOf(HomeGesture.TwoFingerSwipeUp, HomeGesture.TwoFingerSwipeDown, HomeGesture.PinchIn),
    ),
}

/**
 * What each gesture on Home does: one row per slot, with its action and a hint of where to make
 * it, and an opaque picker sheet per slot. [sdkInt] and [accessGranted] are the phone's unless a
 * screenshot pins them.
 */
@Composable
internal fun GesturesSection(
    home: HomeSettings,
    onHomeChange: HomeChange,
    showTitle: Boolean = true,
    appChoices: GestureAppChoices = GestureAppChoices.None,
    sdkInt: Int = Build.VERSION.SDK_INT,
    accessGranted: Boolean? = null,
) {
    var choosingFor by rememberSaveable { mutableStateOf<HomeGesture?>(null) }
    var choosingAppFor by rememberSaveable { mutableStateOf<HomeGesture?>(null) }
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(accessGranted ?: hasLockScreenAccess(context)) }
    // The user turns the service on in system settings, so look again whenever they come back.
    LifecycleResumeEffect(context, accessGranted) {
        hasAccess = accessGranted ?: hasLockScreenAccess(context)
        onPauseOrDispose {}
    }
    val usesAccess = HomeGesture.entries.any { gesture -> home.actionFor(gesture).needsAccessService }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (usesAccess && !hasAccess) {
            SettingsSection(title = stringResource(R.string.gesture_group_access), showTitle = showTitle) {
                NavigationRow(
                    label = stringResource(R.string.settings_lock_screen_access),
                    description = stringResource(R.string.settings_lock_screen_access_missing),
                    onClick = { openLockScreenAccessSettings(context) },
                    needsAttention = true,
                    leading = { SettingsRowIcon(SettingRow.LockScreenAccess) },
                )
            }
        }
        GestureGroup.entries.forEach { group ->
            SettingsSection(title = stringResource(group.title)) {
                group.gestures.forEachIndexed { index, gesture ->
                    if (index > 0) SettingsDivider()
                    NavigationRow(
                        label = stringResource(gestureLabel(gesture)),
                        description = stringResource(
                            R.string.gesture_row_summary,
                            actionText(home, gesture, appChoices),
                            stringResource(gestureHint(gesture)),
                        ),
                        onClick = { choosingFor = gesture },
                        leading = { V2Icon(gestureGlyph(gesture), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    )
                }
            }
        }
    }

    choosingFor?.let { gesture ->
        GestureActionSheet(
            gesture = gesture,
            selected = home.actionFor(gesture),
            targetLabel = appChoices.labelOf(home.gestureTargets[gesture]),
            choices = gestureActionChoices(sdkInt),
            hasAccess = hasAccess,
            onSelect = { action -> onHomeChange { current -> current.withGestureAction(gesture, action) } },
            onChooseApp = { choosingAppFor = gesture },
            onDismiss = { choosingFor = null },
        )
    }
    choosingAppFor?.let { gesture ->
        GestureAppSheet(
            choices = appChoices,
            selectedKey = home.gestureTargets[gesture],
            onPick = { key -> onHomeChange { current -> current.withGestureTarget(gesture, key) } },
            onDismiss = { choosingAppFor = null },
        )
    }
}

/** The action a row shows: its label, or "Open <app>" for a chosen app. */
@Composable
private fun actionText(home: HomeSettings, gesture: HomeGesture, appChoices: GestureAppChoices): String {
    val action = home.actionFor(gesture)
    if (action != GestureAction.LaunchResult) return stringResource(gestureActionLabel(action))
    val target = home.gestureTargets[gesture] ?: return stringResource(R.string.gesture_action_none)
    val name = appChoices.labelOf(target) ?: stringResource(R.string.gesture_target_missing)
    return stringResource(R.string.gesture_action_launch_named, name)
}

/**
 * A bottom sheet in its own window, so it covers the whole Settings page rather than landing at
 * the end of its scrolling column. The window adds a dim in light theme only, where the sheet's
 * own scrim barely shows on the light page.
 */
@Composable
internal fun SettingsSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = LauncherTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dimAmount = if (colors.isDark) 0f else LIGHT_SHEET_DIM
        SideEffect { window?.setDimAmount(dimAmount) }
        content()
    }
}

private const val LIGHT_SHEET_DIM = 0.32f

/** Every action for [gesture], each with its own glyph; the unavailable ones greyed with the reason. */
@Composable
private fun GestureActionSheet(
    gesture: HomeGesture,
    selected: GestureAction,
    targetLabel: String?,
    choices: List<GestureActionChoice>,
    hasAccess: Boolean,
    onSelect: (GestureAction) -> Unit,
    onChooseApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberV2SheetState()
    val title = stringResource(gestureLabel(gesture))
    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            SheetHeader(title = title, subtitle = stringResource(gestureWhere(gesture)))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = V2Spacing.pageMargin)
                    .selectableGroup(),
            ) {
                choices.forEach { choice ->
                    val action = choice.action
                    val isSelected = action == selected
                    val subtitle = when {
                        choice.block == GestureActionBlock.NeedsAndroid9 -> stringResource(R.string.gesture_action_needs_android_9)
                        action == GestureAction.LaunchResult ->
                            if (isSelected && targetLabel != null) targetLabel else stringResource(R.string.gesture_action_choose_app)
                        action.needsAccessService && !hasAccess -> stringResource(R.string.gesture_action_needs_access)
                        else -> null
                    }
                    ChoiceRow(
                        glyph = gestureActionGlyph(action),
                        label = stringResource(gestureActionLabel(action)),
                        subtitle = subtitle,
                        selected = isSelected,
                        enabled = choice.block == null,
                        onClick = {
                            if (action == GestureAction.LaunchResult) {
                                onChooseApp()
                            } else {
                                onSelect(action)
                            }
                            sheet.requestClose()
                        },
                    )
                }
            }
        }
    }
}

/** Every app, then every shortcut, filtered by what is typed; a pick sets "Open an app" to it. */
@Composable
private fun GestureAppSheet(
    choices: GestureAppChoices,
    selectedKey: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberV2SheetState()
    val title = stringResource(R.string.gesture_app_picker_title)
    var filter by rememberSaveable { mutableStateOf("") }
    val appLabels = remember(choices.apps) {
        choices.apps.associate { app -> (app.component.packageName to app.userSerial) to app.label }
    }
    val apps = remember(choices.apps, filter) {
        choices.apps.filter { app -> app.label.contains(filter.trim(), ignoreCase = true) }.sortedBy { app -> app.label.lowercase() }
    }
    val shortcuts = remember(choices.shortcuts, filter) {
        choices.shortcuts.filter { shortcut -> shortcut.label.contains(filter.trim(), ignoreCase = true) }
            .sortedBy { shortcut -> shortcut.label.lowercase() }
    }
    val pick: (String) -> Unit = { key ->
        onPick(key)
        sheet.requestClose()
    }
    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            SheetHeader(title = title, subtitle = null)
            V2TextField(
                value = filter,
                onValueChange = { filter = it },
                label = stringResource(R.string.gesture_app_picker_filter),
                modifier = Modifier.padding(horizontal = V2Spacing.pageMargin),
            )
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = V2Spacing.pageMargin).selectableGroup()) {
                if (apps.isEmpty() && shortcuts.isEmpty()) {
                    item(key = "empty") { SheetNote(stringResource(R.string.gesture_app_picker_empty)) }
                }
                if (apps.isNotEmpty()) {
                    item(key = "apps") { SettingsSectionLabel(stringResource(R.string.gesture_app_picker_apps), Modifier.padding(horizontal = V2Spacing.pageMargin)) }
                }
                items(apps, key = { app -> "app:${app.id}" }) { app ->
                    val key = ResultKey(ResultKind.App, app.id).serialized
                    ChoiceRow(
                        icon = {
                            AsyncIcon(
                                key = app.id,
                                size = V2Spacing.pageGlyph,
                                load = { sizePx -> choices.loadAppIcon(app, sizePx) },
                                cached = { sizePx -> choices.cachedAppIcon(app, sizePx) },
                            )
                        },
                        label = app.label,
                        subtitle = null,
                        selected = key == selectedKey,
                        onClick = { pick(key) },
                    )
                }
                if (shortcuts.isNotEmpty()) {
                    item(key = "shortcuts") { SettingsSectionLabel(stringResource(R.string.gesture_app_picker_shortcuts), Modifier.padding(horizontal = V2Spacing.pageMargin)) }
                }
                items(shortcuts, key = { shortcut -> "shortcut:${shortcut.id}" }) { shortcut ->
                    val key = ResultKey(ResultKind.Shortcut, shortcut.id).serialized
                    ChoiceRow(
                        icon = {
                            AsyncIcon(
                                key = shortcut.id,
                                size = V2Spacing.pageGlyph,
                                load = { sizePx -> choices.loadShortcutIcon(shortcut, sizePx) },
                                cached = { sizePx -> choices.cachedShortcutIcon(shortcut, sizePx) },
                            )
                        },
                        label = shortcut.label,
                        subtitle = appLabels[shortcut.packageName to shortcut.userSerial],
                        selected = key == selectedKey,
                        onClick = { pick(key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(title: String, subtitle: String?) {
    val colors = LauncherTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.pageRowPadding, bottom = V2Spacing.pageMargin),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
    ) {
        Text(
            text = title,
            style = LauncherTheme.typography.cardHeader,
            color = colors.text,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle != null) {
            Text(text = subtitle, style = LauncherTheme.typography.subtitle, color = colors.text2)
        }
    }
}

@Composable
private fun SheetNote(text: String) {
    Text(
        text = text,
        style = LauncherTheme.typography.subtitle,
        color = LauncherTheme.colors.text2,
        modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageMargin),
    )
}

/** A choice row with a line glyph. */
@Composable
private fun ChoiceRow(
    glyph: ImageVector,
    label: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LauncherTheme.colors
    ChoiceRow(
        icon = { V2Icon(glyph, V2Spacing.pageGlyph, if (enabled) colors.text else colors.text3) },
        label = label,
        subtitle = subtitle,
        selected = selected,
        enabled = enabled,
        onClick = onClick,
    )
}

/**
 * One choice in a picker sheet: its icon, label and a subtitle (the reason when [enabled] is
 * false), and a check while [selected]. A disabled row is greyed and cannot be picked.
 */
@Composable
private fun ChoiceRow(
    icon: @Composable () -> Unit,
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = CHOICE_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { icon() }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = label,
                style = typography.title,
                color = if (enabled) colors.text else colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = typography.subtitle,
                    color = if (enabled) colors.text2 else colors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) V2Icon(V2Glyphs.Check, V2Spacing.leadingGlyph, colors.text)
    }
}

private val CHOICE_VERTICAL_PADDING = 10.dp

private fun gestureLabel(gesture: HomeGesture): Int = when (gesture) {
    HomeGesture.PullDown -> R.string.gesture_pull_down
    HomeGesture.SwipeUp -> R.string.gesture_swipe_up
    HomeGesture.DoubleTap -> R.string.gesture_double_tap
    HomeGesture.LongPress -> R.string.gesture_long_press
    HomeGesture.EdgeSwipeLeft -> R.string.gesture_swipe_left
    HomeGesture.EdgeSwipeRight -> R.string.gesture_swipe_right
    HomeGesture.HomeButton -> R.string.gesture_home_button
    HomeGesture.SwipeFromLeftEdge -> R.string.gesture_swipe_from_left_edge
    HomeGesture.SwipeFromRightEdge -> R.string.gesture_swipe_from_right_edge
    HomeGesture.TwoFingerSwipeUp -> R.string.gesture_two_finger_swipe_up
    HomeGesture.TwoFingerSwipeDown -> R.string.gesture_two_finger_swipe_down
    HomeGesture.PinchIn -> R.string.gesture_pinch_in
}

/** The short "where to try it" hint each row carries after its action. */
private fun gestureHint(gesture: HomeGesture): Int = when (gesture) {
    HomeGesture.PullDown, HomeGesture.SwipeUp -> R.string.gesture_hint_anywhere
    HomeGesture.DoubleTap, HomeGesture.LongPress -> R.string.gesture_hint_empty_space
    HomeGesture.HomeButton -> R.string.gesture_hint_home_button
    HomeGesture.EdgeSwipeLeft -> R.string.gesture_hint_last_page
    HomeGesture.EdgeSwipeRight -> R.string.gesture_hint_first_page
    HomeGesture.SwipeFromLeftEdge, HomeGesture.SwipeFromRightEdge -> R.string.gesture_hint_edge
    HomeGesture.TwoFingerSwipeUp, HomeGesture.TwoFingerSwipeDown, HomeGesture.PinchIn -> R.string.gesture_hint_two_fingers
}

/** Where on the screen a gesture works, in full, for the top of its picker. */
private fun gestureWhere(gesture: HomeGesture): Int = when (gesture) {
    HomeGesture.PullDown, HomeGesture.SwipeUp -> R.string.gesture_pull_down_description
    HomeGesture.DoubleTap, HomeGesture.LongPress -> R.string.gesture_empty_space_description
    HomeGesture.EdgeSwipeLeft -> R.string.gesture_swipe_left_description
    HomeGesture.EdgeSwipeRight -> R.string.gesture_swipe_right_description
    HomeGesture.HomeButton -> R.string.gesture_home_button_description
    HomeGesture.SwipeFromLeftEdge, HomeGesture.SwipeFromRightEdge -> R.string.gesture_swipe_from_edge_description
    HomeGesture.TwoFingerSwipeUp, HomeGesture.TwoFingerSwipeDown -> R.string.gesture_two_finger_description
    HomeGesture.PinchIn -> R.string.gesture_pinch_in_description
}
