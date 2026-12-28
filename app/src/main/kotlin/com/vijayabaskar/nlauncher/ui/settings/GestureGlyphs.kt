package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** One kit glyph per gesture slot, so no two rows on the Gestures page look alike. */
internal fun gestureGlyph(gesture: HomeGesture): ImageVector = when (gesture) {
    HomeGesture.PullDown -> SettingRowGlyphs.forRow(SettingRow.PullDown)
    HomeGesture.SwipeUp -> SettingRowGlyphs.forRow(SettingRow.SwipeUp)
    HomeGesture.DoubleTap -> SettingRowGlyphs.forRow(SettingRow.DoubleTap)
    HomeGesture.LongPress -> SettingRowGlyphs.forRow(SettingRow.LongPress)
    HomeGesture.EdgeSwipeLeft -> SettingRowGlyphs.forRow(SettingRow.EdgeSwipeLeft)
    HomeGesture.EdgeSwipeRight -> SettingRowGlyphs.forRow(SettingRow.EdgeSwipeRight)
    HomeGesture.HomeButton -> SettingRowGlyphs.forRow(SettingRow.HomeButton)
    HomeGesture.SwipeFromLeftEdge -> V2Glyphs.FromLeftEdge
    HomeGesture.SwipeFromRightEdge -> V2Glyphs.FromRightEdge
    HomeGesture.TwoFingerSwipeUp -> V2Glyphs.TwoFingersUp
    HomeGesture.TwoFingerSwipeDown -> V2Glyphs.TwoFingersDown
    HomeGesture.PinchIn -> V2Glyphs.PinchIn
}

/** One kit glyph per action, so the picker's rows are told apart at a glance. */
internal fun gestureActionGlyph(action: GestureAction): ImageVector = when (action) {
    GestureAction.None -> V2Glyphs.None
    GestureAction.OpenSearch -> V2Glyphs.Search
    GestureAction.OpenSearchKeyboardHidden -> V2Glyphs.KeyboardOff
    GestureAction.Notifications -> V2Glyphs.Bell
    GestureAction.QuickSettings -> V2Glyphs.Toggles
    GestureAction.LockScreen -> V2Glyphs.Lock
    GestureAction.Recents -> V2Glyphs.Recents
    GestureAction.PowerMenu -> V2Glyphs.Power
    GestureAction.LaunchResult -> V2Glyphs.ArrowUpRight
    GestureAction.HomeMenu -> V2Glyphs.Menu
    GestureAction.TagManager -> V2Glyphs.Tag
    GestureAction.WidgetPicker -> V2Glyphs.Widgets
    GestureAction.WidgetPanel -> V2Glyphs.Widgets
    GestureAction.LauncherSettings -> V2Glyphs.Settings
}
