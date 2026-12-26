package com.vijayabaskar.nlauncher.ui.home

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2BackEase
import com.vijayabaskar.nlauncher.ui.components.v2FolderGrid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * How far a folder is open: 0 is its tile on Home, 1 its card at rest. One number drives the plate,
 * every icon, the scrim and the blur, so a folder can turn round half way from wherever it is.
 *
 * While [standsFor] a folder, its card is drawn and its tile's icon is not: the two trade places in
 * one frame. Read [fraction] only while drawing.
 *
 * A finger can hold it anywhere on the way with [seek]; [open] and [close] go on from there.
 * [FolderBackHandler] does that for a Back swipe.
 */
@Stable
internal class FolderMotion(openFolderId: String?) {
    private val progress = Animatable(if (openFolderId != null) 1f else 0f)

    /** The folder whose card stands in for its tile, until it is all the way back in it. */
    var folderId by mutableStateOf(openFolderId)
        private set

    val fraction: Float get() = if (folderId == null) 0f else progress.value.coerceIn(0f, 1f)

    /** Where a finger last held it, until it is open again. */
    private var heldAt = 1f

    /**
     * [fraction] for what a finger does not thin out, and only goes once it lets go: the blur, whose
     * radius is costly to change on every move, and a card with no tile to go back to.
     */
    val presence: Float
        get() {
            val at = fraction
            return when {
                folderId == null -> 0f
                at >= heldAt -> 1f
                else -> at / heldAt
            }
        }

    // Not state: read while drawing, where the frame that moves a tile also draws it again.
    private val tiles = HashMap<String, LayoutCoordinates>()

    fun standsFor(id: String): Boolean = folderId == id

    /** Springs folder [id] open, from its tile or from wherever it had got to. */
    suspend fun open(id: String, animated: Boolean) {
        if (folderId != id) {
            progress.snapTo(0f)
            heldAt = 1f
            folderId = id
        }
        if (animated) progress.animateTo(1f, V2Motion.expand()) else progress.snapTo(1f)
        heldAt = 1f
    }

    /** Springs the folder back into its tile. */
    suspend fun close(animated: Boolean) {
        if (folderId == null) return
        if (animated) progress.animateTo(0f, V2Motion.expand())
        folderId = null
    }

    /** Holds the open folder at [fraction], for a finger that drives it. */
    suspend fun seek(fraction: Float) {
        progress.snapTo(fraction.coerceIn(0f, 1f))
        heldAt = progress.value
    }

    /** Puts the tile back at once, for a folder nobody will see close. */
    fun cut() {
        folderId = null
    }

    /** Says where folder [id]'s plate is on Home, the dock included. */
    fun onTilePlaced(id: String, plate: LayoutCoordinates) {
        tiles[id] = plate
    }

    /** Folder [id]'s plate as it is drawn now, in window pixels; null when it is not on screen. */
    fun plateOf(id: String): Rect? {
        val plate = tiles[id]?.takeIf { tile -> tile.isAttached } ?: return null
        val bounds = plate.itemPlace().bounds
        val root = plate.findRootCoordinates()
        val screen = Rect(root.localToWindow(Offset.Zero), root.localToWindow(Offset(root.size.width.toFloat(), root.size.height.toFloat())))
        return bounds.takeIf { screen.contains(bounds.center) }
    }
}

/**
 * How far open a Back swipe at [progress] holds a folder it caught [caughtAt] open. It gives way as
 * every surface under a Back swipe does, but only part of the way to its tile: letting go does the rest.
 */
internal fun folderBackFraction(caughtAt: Float, progress: Float): Float = caughtAt * (1f - HeldGive * v2BackEase(progress))

/** How much of the way to its tile a whole swipe takes a folder. */
private const val HeldGive = 0.4f

/**
 * Back for the open folder: a swipe draws its card toward its tile, and letting go calls [onBack],
 * which closes it from there. Called off, the card springs open again, unless something else closed
 * the folder under the finger: [openFolderId] is then null. With animations off nothing moves before [onBack].
 */
