package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.selectionIndication

/** How long the Undo pill stays after a removal. */
internal const val UndoWindowMs = 4_000L

/** What Undo can do with a removal. */
internal enum class UndoOutcome { Restore, NoRoom }

/**
 * Whether [pending] can come back onto [latest]. While the item is still on [latest], the
 * removal's own write has not landed yet; the restore queued after it brings the item back, so
 * that is [UndoOutcome.Restore] too. Freeing the widget's id there would leave it dead.
 */
internal fun undoOutcome(latest: HomeSettings, pending: PendingUndo): UndoOutcome {
    val tile = pending.tile
    val widget = pending.widget
    val stillThere = when {
        tile != null -> latest.tiles.orEmpty().any { placed ->
            placed.kind == tile.kind && placed.appId == tile.appId && placed.folder?.id == tile.folder?.id
        }
        widget != null -> latest.widgets.any { placed -> placed.appWidgetId == widget.appWidgetId }
        else -> return UndoOutcome.NoRoom
    }
    if (stillThere) return UndoOutcome.Restore
    val restored = when {
        tile != null -> HomeGrid.restoringTile(latest, tile)
        widget != null -> HomeGrid.restoringWidget(latest, widget)
        else -> latest
    }
    return if (restored == latest) UndoOutcome.NoRoom else UndoOutcome.Restore
}

/** How small a removed item shrinks to while it fades out. */
private const val RemovedScale = 0.6f

/** What a removal took off Home, kept for Undo until the window closes. */
internal class PendingUndo(
    val label: String,
    val tile: HomeTile?,
    val widget: PlacedWidget?,
    val sequence: Int,
)

/**
 * Items on their way out after a remove badge or menu tap: each springs smaller and fades before
 * the grid drops it. The grid is fixed, so nothing reflows into the freed cell. Progress is read
 * only in graphics layers.
 */
@Stable
internal class HomeRemovals {
    private val progress = mutableStateMapOf<HomeItemKey, Animatable<Float, AnimationVector1D>>()

    operator fun contains(key: HomeItemKey): Boolean = key in progress

    /** 0f in place, 1f gone. */
    fun fraction(key: HomeItemKey): Float = progress[key]?.value ?: 0f

    suspend fun animateOut(key: HomeItemKey) {
        val animatable = Animatable(0f)
        progress[key] = animatable
        try {
            animatable.animateTo(1f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))
        } finally {
            progress.remove(key)
        }
    }
}

/** Shrinks and fades an item by its removal progress. */
internal fun Modifier.removalLayer(fraction: () -> Float): Modifier = graphicsLayer {
    val f = fraction().coerceIn(0f, 1f)
    if (f > 0f) {
        val scale = 1f - (1f - RemovedScale) * f
        scaleX = scale
        scaleY = scale
        alpha = 1f - f
    }
}

/**
 * Home's message pill, opaque so it reads on any wallpaper: "Removed Chrome · Undo" with its
 * [actionLabel], or a notice such as "Added to Home" with none. HomeScreen places it. While it
 * leaves it keeps showing the last message, so the text does not vanish before the pill.
 */
@Composable
internal fun HomeMessagePill(
    message: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    // A plain holder, not state: it only follows [message], whose change recomposes this anyway.
    val last = remember { LastMessage() }
    if (message != null) {
        last.text = message
        last.action = actionLabel
    }
    val action = last.action
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(V2Motion.menuEnterMs, easing = V2Motion.menuEasing)) +
            slideInVertically(tween(V2Motion.menuEnterMs, easing = V2Motion.menuEasing)) { height -> height / 4 },
        exit = fadeOut(tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing)) +
            slideOutVertically(tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing)) { height -> height / 4 },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = HomeMetrics.padH, vertical = HomeMetrics.gap)
                .heightIn(min = V2Spacing.menuItemHeight)
                .clip(shape)
                .glass(shape, solid = true)
                .padding(start = PillTextInset, end = if (action != null) PillActionInset else PillTextInset)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(if (action != null) "home_undo" else "home_notice"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = last.text.orEmpty(),
                style = LauncherTheme.typography.menuItem,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp),
            )
            if (action != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = V2Spacing.touchTarget)
                        .clip(shape)
                        .clickable(
                            interactionSource = null,
                            indication = selectionIndication(),
                            role = Role.Button,
                            onClick = onAction,
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = action,
                        style = LauncherTheme.typography.menuItem,
                        color = colors.text,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private class LastMessage(var text: String? = null, var action: String? = null)

/** The pill's text inset from its rounded ends. */
private val PillTextInset = 18.dp

/** The end inset beside the action, which carries its own padding. */
private val PillActionInset = 6.dp
