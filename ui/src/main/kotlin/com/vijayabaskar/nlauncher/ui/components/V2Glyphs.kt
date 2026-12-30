package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The 24-unit grid every glyph is drawn on. */
private const val GLYPH_GRID = 24f

/** The one stroke every glyph has, on its 24-unit grid. Lucide draws at 2; 1.5 sits with the launcher's thin type. */
const val V2_GLYPH_STROKE = 1.5f

/**
 * Every glyph the launcher, its settings and Notes draw, from one source: Lucide 1.96.0
 * (https://lucide.dev), under the ISC licence in the launcher's `assets/licenses/icons-lucide-ISC.txt`.
 *
 * One set keeps one weight, one corner and one optical size, so a screen never draws its own. To add
 * a glyph, copy the `d` of each path from the icon's SVG. A circle or a rounded rectangle becomes a
 * path of arcs, and a dot of radius 1 takes 0.75, which this stroke fills.
 *
 * `GlyphSheetScreenshotTest` draws them all, and `GlyphSetTest` fails on a glyph from anywhere else.
 */
object V2Glyphs {
    // Status and hardware
    val Signal: ImageVector by lucide("signal", "M2 20h.01", "M7 20v-4", "M12 20v-8", "M17 20V8", "M22 4v16")
    val Wifi: ImageVector by lucide(
        "wifi",
        "M12 20h.01",
        "M2 8.82a15 15 0 0 1 20 0",
        "M5 12.859a10 10 0 0 1 14 0",
        "M8.5 16.429a5 5 0 0 1 7 0",
    )
    val Battery: ImageVector by lucide(
        "battery-medium",
        "M10 14v-4",
        "M22 14v-4",
        "M6 14v-4",
        "M4 6h12a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
    )
    val Charging: ImageVector by lucide(
        "battery-charging",
        "m11 7-3 5h4l-3 5",
        "M14.856 6H16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.935",
        "M22 14v-4",
        "M5.14 18H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h2.936",
    )
    val Bolt: ImageVector by lucide(
        "zap",
        "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z",
    )
    val Bluetooth: ImageVector by lucide("bluetooth", "m7 7 10 10-5 5V2l5 5L7 17")
    val Smartphone: ImageVector by lucide(
        "smartphone",
        "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z",
        "M12 18h.01",
    )
    val Storage: ImageVector by lucide(
        "database",
        "M3 5a9 3 0 1 0 18 0a9 3 0 1 0 -18 0",
        "M3 5v14a9 3 0 0 0 18 0V5",
        "M3 12a9 3 0 0 0 18 0",
    )
    val Sound: ImageVector by lucide(
        "volume-2",
        "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
        "M16 9a5 5 0 0 1 0 6",
        "M19.364 18.364a9 9 0 0 0 0-12.728",
    )
    val Power: ImageVector by lucide("power", "M12 2v10", "M18.4 6.6a9 9 0 1 1-12.77.04")
    val Mic: ImageVector by lucide(
        "mic",
        "M12 19v3",
        "M19 10v2a7 7 0 0 1-14 0v-2",
        "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z",
    )
    val Flashlight: ImageVector by lucide(
        "flashlight",
        "M12 13v1",
        "M17 2a1 1 0 0 1 1 1v4a3 3 0 0 1-.6 1.8l-.6.8A4 4 0 0 0 16 12v8a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-8a4 4 0 0 0-.8-2.4l-.6-.8A3 3 0 0 1 6 7V3a1 1 0 0 1 1-1z",
        "M6 6h12",
    )
    val Camera: ImageVector by lucide(
        "camera",
        "M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z",
        "M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Thermometer: ImageVector by lucide("thermometer", "M14 4v10.54a4 4 0 1 1-4 0V4a2 2 0 0 1 4 0")

    // Moving around
    val ArrowLeft: ImageVector by lucide("arrow-left", "m12 19-7-7 7-7", "M19 12H5", autoMirror = true)
    val ArrowRight: ImageVector by lucide("arrow-right", "M5 12h14", "m12 5 7 7-7 7", autoMirror = true)
    val ArrowUp: ImageVector by lucide("arrow-up", "m5 12 7-7 7 7", "M12 19V5")
    val ArrowDown: ImageVector by lucide("arrow-down", "M12 5v14", "m19 12-7 7-7-7")
    val ArrowUpRight: ImageVector by lucide("arrow-up-right", "M7 7h10v10", "M7 17 17 7")
    val ChevronRight: ImageVector by lucide("chevron-right", "m9 18 6-6-6-6", autoMirror = true)
    val Return: ImageVector by lucide("corner-down-left", "M20 4v7a4 4 0 0 1-4 4H4", "m9 10-5 5 5 5")
    val Shift: ImageVector by lucide(
        "arrow-big-up",
        "M9 19a1 1 0 0 0 1 1h4a1 1 0 0 0 1-1v-6a1 1 0 0 1 1-1h3.293a.707.707 0 0 0 .5-1.207l-7.086-7.086a1 1 0 0 0-1.414 0l-7.086 7.086a.707.707 0 0 0 .5 1.207H8a1 1 0 0 1 1 1z",
    )
    val Backspace: ImageVector by lucide(
        "delete",
        "M10 5a2 2 0 0 0-1.344.519l-6.328 5.74a1 1 0 0 0 0 1.481l6.328 5.741A2 2 0 0 0 10 19h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2z",
        "m12 9 6 6",
        "m18 9-6 6",
    )
    val DragHandle: ImageVector by lucide(
        "grip-vertical",
        "M8.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M8.25 5a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M8.25 19a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M14.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M14.25 5a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M14.25 19a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
    )
    val MoreDots: ImageVector by lucide(
        "ellipsis",
        "M11.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M18.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M4.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
    )
    val MoreVertical: ImageVector by lucide(
        "ellipsis-vertical",
        "M11.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M11.25 5a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
        "M11.25 19a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0",
    )
    val Menu: ImageVector by lucide(
        "square-menu",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M7 8h10",
        "M7 12h10",
        "M7 16h10",
    )
    val Recents: ImageVector by lucide(
        "gallery-vertical-end",
        "M7 2h10",
        "M5 6h14",
        "M5 10h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
    )

    // Doing something
    val Search: ImageVector by lucide("search", "m21 21-4.34-4.34", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0")
    val Close: ImageVector by lucide("x", "M18 6 6 18", "m6 6 12 12")
    val Plus: ImageVector by lucide("plus", "M5 12h14", "M12 5v14")
    val Remove: ImageVector by lucide("minus", "M5 12h14")
    val CircleMinus: ImageVector by lucide("circle-minus", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M8 12h8")
    val Check: ImageVector by lucide("check", "M20 6 9 17l-5-5")
    val Copy: ImageVector by lucide(
        "copy",
        "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
    )
    val Duplicate: ImageVector by lucide(
        "copy-plus",
        "M15 12L15 18",
        "M12 15L18 15",
        "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
    )
    val Paste: ImageVector by lucide(
        "clipboard-paste",
        "M12 14h8",
        "M16 4h2a2 2 0 0 1 2 2v2.37",
        "m17 17 3-3-3-3",
        "M8 4H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-.37",
        "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z",
    )
    val Edit: ImageVector by lucide(
        "pencil",
        "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
        "m15 5 4 4",
    )
    val Trash: ImageVector by lucide(
        "trash-2",
        "M10 11v6",
        "M14 11v6",
        "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
        "M3 6h18",
        "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
    )
    val Send: ImageVector by lucide(
        "send",
        "M10.03 15.76a3 3 0 0 0-1.8-1.8l-5.71-2.08a1 1 0 0 1 .1-1.8l17-7a1 1 0 0 1 1.3 1.3l-7 17a1 1 0 0 1-1.86-.04z",
        "M20.7 3.3 9.34 14.66",
    )
    val Share: ImageVector by lucide(
        "share-2",
        "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M8.59 13.51L15.42 17.49",
        "M15.41 6.51L8.59 10.49",
    )
    val Shortcut: ImageVector by lucide(
        "square-arrow-out-up-right",
        "M21 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h6",
        "m21 3-9 9",
        "M15 3h6v6",
    )
    val Link: ImageVector by lucide(
        "link",
        "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13",
        "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11",
        "m9 15 6-6",
    )
    val Upload: ImageVector by lucide("upload", "M12 3v12", "m17 8-5-5-5 5", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
    val Download: ImageVector by lucide("download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5")
    val CloudUpload: ImageVector by lucide(
        "cloud-upload",
        "M12 13v8",
        "M5 16.75A7 7 0 1 1 15.71 9h1.79a4.5 4.5 0 0 1 1.5 8.742",
        "m9 16 3-3 3 3",
    )
    val Reset: ImageVector by lucide("rotate-ccw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5")
    val Undo: ImageVector by lucide(
        "undo-2",
        "M9 14 4 9l5-5",
        "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11",
        autoMirror = true,
    )
    val Redo: ImageVector by lucide("redo-2", "m15 14 5-5-5-5", "M20 9H9.5A5.5 5.5 0 0 0 4 14.5 5.5 5.5 0 0 0 9.5 20H13", autoMirror = true)
    val Pin: ImageVector by lucide(
        "pin",
        "M12 17v5",
        "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z",
    )
    val Unpin: ImageVector by lucide(
        "pin-off",
        "M12 17v5",
        "M15 9.34V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H7.89",
        "m2 2 20 20",
        "M9 9v1.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h11",
    )
    val Star: ImageVector by lucide(
        "star",
        "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z",
    )
    val StarOff: ImageVector by lucide(
        "star-off",
        "m10.344 4.688 1.181-2.393a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.237 3.152",
        "m17.945 17.945.43 2.505a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a8 8 0 0 0 .4-.099",
        "m2 2 20 20",
    )
    val Eye: ImageVector by lucide(
        "eye",
        "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val EyeOff: ImageVector by lucide(
        "eye-off",
        "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49",
        "M14.084 14.158a3 3 0 0 1-4.242-4.242",
        "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143",
        "m2 2 20 20",
    )
    val Lock: ImageVector by lucide(
        "lock",
        "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z",
        "M7 11V7a5 5 0 0 1 10 0v4",
    )
    val Resize: ImageVector by lucide(
        "scaling",
        "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
        "M14 15H9v-5",
        "M16 3h5v5",
        "M21 3 9 15",
    )
    val Scan: ImageVector by lucide(
        "scan-line",
        "M3 7V5a2 2 0 0 1 2-2h2",
        "M17 3h2a2 2 0 0 1 2 2v2",
        "M21 17v2a2 2 0 0 1-2 2h-2",
        "M7 21H5a2 2 0 0 1-2-2v-2",
        "M7 12h10",
    )
    val None: ImageVector by lucide("ban", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M4.929 4.929 19.07 19.071")
    val Convert: ImageVector by lucide("arrow-left-right", "M8 3 4 7l4 4", "M4 7h16", "m16 21 4-4-4-4", "M20 17H4")

    // Playing
    val Play: ImageVector by lucide("play", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z")
    val Pause: ImageVector by lucide(
        "pause",
        "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
        "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
    )
    val Previous: ImageVector by lucide(
        "skip-back",
        "M17.971 4.285A2 2 0 0 1 21 6v12a2 2 0 0 1-3.029 1.715l-9.997-5.998a2 2 0 0 1-.003-3.432z",
        "M3 20V4",
    )
    val Next: ImageVector by lucide(
        "skip-forward",
        "M21 4v16",
        "M6.029 4.285A2 2 0 0 0 3 6v12a2 2 0 0 0 3.029 1.715l9.997-5.998a2 2 0 0 0 .003-3.432z",
    )
    val Music: ImageVector by lucide(
        "music",
        "M21 16V3a1 1 0 0 0-1.28-.96l-10 2.917a1 1 0 0 0-.72.96V19",
        "M15 16a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M3 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Video: ImageVector by lucide(
        "video",
        "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5",
        "M4 6h10a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
    )
    val Podcasts: ImageVector by lucide(
        "podcast",
        "M12 17v4",
        "M18 11a6 6 0 0 0-3-5.197",
        "M2 11a10 10 0 0 1 5-8.662",
        "M22 11a10 10 0 0 0-5-8.662",
        "M6 11a6 6 0 0 1 3-5.197",
        "M9 21h6",
        "M12 9h0a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h0a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z",
    )
    val Chromecast: ImageVector by lucide(
        "cast",
        "M2 8V6a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6",
        "M2 12a9 9 0 0 1 8 8",
        "M2 16a5 5 0 0 1 4 4",
        "M2 20L2.01 20",
    )

    // Lists and layout
    val Grid: ImageVector by lucide(
        "layout-grid",
        "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
    )
    val List: ImageVector by lucide("list", "M3 5h.01", "M3 12h.01", "M3 19h.01", "M8 5h13", "M8 12h13", "M8 19h13")
    val AppsLayout: ImageVector by lucide(
        "layout-list",
        "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M14 4h7",
        "M14 9h7",
        "M14 15h7",
        "M14 20h7",
    )
    val Columns: ImageVector by lucide(
        "columns-3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M9 3v18",
        "M15 3v18",
    )
    val Rows: ImageVector by lucide(
        "rows-3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M21 9H3",
        "M21 15H3",
    )
    val Sort: ImageVector by lucide("arrow-down-wide-narrow", "m3 16 4 4 4-4", "M7 20V4", "M11 4h10", "M11 8h7", "M11 12h4")
    val Filter: ImageVector by lucide(
        "funnel",
        "M10 20a1 1 0 0 0 .553.895l2 1A1 1 0 0 0 14 21v-7a2 2 0 0 1 .517-1.341L21.74 4.67A1 1 0 0 0 21 3H3a1 1 0 0 0-.742 1.67l7.225 7.989A2 2 0 0 1 10 14z",
    )
    val Widgets: ImageVector by lucide(
        "blocks",
        "M10 22V7a1 1 0 0 0-1-1H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5a1 1 0 0 0-1-1H2",
        "M15 2h6a1 1 0 0 1 1 1v6a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-6a1 1 0 0 1 1 -1z",
    )
    val Toggles: ImageVector by lucide(
        "sliders-horizontal",
        "M10 5H3",
        "M12 19H3",
        "M14 3v4",
        "M16 17v4",
        "M21 12h-9",
        "M21 19h-5",
        "M21 5h-7",
        "M8 10v4",
        "M8 12H3",
    )
    val Layers: ImageVector by lucide(
        "layers",
        "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z",
        "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12",
        "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17",
    )
    val StatusBar: ImageVector by lucide(
        "panel-top",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M3 9h18",
    )
    val Browser: ImageVector by lucide(
        "app-window",
        "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z",
        "M14 4v4",
        "M18 4v4",
        "M2 8h20",
    )
    val Terminal: ImageVector by lucide(
        "square-terminal",
        "m7 11 2-2-2-2",
        "M11 13h4",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
    )
    val Keyboard: ImageVector by lucide(
        "keyboard",
        "M10 8h.01",
        "M12 12h.01",
        "M14 8h.01",
        "M16 12h.01",
        "M18 8h.01",
        "M6 8h.01",
        "M7 16h10",
        "M8 12h.01",
        "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z",
    )
    val KeyboardOff: ImageVector by lucide(
        "keyboard-off",
        "M20 4a2 2 0 0 1 2 2",
        "M22 6v10.41",
        "M7 16h9",
        "M9.69 4H20",
        "M14 8h.01",
        "M18 8h.01",
        "m2 2 20 20",
        "M20 20H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2",
        "M6 8h.01",
        "M8 12h.01",
    )
    val SearchTile: ImageVector by lucide(
        "scan-search",
        "M3 7V5a2 2 0 0 1 2-2h2",
        "M17 3h2a2 2 0 0 1 2 2v2",
        "M21 17v2a2 2 0 0 1-2 2h-2",
        "M7 21H5a2 2 0 0 1-2-2v-2",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "m16 16-1.9-1.9",
    )

    // Looks
    val Palette: ImageVector by lucide(
        "palette",
        "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z",
        "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0",
        "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0",
        "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0",
        "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0",
    )
    val Monochrome: ImageVector by lucide("contrast", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 18a6 6 0 0 0 0-12z")
    val ThemedIcons: ImageVector by lucide(
        "paintbrush",
        "m14.622 17.897-10.68-2.913",
        "M18.376 2.622a1 1 0 1 1 3.002 3.002L17.36 9.643a.5.5 0 0 0 0 .707l.944.944a2.41 2.41 0 0 1 0 3.408l-.944.944a.5.5 0 0 1-.707 0L8.354 7.348a.5.5 0 0 1 0-.707l.944-.944a2.41 2.41 0 0 1 3.408 0l.944.944a.5.5 0 0 0 .707 0z",
        "M9 8c-1.804 2.71-3.97 3.46-6.583 3.948a.507.507 0 0 0-.302.819l7.32 8.883a1 1 0 0 0 1.185.204C12.735 20.405 16 16.792 16 15",
    )
    val Moon: ImageVector by lucide(
        "moon",
        "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401",
    )
    val Sun: ImageVector by lucide(
        "sun",
        "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
        "M12 2v2",
        "M12 20v2",
        "m4.93 4.93 1.41 1.41",
        "m17.66 17.66 1.41 1.41",
        "M2 12h2",
        "M20 12h2",
        "m6.34 17.66-1.41 1.41",
        "m19.07 4.93-1.41 1.41",
    )
    val Opacity: ImageVector by lucide("blend", "M8 9a7 7 0 1 0 14 0a7 7 0 1 0 -14 0", "M2 15a7 7 0 1 0 14 0a7 7 0 1 0 -14 0")
    val Blur: ImageVector by lucide(
        "droplet",
        "M12 22a7 7 0 0 0 7-7c0-2-1-3.9-3-5.5s-3.5-4-4-6.5c-.5 2.5-2 4.9-4 6.5S5 13 5 15a7 7 0 0 0 7 7",
    )
    val Dim: ImageVector by lucide("eclipse", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 2a7 7 0 1 0 10 10")
    val CornerRadius: ImageVector by lucide(
        "square-round-corner",
        "M21 11a8 8 0 0 0-8-8",
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
    )
    val IconShape: ImageVector by lucide("squircle", "M12 3c7.2 0 9 1.8 9 9s-1.8 9-9 9-9-1.8-9-9 1.8-9 9-9")
    val IconPack: ImageVector by lucide(
        "package",
        "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z",
        "M12 22V12",
        "M3.29 7 12 12 20.71 7",
        "m7.5 4.27 9 5.15",
    )
    val Caption: ImageVector by lucide(
        "captions",
        "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
        "M7 15h4m4 0h2M7 11h2m4 0h4",
    )
    val TextSize: ImageVector by lucide(
        "a-large-small",
        "m15 16 2.536-7.328a1.02 1.02 1 0 1 1.928 0L22 16",
        "M15.697 14h5.606",
        "m2 16 4.039-9.69a.5.5 0 0 1 .923 0L11 16",
        "M3.304 13h6.392",
    )
    val Typeface: ImageVector by lucide("type", "M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6")
    val Density: ImageVector by lucide(
        "align-vertical-space-around",
        "M9 9h6a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-6a2 2 0 0 1 -2 -2v-2a2 2 0 0 1 2 -2z",
        "M22 20H2",
        "M22 4H2",
    )

    // Gestures
    val Gestures: ImageVector by lucide(
        "pointer",
        "M22 14a8 8 0 0 1-8 8",
        "M18 11v-1a2 2 0 0 0-2-2 2 2 0 0 0-2 2",
        "M14 10V9a2 2 0 0 0-2-2 2 2 0 0 0-2 2v1",
        "M10 9.5V4a2 2 0 0 0-2-2 2 2 0 0 0-2 2v10",
        "M18 11a2 2 0 1 1 4 0v3a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15",
    )
    val SwipeUp: ImageVector by lucide("chevrons-up", "m17 11-5-5-5 5", "m17 18-5-5-5 5")
    val SwipeDown: ImageVector by lucide("chevrons-down", "m7 6 5 5 5-5", "m7 13 5 5 5-5")
    val SwipeLeft: ImageVector by lucide("chevrons-left", "m11 17-5-5 5-5", "m18 17-5-5 5-5")
    val SwipeRight: ImageVector by lucide("chevrons-right", "m6 17 5-5-5-5", "m13 17 5-5-5-5")
    val FromLeftEdge: ImageVector by lucide("arrow-right-from-line", "M3 5v14", "M21 12H7", "m15 18 6-6-6-6")
    val FromRightEdge: ImageVector by lucide("arrow-left-from-line", "m9 6-6 6 6 6", "M3 12h14", "M21 19V5")
    val PinchIn: ImageVector by lucide("minimize-2", "m14 10 7-7", "M20 10h-6V4", "m3 21 7-7", "M4 14h6v6")

    /** Two of Lucide's `arrow-up` side by side, as its `arrow-down-up` sets them: Lucide has no two-finger swipe. */
    val TwoFingersUp: ImageVector by lucide("two-fingers-up", "m3 8 4-4 4 4", "M7 20V4", "m13 8 4-4 4 4", "M17 20V4")

    /** [TwoFingersUp], turned over. */
    val TwoFingersDown: ImageVector by lucide("two-fingers-down", "m3 16 4 4 4-4", "M7 4v16", "m13 16 4 4 4-4", "M17 4v16")

    val DoubleTap: ImageVector by lucide(
        "target",
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
        "M6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0",
        "M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    )
    val LongPress: ImageVector by lucide("circle-dot", "M11.25 12a.75 .75 0 1 0 1.5 0a.75 .75 0 1 0 -1.5 0", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0")

    // People, places and things
    val Home: ImageVector by lucide(
        "house",
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
        "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
    )
    val Settings: ImageVector by lucide(
        "settings",
        "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Info: ImageVector by lucide("info", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 16v-4", "M12 8h.01")
    val Help: ImageVector by lucide(
        "circle-help",
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
        "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3",
        "M12 17h.01",
    )
    val Bell: ImageVector by lucide(
        "bell",
        "M10.268 21a2 2 0 0 0 3.464 0",
        "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326",
    )
    val Badge: ImageVector by lucide(
        "bell-dot",
        "M10.268 21a2 2 0 0 0 3.464 0",
        "M11.68 2.009A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673c-.824-.85-1.678-1.731-2.21-3.348",
        "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Contact: ImageVector by lucide("user", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0")
    val Profiles: ImageVector by lucide(
        "users",
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M16 3.128a4 4 0 0 1 0 7.744",
        "M22 21v-2a4 4 0 0 0-3-3.87",
        "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
    )
    val Work: ImageVector by lucide(
        "briefcase",
        "M16 20V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16",
        "M4 6h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
    )
    val ShieldCheck: ImageVector by lucide(
        "shield-check",
        "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
        "m9 12 2 2 4-4",
    )
    val Mail: ImageVector by lucide(
        "mail",
        "m22 7-8.991 5.727a2 2 0 0 1-2.009 0L2 7",
        "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z",
    )
    val Phone: ImageVector by lucide(
        "phone",
        "M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",
    )
    val Message: ImageVector by lucide(
        "message-square",
        "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z",
    )
    val Chat: ImageVector by lucide(
        "message-square-text",
        "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z",
        "M7 11h10",
        "M7 15h6",
        "M7 7h8",
    )
    val Calendar: ImageVector by lucide(
        "calendar",
        "M8 2v3",
        "M16 2v3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M3 9h18",
    )
    val Clock: ImageVector by lucide("clock", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 6v6l4 2")
    val Timer: ImageVector by lucide("timer", "M10 2L14 2", "M12 14L15 11", "M4 14a8 8 0 1 0 16 0a8 8 0 1 0 -16 0")
    val Tag: ImageVector by lucide(
        "tag",
        "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
        "M7 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0",
    )
    val Folder: ImageVector by lucide(
        "folder",
        "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z",
    )
    val Document: ImageVector by lucide(
        "file-text",
        "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
        "M14 2v5a1 1 0 0 0 1 1h5",
        "M10 9H8",
        "M16 13H8",
        "M16 17H8",
    )
    val Sheet: ImageVector by lucide(
        "sheet",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M3 9L21 9",
        "M3 15L21 15",
        "M9 9L9 21",
        "M15 9L15 21",
    )
    val Note: ImageVector by lucide(
        "sticky-note",
        "M21 9a2.4 2.4 0 0 0-.706-1.706l-3.588-3.588A2.4 2.4 0 0 0 15 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2z",
        "M15 3v5a1 1 0 0 0 1 1h5",
    )
    val Gallery: ImageVector by lucide(
        "image",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
        "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
    )
    val Book: ImageVector by lucide(
        "book-open",
        "M12 5v16",
        "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z",
    )
    val Bulb: ImageVector by lucide(
        "lightbulb",
        "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5",
        "M9 18h6",
        "M10 22h4",
    )
    val Calculator: ImageVector by lucide(
        "calculator",
        "M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z",
        "M8 6L16 6",
        "M16 14L16 18",
        "M16 10h.01",
        "M12 10h.01",
        "M8 10h.01",
        "M12 14h.01",
        "M8 14h.01",
        "M12 18h.01",
        "M8 18h.01",
    )
    val Bank: ImageVector by lucide(
        "landmark",
        "M10 18v-7",
        "M11.119 2.205a2 2 0 0 1 1.762 0l7.84 3.846A.5.5 0 0 1 20.5 7h-17a.5.5 0 0 1-.22-.949z",
        "M14 18v-7",
        "M18 18v-7",
        "M3 22h18",
        "M6 18v-7",
    )
    val Globe: ImageVector by lucide(
        "globe",
        "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
        "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20",
        "M2 12h20",
    )
    val Map: ImageVector by lucide(
        "map",
        "M14.106 5.553a2 2 0 0 0 1.788 0l3.659-1.83A1 1 0 0 1 21 4.619v12.764a1 1 0 0 1-.553.894l-4.553 2.277a2 2 0 0 1-1.788 0l-4.212-2.106a2 2 0 0 0-1.788 0l-3.659 1.83A1 1 0 0 1 3 19.381V6.618a1 1 0 0 1 .553-.894l4.553-2.277a2 2 0 0 1 1.788 0z",
        "M15 5.764v15",
        "M9 3.236v15",
    )
    val Navigation: ImageVector by lucide(
        "navigation",
        "M10.03 15.76a3 3 0 0 0-1.8-1.8l-5.71-2.08a1 1 0 0 1 .1-1.8l17-7a1 1 0 0 1 1.3 1.3l-7 17a1 1 0 0 1-1.86-.04z",
    )
    val Weather: ImageVector by lucide(
        "cloud-sun",
        "M12 2v2",
        "m4.93 4.93 1.41 1.41",
        "M20 12h2",
        "m19.07 4.93-1.41 1.41",
        "M15.947 12.65a4 4 0 0 0-5.925-4.128",
        "M13 22H7a5 5 0 1 1 4.9-6H13a3 3 0 0 1 0 6",
    )
    val Cloud: ImageVector by lucide("cloud", "M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9")
    val Store: ImageVector by lucide(
        "store",
        "M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5",
        "M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244",
        "M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05",
    )
    val Walk: ImageVector by lucide(
        "footprints",
        "M4 16v-2.38C4 11.5 2.97 10.5 3 8c.03-2.72 1.49-6 4.5-6C9.37 2 10 3.8 10 5.5c0 3.11-2 5.66-2 8.68V16a2 2 0 1 1-4 0",
        "M20 20v-2.38c0-2.12 1.03-3.12 1-5.62-.03-2.72-1.49-6-4.5-6C14.63 6 14 7.8 14 9.5c0 3.11 2 5.66 2 8.68V20a2 2 0 1 0 4 0",
        "M16 17h4",
        "M4 13h4",
    )
    val Incognito: ImageVector by lucide(
        "hat-glasses",
        "M14 18a2 2 0 0 0-4 0",
        "m19 11-2.11-6.657a2 2 0 0 0-2.752-1.148l-1.276.61A2 2 0 0 1 12 4H8.5a2 2 0 0 0-1.925 1.456L5 11",
        "M2 11h20",
        "M14 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M4 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    )
    val Chess: ImageVector by lucide(
        "chess-rook",
        "M5 20a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v1a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1z",
        "M10 2v2",
        "M14 2v2",
        "m17 18-1-9",
        "M6 2v5a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V2",
        "M6 4h12",
        "m7 18 1-9",
    )

    // Writing
    val Heading: ImageVector by lucide("heading", "M18 20V4", "M6 12h12", "M6 20V4")
    val InlineCode: ImageVector by lucide("code", "m16 18 6-6-6-6", "m8 6-6 6 6 6")
    val Quote: ImageVector by lucide("text-quote", "M17 5H3", "M21 12H8", "M21 19H8", "M3 12v7")
    val NumberedList: ImageVector by lucide(
        "list-ordered",
        "M11 5h10",
        "M11 12h10",
        "M11 19h10",
        "M4 4h1v5",
        "M4 9h2",
        "M6.5 20H3.4c0-1 2.6-1.925 2.6-3.5a1.5 1.5 0 0 0-2.6-1.02",
    )
    val TaskList: ImageVector by lucide(
        "list-todo",
        "M13 5h8",
        "M13 12h8",
        "M13 19h8",
        "m3 17 2 2 4-4",
        "M4 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z",
    )
}

/** One Lucide icon by its [name] there, as the `d` of each of its [paths]. */
private fun lucide(name: String, vararg paths: String, autoMirror: Boolean = false): Lazy<ImageVector> =
    LineGlyph(name, paths, autoMirror)

/**
 * A line glyph, built the first time it is drawn: the set is over a hundred, and Home needs a few.
 * Composition is the only reader, so it takes no lock.
 */
private class LineGlyph(
    private val name: String,
    private val paths: Array<out String>,
    private val autoMirror: Boolean,
) : Lazy<ImageVector> {
    private var built: ImageVector? = null

    override val value: ImageVector
        get() = built ?: build().also { vector -> built = vector }

    override fun isInitialized(): Boolean = built != null

    private fun build(): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = GLYPH_GRID.dp,
            defaultHeight = GLYPH_GRID.dp,
            viewportWidth = GLYPH_GRID,
            viewportHeight = GLYPH_GRID,
            autoMirror = autoMirror,
        ).apply {
            paths.forEach { path ->
                addPath(
                    pathData = addPathNodes(path),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = V2_GLYPH_STROKE,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}

/** Draws one of the [V2Glyphs] in [tint]. */
@Composable
fun V2Icon(vector: ImageVector, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Icon(
        imageVector = vector,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** The glyph's lines on its 24-unit grid, for a text span, which draws on an Android canvas. */
fun ImageVector.toAndroidPath(): android.graphics.Path = android.graphics.Path().also { whole ->
    // One at a time: a path that opens with a relative move would start where the last one ended.
    root.filterIsInstance<VectorPath>().forEach { line ->
        whole.addPath(PathParser().addPathNodes(line.pathData).toPath().asAndroidPath())
    }
}