@Composable
internal fun FolderBackHandler(motion: FolderMotion, enabled: Boolean, openFolderId: () -> String?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animationsDisabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentOpenFolderId by rememberUpdatedState(openFolderId)
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled = enabled) { swipe ->
        var caughtAt: Float? = null
        try {
            swipe.collect { event ->
                if (animationsDisabled || currentOpenFolderId() == null) return@collect
                val from = caughtAt ?: motion.fraction.also { fraction -> caughtAt = fraction }
                motion.seek(folderBackFraction(from, event.progress))
            }
        } catch (cancelled: CancellationException) {
            currentOpenFolderId()?.let { id -> scope.launch { motion.open(id, animated = !animationsDisabled) } }
            throw cancelled
        }
        currentOnBack()
    }
}

/** The numbers a folder's tile is drawn with on Home, for its card to start from. */
internal class FolderTileLook(val large: Boolean, val size: Dp, val shape: CornerBasedShape) {
    val grid = v2FolderGrid(folderSize(large), size)
}

internal fun folderSize(large: Boolean): V2FolderSize = if (large) V2FolderSize.TwoByTwo else V2FolderSize.OneByOne

/**
 * How many of [count] apps a folder's tile shows: four when it is small. A [large] one shows nine, or
 * eight with its last slot kept for the mark that says there are more.
 */
internal fun folderPreviewCount(count: Int, large: Boolean): Int = when {
    !large -> count.coerceAtMost(SMALL_FOLDER_SLOTS)
    count > LARGE_FOLDER_SLOTS -> LARGE_FOLDER_SLOTS - 1
    else -> count
}

private const val SMALL_FOLDER_SLOTS = 4
private const val LARGE_FOLDER_SLOTS = 9

/** Words and marks that only the card has: they arrive over the second half of the way. */
private const val DetailStart = 0.5f

/**
 * One folder's card on its way out of its tile. The card is laid out at rest from the first frame, so
 * its apps answer a tap at once; only what is drawn starts on the tile. Everything here is worked out
 * in the card's own pixels, while drawing.
 */
@Stable
internal class FolderCardMotion(private val motion: FolderMotion, private val folderId: String, val look: FolderTileLook) {
    /** The screen the card is drawn on. */
    var surface: LayoutCoordinates? = null

    /**
     * The layer that holds the card and is drawn over the whole [surface]. A closing one is laid out
     * off to the side to let touches through, so places in the window only reach the card by way of it.
     */
    var layer: LayoutCoordinates? = null

    /** The card at rest, moved only by a pull. */
    var card: LayoutCoordinates? = null

    val isDrawn: Boolean get() = motion.standsFor(folderId)
    val fraction: Float get() = motion.fraction
    val presence: Float get() = motion.presence

    /** The share of the way in for [DetailStart]'s late arrivals. */
    val detail: Float get() = ((fraction - DetailStart) / (1f - DetailStart)).coerceIn(0f, 1f)

    /** What is left of a mark that only the tile has: it is gone before [detail] arrives, or with no tile. */
    val tileMark: Float get() = if (plate() == null) 0f else (1f - fraction / DetailStart).coerceIn(0f, 1f)

    /** The tile's plate, or null when it is off screen: then the card has nothing to grow out of. */
    fun plate(): Rect? {
        val here = card?.takeIf { it.isAttached } ?: return null
        val over = layer?.takeIf { it.isAttached } ?: return null
        val screen = surface?.takeIf { it.isAttached } ?: return null
        val plate = motion.plateOf(folderId) ?: return null
        return Rect(here.localPositionOf(over, screen.windowToLocal(plate.topLeft)), plate.size)
    }

    /** With no tile to grow out of, the whole card fades in from a little small, like a menu. */
    fun GraphicsLayerScope.arriveWithoutTile() {
        val progress = fraction
        if (progress == 1f || plate() != null) return
        alpha = presence
        scaleX = popScale(progress)
        scaleY = scaleX
    }

