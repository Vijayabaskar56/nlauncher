package com.vijayabaskar.nlauncher.icons

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.vijayabaskar.nlauncher.settings.IconShape

// Shared with IconGeometry, which fits legacy icons inside these outlines.
internal const val SQUIRCLE_CORNER_PERCENT = 32
internal const val ROUNDED_SQUARE_CORNER_PERCENT = 22

/**
 * The outline an icon is clipped to. Null for [IconShape.System], which keeps the device's own
 * mask. Icon rendering and shape previews both read this, so they cannot drift apart.
 */
fun IconShape.asComposeShape(): Shape? = when (this) {
    IconShape.System -> null
    IconShape.Circle -> CircleShape
    IconShape.Squircle -> RoundedCornerShape(percent = SQUIRCLE_CORNER_PERCENT)
    IconShape.RoundedSquare -> RoundedCornerShape(percent = ROUNDED_SQUARE_CORNER_PERCENT)
    IconShape.Square -> RectangleShape
}
