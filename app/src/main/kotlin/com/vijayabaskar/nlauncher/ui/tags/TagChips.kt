package com.vijayabaskar.nlauncher.ui.tags

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.V2EditTagsButton
import com.vijayabaskar.nlauncher.ui.components.V2Chip

/** How far the chips fade out at an edge that has more to scroll to: about half a short chip. */
private val ChipFadeEdge = 32.dp

/**
 * The tag chips on the empty Search screen: one line that scrolls sideways, never wrapping, so
 * twenty pinned tags take no more height than two. An edge with chips past it fades out, which
 * says there is more; the edit button stays put at the end.
 */
@Composable
internal fun TagChipsLine(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onEdit: () -> Unit,
    editDescription: String,
    modifier: Modifier = Modifier,
    showEdit: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scrollState, ChipFadeEdge)
                .horizontalScroll(scrollState)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                V2Chip(label = label, selected = index == selectedIndex, onClick = { onSelect(index) })
            }
        }
        if (showEdit) {
            Spacer(Modifier.width(V2Spacing.stackGap))
            V2EditTagsButton(onClick = onEdit, description = editDescription)
        }
    }
}

/** Fades content to transparent at a side with more to scroll to. Put it before the scroll modifier. */
internal fun Modifier.horizontalFadingEdges(state: ScrollState, edge: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edgePx = edge.toPx().coerceAtMost(size.width / 2)
            if (state.canScrollBackward) {
                drawRect(
                    brush = Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = edgePx),
                    size = Size(edgePx, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (state.canScrollForward) {
                val left = size.width - edgePx
                drawRect(
                    brush = Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = left, endX = size.width),
                    topLeft = Offset(left, 0f),
                    size = Size(edgePx, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