    /**
     * Carries app [index], whose circle rests at [icon] in the card, from its slot on the tile. Apps
     * the tile has no slot for come out of its last one.
     */
    fun GraphicsLayerScope.leaveSlot(index: Int, count: Int, icon: LayoutCoordinates?, rtl: Boolean) {
        val progress = fraction
        if (progress == 1f) return
        val here = card?.takeIf { it.isAttached } ?: return
        val circle = icon?.takeIf { it.isAttached } ?: return
        val plate = plate() ?: return
        // A pressed tile is drawn a little smaller than it is laid out.
        val unit = plate.width / look.size.toPx()
        val slot = look.grid.slotCentre(index.coerceAtMost(look.grid.slots - 1))
        val slotX = slot.x.toPx() * unit
        val rest = here.localPositionOf(circle, Offset(circle.size.width / 2f, circle.size.height / 2f))
        val away = 1f - progress
        translationX = away * ((if (rtl) plate.width - slotX else slotX) - rest.x)
        translationY = away * (slot.y.toPx() * unit - rest.y)
        scaleX = lerp(look.grid.cell.toPx() * unit / circle.size.width, 1f, progress)
        scaleY = scaleX
        if (index >= folderPreviewCount(count, look.large)) alpha = progress
    }

    /** Fades app [index]'s label in under its circle, wherever [leaveSlot] has the circle by then. */
    fun GraphicsLayerScope.labelUnderCircle(index: Int, count: Int, icon: LayoutCoordinates?, rtl: Boolean) {
        leaveSlot(index, count, icon, rtl)
        // A smaller circle ends higher up.
        if (icon != null) translationY -= (1f - scaleY) * icon.size.height / 2f
        scaleX = 1f
        scaleY = 1f
        alpha = detail
    }

    /** Fades the card's top row in, scaled to the width the plate has so far, so nothing in it is cut off. */
    fun GraphicsLayerScope.fitHeader() {
        alpha = detail
        val progress = fraction
        if (progress == 1f) return
        val rest = card?.takeIf { it.isAttached }?.size?.width ?: return
        val plate = plate() ?: return
        val padding = rest - size.width
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = ((lerp(plate.width, rest.toFloat(), progress) - padding) / size.width).coerceAtLeast(0f)
        scaleY = scaleX
    }
}

/** The place of one app in an open folder: [index] of [count], moving with its card's [motion]. */
@Stable
internal class FolderCardPlace(val motion: FolderCardMotion, val index: Int, val count: Int)

/**
 * The card's plate, from the tile's to its own: place, size, corner, fill and edge. What the card
 * holds is moved along with the plate's top corner and cut to it; [FolderCardMotion.leaveSlot] does
 * the rest. Drawing alone moves, so touches still land where things come to rest.
 */
@Composable
internal fun Modifier.folderCardPlate(motion: FolderCardMotion, shape: CornerBasedShape): Modifier {
    val colors = LauncherTheme.colors
    return drawWithCache {
        val outline = Path()
        val rest = Rect(Offset.Zero, size)
        val restCorner = shape.topStart.toPx(size, this)
        val hairline = V2Spacing.hairline.toPx()
        onDrawWithContent {
            if (!motion.isDrawn) return@onDrawWithContent
            val progress = motion.fraction
            val tile = if (progress < 1f) motion.plate() else null
            val frame = if (tile == null) rest else lerp(tile, rest, progress)
            val tileCorner = if (tile == null) restCorner else motion.look.shape.topStart.toPx(tile.size, this)
            // A card with no tile fades in as one piece, so its colours do not change on the way.
            val tint = if (tile == null) 1f else progress
            outline.rewind()
            outline.addRoundRect(RoundRect(frame, CornerRadius(lerp(tileCorner, restCorner, tint))))
            drawPath(outline, lerp(colors.glass, colors.tile, tint))
            clipPath(outline) {
                translate(frame.left, frame.top) { this@onDrawWithContent.drawContent() }
                // Twice as wide and cut to the plate, so the line is a hairline inside its edge.
                drawPath(outline, lerp(colors.glassLine, colors.line, tint), style = Stroke(hairline * 2f))
            }
        }
    }
}
