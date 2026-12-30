package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape

/**
 * The outlines a built-in widget plate may take for a span, and the shape it draws when left on
 * Auto. A shape that does not fit the span falls back to Auto.
 */
object BuiltinWidgetShapes {
    /** Whether [shape] fits a [spanX] x [spanY] cell rectangle. */
    fun fits(shape: WidgetShape, spanX: Int, spanY: Int): Boolean = when (shape) {
        WidgetShape.Auto, WidgetShape.RoundedSquare -> spanX >= 1 && spanY >= 1
        WidgetShape.Circle -> spanX >= 1 && spanX == spanY
        WidgetShape.Pill -> (spanX >= 2 && spanY == 1) || (spanX == 1 && spanY >= 2)
    }

    /** Every shape the widget menu offers for a [spanX] x [spanY] span, in menu order. */
    fun allowed(spanX: Int, spanY: Int): List<WidgetShape> =
        WidgetShape.entries.filter { shape -> fits(shape, spanX, spanY) }

    /** [shape] when it fits the span, else Auto. */
    fun sanitized(shape: WidgetShape, spanX: Int, spanY: Int): WidgetShape =
        if (fits(shape, spanX, spanY)) shape else WidgetShape.Auto

    /** The outline a kind takes on Auto at this span. Weather's square is its dot blob circle. */
    fun defaultShape(kind: BuiltinWidgetKind?, spanX: Int, spanY: Int): WidgetShape = when (kind) {
        BuiltinWidgetKind.Weather -> if (fits(WidgetShape.Circle, spanX, spanY)) WidgetShape.Circle else WidgetShape.RoundedSquare
        else -> WidgetShape.RoundedSquare
    }

    /** The concrete outline drawn for a widget: an explicit fitting shape, else its kind's default. */
    fun resolved(kind: BuiltinWidgetKind?, shape: WidgetShape, spanX: Int, spanY: Int): WidgetShape {
        val kept = sanitized(shape, spanX, spanY)
        return if (kept == WidgetShape.Auto) defaultShape(kind, spanX, spanY) else kept
    }
}

/**
 * The faces each built-in widget can show and the order a tap cycles them in. A widget's stored
 * face follows the kind's default when unset or invalid; the clock follows the clock setting.
 */
object BuiltinWidgetFaces {
    fun facesFor(kind: BuiltinWidgetKind?): List<WidgetFace> = when (kind) {
        BuiltinWidgetKind.Music -> listOf(WidgetFace.MusicPlayer, WidgetFace.MusicArtwork)
        BuiltinWidgetKind.Clock -> listOf(WidgetFace.ClockDotDigital, WidgetFace.ClockDotAnalog, WidgetFace.ClockMinimal)
        BuiltinWidgetKind.Weather -> listOf(WidgetFace.WeatherNow, WidgetFace.WeatherHours)
        BuiltinWidgetKind.Calendar -> listOf(WidgetFace.CalendarAgenda, WidgetFace.CalendarDate)
        BuiltinWidgetKind.Favorites, BuiltinWidgetKind.Notes -> listOf(WidgetFace.Auto)
        null -> emptyList()
    }

    fun clockFaceOf(face: WidgetFace): ClockFace? = when (face) {
        WidgetFace.ClockDotDigital -> ClockFace.DotDigital
        WidgetFace.ClockDotAnalog -> ClockFace.DotAnalog
        WidgetFace.ClockMinimal -> ClockFace.Minimal
        else -> null
    }

    fun faceOf(clockFace: ClockFace): WidgetFace = when (clockFace) {
        ClockFace.DotDigital -> WidgetFace.ClockDotDigital
        ClockFace.DotAnalog -> WidgetFace.ClockDotAnalog
        ClockFace.Minimal -> WidgetFace.ClockMinimal
    }

    /** The face [stored] means for [kind], falling back to [clockDefault] and then the first face. */
    fun effective(kind: BuiltinWidgetKind?, stored: WidgetFace, clockDefault: ClockFace = ClockFace.DotDigital): WidgetFace? {
        val faces = facesFor(kind)
        if (faces.isEmpty()) return null
        if (stored in faces) return stored
        if (kind == BuiltinWidgetKind.Clock) {
            val fromSetting = faceOf(clockDefault)
            if (fromSetting in faces) return fromSetting
        }
        return faces.first()
    }

    /** The face after [stored] in the kind's cycle, wrapping round; null for a kind with no faces. */
    fun next(kind: BuiltinWidgetKind?, stored: WidgetFace, clockDefault: ClockFace = ClockFace.DotDigital): WidgetFace? {
        val faces = facesFor(kind)
        if (faces.isEmpty()) return null
        if (faces.size == 1) return faces.single()
        val current = effective(kind, stored, clockDefault) ?: return null
        return faces[(faces.indexOf(current) + 1) % faces.size]
    }

    fun hasMultiple(kind: BuiltinWidgetKind?): Boolean = facesFor(kind).size > 1

    /** The faces the widget settings sheet offers; the clock also offers Auto, following Home's clock. */
    fun sheetFacesFor(kind: BuiltinWidgetKind?): List<WidgetFace> {
        val faces = facesFor(kind)
        return if (kind == BuiltinWidgetKind.Clock) listOf(WidgetFace.Auto) + faces else faces
    }
}
