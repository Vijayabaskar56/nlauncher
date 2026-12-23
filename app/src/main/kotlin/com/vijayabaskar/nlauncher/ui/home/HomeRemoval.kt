package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.util.lerp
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
 * A removal the pill can still undo: of a [tile], a [widget] or a folder's [member]. Home is
 * written on the tap; this keeps what it takes to put the item back where it was.
 */
internal class PendingUndo(
    val label: String,
    val tile: HomeTile?,
    val widget: PlacedWidget?,
    val sequence: Int,
    val member: RemovedMember? = null,
) {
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

/** How long an item that has left stays hidden, for the write that takes it off Home to land. */
private const val WriteGraceMs = 600L

/**
 * Items coming to or leaving Home. One that leaves is gone on the tap: it is neither drawn nor
 * touched while the write that drops it is on its way. One that is [expected] fades in from a
 * little small once the write that adds it has reached Home. No item stays hidden: every motion
 * ends by handing the item back whole.
 */
@Stable
internal class HomeItemMotions {
    private class Motion(val leaving: Boolean) {
        val presence = Animatable(0f)
    }

    private val motions = mutableStateMapOf<HomeItemKey, Motion>()

    /** An item that is being written to Home, held at its first frame until it is there. */
    var expected by mutableStateOf<HomeItemKey?>(null)
        private set

    fun isLeaving(key: HomeItemKey): Boolean = motions[key]?.leaving == true

    /** How far [key] has arrived, from 0 to 1. Read it only while placing or drawing. */
    fun presence(key: HomeItemKey): Float = motions[key]?.presence?.value ?: 1f

    /** Hides [key] at once, for as long as the write that removes it may take. */
    fun leave(key: HomeItemKey, scope: CoroutineScope) {
        val motion = Motion(leaving = true)
        motions[key] = motion
        if (expected == key) expected = null
        scope.launch {
            delay(WriteGraceMs)
            release(key, motion)
        }
    }

    /** Announces an item before the write that adds it: a new folder, or a removed item coming back. */
    fun expect(key: HomeItemKey) {
        expected?.let(motions::remove)
        motions[key] = Motion(leaving = false)
        expected = key
    }

    /** Plays the arrival of the [expected] item, now that Home shows it. */
    suspend fun arrive(animated: Boolean) {
        val key = expected ?: return
        expected = null
        val motion = motions[key] ?: return
        try {
            if (animated) motion.presence.animateTo(1f, V2Motion.enter())
        } finally {
            release(key, motion)
        }
    }

    /** Ends [motion] unless a newer one has taken [key] over. */
    private fun release(key: HomeItemKey, motion: Motion) {
        if (motions[key] === motion) motions.remove(key)
    }
}

/** Fades an arriving item in from a little small, and takes one that has left out of the page. */
internal fun Modifier.itemMotion(motions: HomeItemMotions?, key: HomeItemKey): Modifier =
    if (motions == null) {
        this
    } else {
        layout { measurable, constraints ->
            val item = measurable.measure(constraints)
            layout(item.width, item.height) {
                // An item that is not placed takes no touch, and TalkBack passes it by.
                if (!motions.isLeaving(key)) {
                    item.placeWithLayer(0, 0) {
                        val presence = motions.presence(key)
                        val scale = lerp(V2Motion.startScale, 1f, presence)
                        scaleX = scale
                        scaleY = scale
                        alpha = presence
                    }
                }
            }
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
