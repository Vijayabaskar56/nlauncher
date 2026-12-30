package com.vijayabaskar.nlauncher.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherColors
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.inSheet

private const val DarkMenuDim = 0.6f
private const val LightMenuDim = 0.32f

/** Over a blurred page, which already parts the menu from it. */
private const val DarkBlurredMenuDim = 0.4f
private const val LightBlurredMenuDim = 0.16f

/**
 * A menu's colours: its plate is `tile` and what lies on the plate `tile2`. They are a sheet's, one
 * step up in dark mode, so a menu stands off the page and its cards without an outline.
 */
@Composable
fun menuColors(): LauncherColors {
    val colors = LauncherTheme.colors
    return remember(colors) { colors.inSheet() }
}

/** The dim behind a menu that covers Home. */
@Composable
fun menuDimColor(): Color = with(LauncherTheme.colors) { scrim.copy(alpha = if (isDark) DarkMenuDim else LightMenuDim) }

/** The dim behind a menu whose page blurs: lighter than [menuDimColor], which stands in for the blur where there is none. */
@Composable
internal fun menuBackdropDimColor(): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return menuDimColor()
    return with(LauncherTheme.colors) { scrim.copy(alpha = if (isDark) DarkBlurredMenuDim else LightBlurredMenuDim) }
}

/** A menu's plate in [shape], with a soft shadow at [elevation] where nothing dims the page behind it. */
@Composable
fun Modifier.v2MenuPlate(shape: Shape, elevation: Dp = 0.dp): Modifier = this
    .shadow(elevation, shape, clip = false)
    .clip(shape)
    .background(menuColors().tile)

/**
 * One choice of a menu of stacked pills: a full-width pill with its glyph at the start and its
 * label in the middle. Stack them [V2Spacing.menuPillGap] apart.
 */
@Composable
fun V2MenuPill(
    label: String,
    glyph: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = modifier
            .fillMaxWidth()
            .v2PressScale(enabled = enabled)
            .v2MenuPlate(shape)
            .clickable(
                interactionSource = null,
                indication = V2FocusRing(shape),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = V2Spacing.menuPillHeight)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(glyph, V2Spacing.leadingGlyph, colors.text, Modifier.align(Alignment.CenterStart))
        Text(
            text = label,
            style = LauncherTheme.typography.heading,
            color = colors.text,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = V2Spacing.leadingGlyph + V2Spacing.popupMenuItemGap),
        )
    }
}
