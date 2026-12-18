package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** A glass remove badge: a white 24 dp circle with a black minus glyph, centred on a tile corner. */
@Composable
internal fun V2RemoveBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val removeLabel = stringResource(R.string.home_remove_tile)
    Box(
        modifier = modifier
            .size(HomeMetrics.removeBadge)
            .clip(CircleShape)
            .background(colors.inverse)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = removeLabel },
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(V2Glyphs.Remove, V2Spacing.iconSmall, colors.onInverse)
    }
}

/** The white 1.5 dp frame around the selected tile in edit mode. */
@Composable
internal fun V2SelectedTileFrame(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.border(HomeMetrics.selectedStroke, LauncherTheme.colors.text, LauncherTheme.shapes.widget),
    )
}

/** The 16 dp resize handle at the selected tile's bottom-right corner in edit mode. */
@Composable
internal fun V2ResizeHandle(modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .size(HomeMetrics.resizeHandle)
            .background(colors.text, CircleShape)
            .border(HomeMetrics.resizeHandleStroke, colors.bg, CircleShape),
    )
}

/** The bottom search pill of Home: resting glass state, whole pill opens Search, trailing menu. */
@Composable
internal fun HomeSearchPill(
    onClick: () -> Unit,
    onOverflowClick: () -> Unit,
    onOverflowAnchor: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openLabel = stringResource(R.string.home_open_search)
    V2AskPill(
        modifier = modifier
            .padding(horizontal = HomeMetrics.padH)
            .v2PressScale(),
        mode = V2AskPillMode.Resting,
        placeholder = stringResource(R.string.home_search_placeholder),
        onOverflowClick = onOverflowClick,
        onOverflowAnchor = onOverflowAnchor,
        onPillClick = onClick,
        contentDescription = openLabel,
    )
}

/**
 * The lifted tile shown under a long-press menu: a 72 dp column with a white selected circle and
 * a white label. [icon] draws inside the circle at 24 dp.
 */
@Composable
internal fun HomeLiftedTile(
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    androidx.compose.foundation.layout.Column(
        modifier = modifier.size(width = HomeMetrics.liftedTileWidth, height = HomeMetrics.liftedTileHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.appCircle)
                .clip(CircleShape)
                .background(colors.inverse),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(HomeMetrics.liftedIcon), contentAlignment = Alignment.Center) { icon(colors.onInverse) }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(HomeMetrics.labelGap))
        androidx.compose.material3.Text(
            text = label,
            style = typography.iconLabel,
            color = colors.text,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Blur radius for the backdrop under a menu or folder: v2-blur-backdrop, 30 dp. */
internal val HomeBackdropBlurRadius = com.vijayabaskar.nlauncher.theme.V2Blur.backdrop.dp

/** Blurs what sits behind a menu or folder when one is open. */
internal fun Modifier.homeBackdropBlur(active: Boolean): Modifier =
    if (active) blur(HomeBackdropBlurRadius) else this
