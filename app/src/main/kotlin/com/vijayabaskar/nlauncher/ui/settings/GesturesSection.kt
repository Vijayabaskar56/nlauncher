package com.vijayabaskar.nlauncher.ui.settings

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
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
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropLayer
import com.vijayabaskar.nlauncher.theme.V2BackdropState
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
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
            ResultKind.Setting, ResultKind.Contact, ResultKind.Event, ResultKind.File,
            ResultKind.Article, ResultKind.Website, ResultKind.QuickAction, ResultKind.Note -> null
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
    val needsAccess = usesAccess && !hasAccess

    Column(modifier = Modifier.fillMaxWidth()) {
        if (needsAccess) {
            SettingsSection(title = stringResource(R.string.gesture_group_access), showTitle = showTitle, isFirst = true) {
                SettingsRow(
                    title = stringResource(R.string.settings_lock_screen_access),
                    about = RowAbout.GestureAccess,
                    subtitle = stringResource(R.string.settings_lock_screen_access_missing),
                    trailing = V2SettingsTrailing.None,
                    leading = { SettingsRowIcon(SettingRow.LockScreenAccess) },
                    action = {
                        val allow = stringResource(R.string.access_allow)
                        NamedActionButton(
                            label = allow,
                            spokenLabel = "$allow, ${stringResource(R.string.settings_lock_screen_access)}",
                            onClick = { openLockScreenAccessSettings(context) },
                            compact = true,
                        )
                    },
                )
            }
        }
        GestureGroup.entries.forEachIndexed { groupIndex, group ->
            SettingsSection(title = stringResource(group.title), isFirst = groupIndex == 0 && !needsAccess) {
                group.gestures.forEachIndexed { index, gesture ->
                    if (index > 0) SettingsDivider()
                    NavigationRow(
                        label = stringResource(gestureLabel(gesture)),
                        about = RowAbout.of(gesture),
                        description = stringResource(
                            R.string.gesture_row_summary,
                            actionText(home, gesture, appChoices),
                            stringResource(gestureHint(gesture)),
                        ),
                        onClick = { choosingFor = gesture },
                        showChevron = false,
                        leading = { V2Icon(gestureGlyph(gesture), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    )
                }
            }
        }
    }

    choosingFor?.let { gesture ->
        // A sheet each: a row tapped while another's sheet is still leaving opens its own.
        key(gesture) {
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

/** What a [SettingsSheet] blurs. Apart from [LocalV2Backdrop], since the page the sheet is composed in is inside that layer. */
private val LocalSettingsBackdrop = compositionLocalOf<V2BackdropState?> { null }

/**
 * Settings' pages, which blur and dim together, edge to edge, while a [SettingsSheet] opened from one of
 * them shows, or one of [overlays], which are drawn over them.
 */
@Composable
internal fun SettingsBackdropLayer(
    modifier: Modifier = Modifier,
    overlays: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val backdrop = rememberV2BackdropState()
    CompositionLocalProvider(LocalSettingsBackdrop provides backdrop) {
        Box(modifier) {
            V2BackdropLayer(state = backdrop) { content() }
            CompositionLocalProvider(LocalV2Backdrop provides backdrop, content = overlays)
        }
    }
}

/**
 * A bottom sheet in its own window, so it covers the whole Settings page rather than landing at
 * the end of its scrolling column. The window adds no dim, since the sheet draws its own scrim. A
 * Back that [content] does not take, as while it is leaving, goes on to the page behind.
 */
@Composable
internal fun SettingsSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val pageBack = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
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
        SideEffect {
            window?.setDimAmount(0f)
            // The system fades and scales every dialog window, which would run over [content]'s own
            // motion and hold an answered sheet on screen after it has closed.
            window?.setWindowAnimations(0)
            // Its own bar colour is black, which would flash along the bottom edge before the sheet shows.
            @Suppress("DEPRECATION")
            window?.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window?.isNavigationBarContrastEnforced = false
        }
        // Before the content, whose own handler comes first while it is open.
        BackHandler { pageBack?.onBackPressed() }
        CompositionLocalProvider(LocalV2Backdrop provides LocalSettingsBackdrop.current, content = content)
    }
}

/** Rows of the action sheet that are sure to show at the height it opens at. */
private const val RowsInViewAtOpening = 5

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
    val sheet = rememberV2SheetState(opensPartway = true)
    val title = stringResource(gestureLabel(gesture))
    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            val selectedIndex = choices.indexOfFirst { choice -> choice.action == selected }
            // Opens with the choice it has in view, two rows down so it is plain there is more above.
            val list = rememberLazyListState(if (selectedIndex < RowsInViewAtOpening) 0 else selectedIndex - 2)
            V2SheetLayout(title = title, subtitle = stringResource(gestureWhere(gesture)), scroll = list) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    state = list,
                    contentPadding = PaddingValues(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin),
                ) {
                    itemsIndexed(choices, key = { _, choice -> choice.action }) { index, choice ->
                        val action = choice.action
                        val isSelected = action == selected
                        val subtitle = when {
                            choice.block == GestureActionBlock.NeedsAndroid9 -> stringResource(R.string.gesture_action_needs_android_9)
                            action == GestureAction.LaunchResult ->
                                if (isSelected && targetLabel != null) targetLabel else stringResource(R.string.gesture_action_choose_app)
                            action.needsAccessService && !hasAccess -> stringResource(R.string.gesture_action_needs_access)
                            else -> null
                        }
                        V2SettingsGroupPart(isFirst = index == 0, isLast = index == choices.lastIndex) {
                            V2ChoiceRow(
                                title = stringResource(gestureActionLabel(action)),
                                subtitle = subtitle,
                                selected = isSelected,
                                enabled = choice.block == null,
                                onClick = {
                                    sheet.closeThen { if (action == GestureAction.LaunchResult) onChooseApp() else onSelect(action) }
                                },
                                // The row dims it when the action is blocked.
                                leading = { V2Icon(gestureActionGlyph(action), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                            )
                        }
                    }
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
    val appsTitle = stringResource(R.string.gesture_app_picker_apps)
    val shortcutsTitle = stringResource(R.string.gesture_app_picker_shortcuts)
    val groups = remember(choices, appsTitle, shortcutsTitle) {
        listOf(
            AppChoiceGroup(appsTitle, choices.apps.map(choices::choiceFor)),
            AppChoiceGroup(shortcutsTitle, choices.shortcuts.map(choices::choiceFor)),
        )
    }
    AppPickerSheet(
        title = stringResource(R.string.gesture_app_picker_title),
        groups = groups,
        emptyText = stringResource(R.string.gesture_app_picker_empty),
        onPick = onPick,
        onDismiss = onDismiss,
        selectedKey = selectedKey,
    )
}

private fun GestureAppChoices.choiceFor(app: InstalledApp) = AppChoice(
    key = ResultKey(ResultKind.App, app.id).serialized,
    label = app.label,
    icon = {
        AsyncIcon(
            key = app.id,
            size = V2Spacing.leadingPlate,
            load = { sizePx -> loadAppIcon(app, sizePx) },
            cached = { sizePx -> cachedAppIcon(app, sizePx) },
        )
    },
)

private fun GestureAppChoices.choiceFor(shortcut: AppShortcut) = AppChoice(
    key = ResultKey(ResultKind.Shortcut, shortcut.id).serialized,
    label = shortcut.label,
    subtitle = apps.firstOrNull { app ->
        app.component.packageName == shortcut.packageName && app.userSerial == shortcut.userSerial
    }?.label,
    icon = {
        AsyncIcon(
            key = shortcut.id,
            size = V2Spacing.leadingPlate,
            load = { sizePx -> loadShortcutIcon(shortcut, sizePx) },
            cached = { sizePx -> cachedShortcutIcon(shortcut, sizePx) },
        )
    },
)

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
