package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2Glyph

/** One line glyph per gesture slot, so no two rows on the Gestures page look alike. */
internal fun gestureGlyph(gesture: HomeGesture): ImageVector = when (gesture) {
    HomeGesture.PullDown -> SettingRowGlyphs.SwipeDown
    HomeGesture.SwipeUp -> SettingRowGlyphs.SwipeUp
    HomeGesture.DoubleTap -> SettingRowGlyphs.DoubleTap
    HomeGesture.LongPress -> SettingRowGlyphs.LongPress
    HomeGesture.EdgeSwipeLeft -> SettingRowGlyphs.SwipeLeft
    HomeGesture.EdgeSwipeRight -> SettingRowGlyphs.SwipeRight
    HomeGesture.HomeButton -> SettingRowGlyphs.HomeButton
    HomeGesture.SwipeFromLeftEdge -> GestureGlyphs.FromLeftEdge
    HomeGesture.SwipeFromRightEdge -> GestureGlyphs.FromRightEdge
    HomeGesture.TwoFingerSwipeUp -> GestureGlyphs.TwoFingersUp
    HomeGesture.TwoFingerSwipeDown -> GestureGlyphs.TwoFingersDown
    HomeGesture.PinchIn -> GestureGlyphs.PinchIn
}

/** One line glyph per action, so the picker's rows are told apart at a glance. */
internal fun gestureActionGlyph(action: GestureAction): ImageVector = when (action) {
    GestureAction.None -> GestureGlyphs.Nothing
    GestureAction.OpenSearch -> V2Glyphs.Search
    GestureAction.OpenSearchKeyboardHidden -> GestureGlyphs.KeyboardDown
    GestureAction.Notifications -> V2Glyphs.Bell
    GestureAction.QuickSettings -> GestureGlyphs.Toggles
    GestureAction.LockScreen -> SettingRowGlyphs.Lock
    GestureAction.Recents -> GestureGlyphs.Recents
    GestureAction.PowerMenu -> GestureGlyphs.Power
    GestureAction.LaunchResult -> GestureGlyphs.OpenApp
    GestureAction.HomeMenu -> GestureGlyphs.Menu
    GestureAction.TagManager -> V2Glyphs.Tag
    GestureAction.WidgetPicker -> V2Glyphs.Widgets
    GestureAction.WidgetPanel -> V2Glyphs.Widgets
    GestureAction.LauncherSettings -> V2Glyphs.Settings
}

private object GestureGlyphs {
    /** The screen's left edge, and a fingertip pulled in from it. */
    val FromLeftEdge: ImageVector = v2Glyph("gesture_from_left_edge") {
        moveTo(3.5f, 4f)
        lineTo(3.5f, 20f)
        circle(9f, 12f, 2.5f)
        moveTo(11.5f, 12f)
        lineTo(20f, 12f)
        moveTo(16.5f, 8.5f)
        lineTo(20f, 12f)
        lineTo(16.5f, 15.5f)
    }

    /** The screen's right edge, and a fingertip pulled in from it. */
    val FromRightEdge: ImageVector = v2Glyph("gesture_from_right_edge") {
        moveTo(20.5f, 4f)
        lineTo(20.5f, 20f)
        circle(15f, 12f, 2.5f)
        moveTo(12.5f, 12f)
        lineTo(4f, 12f)
        moveTo(7.5f, 8.5f)
        lineTo(4f, 12f)
        lineTo(7.5f, 15.5f)
    }

    /** Two fingertips drawn up together. */
    val TwoFingersUp: ImageVector = v2Glyph("gesture_two_fingers_up") {
        twoFingers(tipY = 17.5f, arrowFrom = 15f, arrowTo = 4.5f)
    }

    /** Two fingertips drawn down together. */
    val TwoFingersDown: ImageVector = v2Glyph("gesture_two_fingers_down") {
        twoFingers(tipY = 6.5f, arrowFrom = 9f, arrowTo = 19.5f)
    }

    /** Two fingertips at opposite corners, each pointing at the middle. */
    val PinchIn: ImageVector = v2Glyph("gesture_pinch_in") {
        circle(5.5f, 5.5f, 2.5f)
        circle(18.5f, 18.5f, 2.5f)
        moveTo(7.5f, 7.5f)
        lineTo(10.5f, 10.5f)
        moveTo(10.5f, 7.5f)
        lineTo(10.5f, 10.5f)
        lineTo(7.5f, 10.5f)
        moveTo(16.5f, 16.5f)
        lineTo(13.5f, 13.5f)
        moveTo(13.5f, 16.5f)
        lineTo(13.5f, 13.5f)
        lineTo(16.5f, 13.5f)
    }

