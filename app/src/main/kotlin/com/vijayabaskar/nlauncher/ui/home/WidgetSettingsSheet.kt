package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetFaces
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetShapes
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.home.builtin.plateShape
import com.vijayabaskar.nlauncher.ui.settings.SettingsSheet

/** The shape and face a built-in widget offers, picked from its long-press menu. */
@Composable
internal fun WidgetSettingsSheet(
    widget: PlacedWidget,
    clockFace: ClockFace,
    onShape: (WidgetShape) -> Unit,
    onFace: (WidgetFace) -> Unit,
    onDismiss: () -> Unit,
) {
    val kind = widget.builtinKind ?: return
    val title = stringResource(builtinWidgetLabel(kind))
    val subtitle = stringResource(R.string.builtin_widget_settings_subtitle)
    val sheet = rememberV2SheetState()
    val shapes = BuiltinWidgetShapes.allowed(widget.spanX, widget.spanY)
    val currentShape = BuiltinWidgetShapes.sanitized(widget.shape, widget.spanX, widget.spanY)
    val faces = BuiltinWidgetFaces.sheetFacesFor(kind)
    val currentFace = BuiltinWidgetFaces.effective(kind, widget.face, clockFace)
    val explicitClockFace = widget.face.takeIf { face -> face in BuiltinWidgetFaces.facesFor(BuiltinWidgetKind.Clock) }
    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            V2SheetLayout(title = title, subtitle = subtitle) {
                V2SectionLabelRow(
                    title = stringResource(R.string.builtin_widget_shape),
                    tone = V2SectionTone.Page,
                )
                V2SettingsGroupCard(Modifier.selectableGroup()) {
                    shapes.forEachIndexed { index, shape ->
                        if (index > 0) V2SettingsDivider()
                        V2ChoiceRow(
                            title = stringResource(shapeLabel(shape)),
                            selected = shape == currentShape,
                            onClick = { onShape(shape) },
                            leading = { ShapeSwatch(shape) },
                        )
                    }
                }
                if (faces.size > 1) {
                    V2SectionLabelRow(
                        title = stringResource(R.string.builtin_widget_face),
                        tone = V2SectionTone.Page,
                    )
                    V2SettingsGroupCard(Modifier.selectableGroup()) {
                        faces.forEachIndexed { index, face ->
                            if (index > 0) V2SettingsDivider()
                            val label = if (kind == BuiltinWidgetKind.Clock && face == WidgetFace.Auto) {
                                R.string.builtin_widget_face_follow_home
                            } else {
                                faceLabel(face, clockFace)
                            }
                            val selected = if (kind == BuiltinWidgetKind.Clock) {
                                if (face == WidgetFace.Auto) explicitClockFace == null else explicitClockFace == face
                            } else {
                                face == currentFace
                            }
                            V2ChoiceRow(
                                title = stringResource(label),
                                selected = selected,
                                onClick = { if (!selected) onFace(face) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A small filled preview of a shape's corner, so the outline reads before its name. */
@Composable
private fun ShapeSwatch(shape: WidgetShape) {
    val color = if (shape == WidgetShape.Auto) LauncherTheme.colors.text3 else LauncherTheme.colors.text2
    Box(
        modifier = Modifier
            .size(V2Spacing.pageGlyph)
            .clip(shape.plateShape())
            .background(color),
    )
}

private fun shapeLabel(shape: WidgetShape): Int = when (shape) {
    WidgetShape.Auto -> R.string.builtin_widget_shape_auto
    WidgetShape.RoundedSquare -> R.string.builtin_widget_shape_rounded
    WidgetShape.Circle -> R.string.builtin_widget_shape_circle
    WidgetShape.Pill -> R.string.builtin_widget_shape_pill
}

private fun faceLabel(face: WidgetFace, clockFace: ClockFace): Int = when (face) {
    WidgetFace.MusicPlayer -> R.string.builtin_widget_face_music_player
    WidgetFace.MusicArtwork -> R.string.builtin_widget_face_music_artwork
    WidgetFace.ClockDotDigital -> R.string.settings_home_clock_face_dot
    WidgetFace.ClockDotAnalog -> R.string.settings_home_clock_face_analog
    WidgetFace.ClockMinimal -> R.string.settings_home_clock_face_minimal
    WidgetFace.WeatherNow -> R.string.builtin_widget_face_weather_now
    WidgetFace.WeatherHours -> R.string.builtin_widget_face_weather_hours
    WidgetFace.CalendarAgenda -> R.string.builtin_widget_face_calendar_agenda
    WidgetFace.CalendarDate -> R.string.builtin_widget_face_calendar_date
    WidgetFace.Auto -> when (clockFace) {
        ClockFace.DotDigital -> R.string.settings_home_clock_face_dot
        ClockFace.DotAnalog -> R.string.settings_home_clock_face_analog
        ClockFace.Minimal -> R.string.settings_home_clock_face_minimal
    }
}
