package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.holds
import com.vijayabaskar.nlauncher.homegrid.shows
import com.vijayabaskar.nlauncher.homegrid.tileKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the Undo pill stays after a removal. */
internal const val UndoWindowMs = V2MessageWindowMs

/** What Undo can do with a removal. */
internal enum class UndoOutcome { Restore, NoRoom }

/**
 * Whether [pending] can come back onto [latest]. While the item is still on [latest], the
 * removal's own write has not landed yet; the restore queued after it brings the item back, so
 * that is [UndoOutcome.Restore] too. Freeing the widget's id there would leave it dead.
 */
internal fun undoOutcome(latest: HomeSettings, pending: PendingUndo): UndoOutcome {
    val key = pending.key ?: return UndoOutcome.NoRoom
    val stillThere = if (pending.member != null) latest.shows(key) else latest.holds(key)
    return if (stillThere || pending.restoredTo(latest) != latest) UndoOutcome.Restore else UndoOutcome.NoRoom
}

/** An app taken out of a folder, with the [folder] tile as it was: without it the folder may dissolve. */
internal data class RemovedMember(val folder: HomeTile, val appId: String)

/**
 * A removal the pill can still undo: of a [tile], a [widget] or a folder's [member]. The pill shows
 * while the item is on its way out, so the write may not have been made yet; Undo then only has to
 * cancel it.
 */
internal class PendingUndo(
    val label: String,
    val tile: HomeTile?,
    val widget: PlacedWidget?,
    val sequence: Int,
    val member: RemovedMember? = null,
) {
    enum class Stage { Leaving, Written, Undone }

    var stage = Stage.Leaving

    val key: HomeItemKey? = when {
        tile != null -> tileKey(tile)
        widget != null -> HomeItemKey.Widget(widget.appWidgetId)
        else -> member?.let { removed -> HomeItemKey.App(removed.appId) }
    }

    /** [home] without the item. */
    fun removedFrom(home: HomeSettings): HomeSettings = when {
        member != null -> member.folder.folder?.let { folder -> HomeGrid.removingFromFolder(home, folder.id, member.appId) } ?: home
        key != null -> HomeGrid.removing(home, key)
        else -> home
    }

    /** [home] with the item back, or [home] itself when nothing has room. */
    fun restoredTo(home: HomeSettings): HomeSettings = when {
        tile != null -> HomeGrid.restoringTile(home, tile)
        widget != null -> HomeGrid.restoringWidget(home, widget)
        member != null -> HomeGrid.restoringToFolder(home, member.folder, member.appId)
        else -> home
    }
}

/** The size a new folder pops up from, over the plate that announced it. */
internal const val NewFolderScale = 0.9f

/** How long an item that has left stays hidden, for the write that takes it off Home to land. */
private const val WriteGraceMs = 600L

/**
 * Items coming to or leaving Home. One that leaves shrinks and fades before the grid drops it; the
 * grid is fixed, so nothing reflows into the freed cell. One that is [expected] pops up once the
 * write that adds it has reached Home. Values are read only in graphics layers, and no item stays
 * hidden: every motion ends by handing the item back at full size.
 */
@Stable
internal class HomeItemMotions {
    private class Motion(scale: Float, alpha: Float) {
        val scale = Animatable(scale)
        val alpha = Animatable(alpha)
        var leaving = false
    }

    private val motions = mutableStateMapOf<HomeItemKey, Motion>()

    /** An item that is being written to Home, held at its first frame until it is there. */
    var expected by mutableStateOf<HomeItemKey?>(null)
        private set

    fun isLeaving(key: HomeItemKey): Boolean = motions[key]?.leaving == true

    fun scale(key: HomeItemKey): Float = motions[key]?.scale?.value ?: 1f

    fun alpha(key: HomeItemKey): Float = motions[key]?.alpha?.value ?: 1f

    /**
     * Shrinks [key] away from wherever it is now, or hides it at once when not [animated], as when
     * its lifted copy went instead. [onGone] writes the removal: at once when nothing animates, and
     * even if [scope] ends half way.
     */
    fun leave(key: HomeItemKey, scope: CoroutineScope, animated: Boolean, onGone: () -> Unit) {
        val motion = if (animated) Motion(scale(key), alpha(key)) else Motion(V2Motion.removeHomeScale, alpha = 0f)
        motion.leaving = true
        motions[key] = motion
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (animated) {
                    coroutineScope {
                        val spec = tween<Float>(V2Motion.removeMs, easing = V2Motion.dragVanishEasing)
                        launch { motion.scale.animateTo(V2Motion.removeHomeScale, spec) }
                        launch { motion.alpha.animateTo(0f, spec) }
                    }
                }
            } finally {
                onGone()
            }
            delay(WriteGraceMs)
            release(key, motion)
        }
    }

    /** Announces an item before the write that adds it: a new folder, already whole, a little small. */
    fun expect(key: HomeItemKey, fromScale: Float) = expect(key, Motion(fromScale, alpha = 1f))

    /** Announces a removed item that comes back, from where its way out had got to. */
    fun expectBack(key: HomeItemKey) = expect(
        key,
        if (isLeaving(key)) Motion(scale(key), alpha(key)) else Motion(V2Motion.removeHomeScale, alpha = 0f),
    )

    private fun expect(key: HomeItemKey, motion: Motion) {
        expected?.let(motions::remove)
        motions[key] = motion
        expected = key
    }

    /** Plays the arrival of the [expected] item, now that Home shows it. */
    suspend fun arrive(animated: Boolean) {
        val key = expected ?: return
        expected = null
        val motion = motions[key] ?: return
        try {
            if (animated) {
                coroutineScope {
                    launch { motion.scale.animateTo(1f, V2Motion.menuScaleSpring) }
                    launch { motion.alpha.animateTo(1f, tween(V2Motion.menuFadeInMs, easing = V2Motion.EaseOut)) }
                }
            }
        } finally {
            release(key, motion)
        }
    }

    /** Ends [motion] unless a newer one has taken [key] over. */
    private fun release(key: HomeItemKey, motion: Motion) {
        if (motions[key] === motion) motions.remove(key)
    }
}

/** Draws an item at the size and opacity its coming or going gives it. */
internal fun Modifier.itemMotion(motions: HomeItemMotions?, key: HomeItemKey): Modifier =
    if (motions == null) {
        this
    } else {
        graphicsLayer {
            scaleX = motions.scale(key)
            scaleY = motions.scale(key)
            alpha = motions.alpha(key)
        }
    }

/**
 * The kit's message pill with Home's margins: "Removed Chrome" with "Undo" as its [actionLabel], or
 * a notice such as "Added to Home" with none. HomeScreen places it.
 */
@Composable
internal fun HomeMessagePill(
    message: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) = V2MessagePill(
    message = message,
    modifier = modifier.padding(horizontal = HomeMetrics.padH, vertical = HomeMetrics.gap),
    actionLabel = actionLabel,
    onAction = onAction,
)