    /** A ring struck through: nothing happens. */
    val Nothing: ImageVector = v2Glyph("gesture_action_nothing") {
        circle(12f, 12f, 8f)
        moveTo(6.4f, 17.6f)
        lineTo(17.6f, 6.4f)
    }

    /** A keyboard with a chevron under it: the keyboard stays down. */
    val KeyboardDown: ImageVector = v2Glyph("gesture_action_keyboard_down") {
        roundedRect(left = 3.5f, top = 4.5f, width = 17f, height = 10f, radius = 2f)
        dot(7f, 8f)
        dot(10.3f, 8f)
        dot(13.7f, 8f)
        dot(17f, 8f)
        moveTo(8f, 11.5f)
        lineTo(16f, 11.5f)
        moveTo(9f, 17.5f)
        lineTo(12f, 20f)
        lineTo(15f, 17.5f)
    }

    /** Two switches, one on: quick settings. */
    val Toggles: ImageVector = v2Glyph("gesture_action_toggles") {
        roundedRect(left = 3.5f, top = 4f, width = 17f, height = 7f, radius = 3.5f)
        circle(16.5f, 7.5f, 1.75f)
        roundedRect(left = 3.5f, top = 13f, width = 17f, height = 7f, radius = 3.5f)
        circle(7.5f, 16.5f, 1.75f)
    }

    /** Cards stacked behind one another: recent apps. */
    val Recents: ImageVector = v2Glyph("gesture_action_recents") {
        roundedRect(left = 6f, top = 7f, width = 12f, height = 13f, radius = 2f)
        moveTo(8f, 4.5f)
        lineTo(16f, 4.5f)
        moveTo(10f, 2.5f)
        lineTo(14f, 2.5f)
    }

    /** The power symbol: an open ring with a bar through its gap. */
    val Power: ImageVector = v2Glyph("gesture_action_power") {
        moveTo(12f, 3.5f)
        lineTo(12f, 11.5f)
        moveTo(7.2f, 6.6f)
        arcToRelative(7.5f, 7.5f, 0f, true, false, 9.6f, 0f)
    }

    /** An app tile with an arrow leaving its corner: open an app. */
    val OpenApp: ImageVector = v2Glyph("gesture_action_open_app") {
        roundedRect(left = 3.5f, top = 6.5f, width = 14f, height = 14f, radius = 3.5f)
        moveTo(11f, 13f)
        lineTo(20.5f, 3.5f)
        moveTo(15f, 3.5f)
        lineTo(20.5f, 3.5f)
        lineTo(20.5f, 9f)
    }

    /** A small card of three lines: the Home menu. */
    val Menu: ImageVector = v2Glyph("gesture_action_menu") {
        roundedRect(left = 4f, top = 4f, width = 16f, height = 16f, radius = 3f)
        moveTo(8f, 9f)
        lineTo(16f, 9f)
        moveTo(8f, 12f)
        lineTo(16f, 12f)
        moveTo(8f, 15f)
        lineTo(13f, 15f)
    }
}

/** Two fingertips side by side with arrows from [arrowFrom] to [arrowTo] on the y axis. */
private fun PathBuilder.twoFingers(tipY: Float, arrowFrom: Float, arrowTo: Float) {
    val head = if (arrowTo < arrowFrom) 2.5f else -2.5f
    listOf(8f, 16f).forEach { x ->
        circle(x, tipY, 2.5f)
        moveTo(x, arrowFrom)
        lineTo(x, arrowTo)
        moveTo(x - 2.5f, arrowTo + head)
        lineTo(x, arrowTo)
        lineTo(x + 2.5f, arrowTo + head)
    }
}

private fun PathBuilder.circle(centerX: Float, centerY: Float, radius: Float) {
    moveTo(centerX, centerY - radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, 2 * radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, -2 * radius)
}

/** A dot the size of the stroke: a near-zero line with round caps. */
private fun PathBuilder.dot(x: Float, y: Float) {
    moveTo(x, y)
    lineTo(x + 0.01f, y)
}

private fun PathBuilder.roundedRect(left: Float, top: Float, width: Float, height: Float, radius: Float) {
    val straightWidth = width - 2 * radius
    val straightHeight = height - 2 * radius
    moveTo(left + radius, top)
    horizontalLineToRelative(straightWidth)
    arcToRelative(radius, radius, 0f, false, true, radius, radius)
    verticalLineToRelative(straightHeight)
    arcToRelative(radius, radius, 0f, false, true, -radius, radius)
    horizontalLineToRelative(-straightWidth)
    arcToRelative(radius, radius, 0f, false, true, -radius, -radius)
    verticalLineToRelative(-straightHeight)
    arcToRelative(radius, radius, 0f, false, true, radius, -radius)
    close()
}
