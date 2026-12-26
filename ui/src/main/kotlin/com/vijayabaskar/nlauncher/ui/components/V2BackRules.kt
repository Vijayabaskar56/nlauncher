package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.abs

/** Which edge a Back swipe came in from. The surface it takes away moves on ahead of the finger, to the other side. */
enum class V2BackEdge(internal val direction: Float) { Left(1f), Right(-1f) }

/** Where a surface that Back takes away is drawn: its scale about its centre, how far it is off its place, and how round it is. */
data class V2BackCardPose(
    val scale: Float,
    val offsetXPx: Float,
    val offsetYPx: Float,
    /** Its corners as a share of a dialog's. */
    val cornerShare: Float,
)

/** How the page a Back swipe brings back is drawn behind that surface. */
data class V2BackBeneathPose(
    val scale: Float,
    /** Shares of the most it is dimmed and blurred. */
    val dimShare: Float,
    val blurShare: Float,
)

/**
 * How far a surface has given way at [progress] of a Back swipe: quickly at first, so that a short
 * swipe already shows what Back does, then ever less.
 */
fun v2BackEase(progress: Float): Float {
    val left = 1f - progress.coerceIn(0f, 1f)
    return 1f - left * left
}

/** [progress] of a swipe that caught its surface at [caughtAt], still on its way back from the last one: it goes on from there. */
fun v2BackCaughtProgress(caughtAt: Float, progress: Float): Float =
    caughtAt + (1f - caughtAt) * progress.coerceIn(0f, 1f)

/** The scale of a surface at [progress] of a Back swipe. */
fun v2BackScale(progress: Float): Float = 1f - BackShrink * v2BackEase(progress)

/** How far a finger that moved [dragPx] up or down takes a surface [heightPx] tall with it, giving less the further it goes. */
fun v2BackVerticalOffset(dragPx: Float, heightPx: Float): Float {
    if (heightPx <= 0f) return 0f
    val dragged = dragPx / heightPx
    return heightPx * MaxVerticalShare * dragged * VerticalGive / (1f + abs(dragged) * VerticalGive)
}

/**
 * A page [widthPx] by [heightPx] at [progress] of a Back swipe from [edge], whose finger has moved
 * [dragPx] up or down. [away] is how far it has gone since it was let go of: 1 is off the screen.
 */
fun v2BackCardPose(
    progress: Float,
    away: Float,
    edge: V2BackEdge,
    dragPx: Float,
    widthPx: Float,
    heightPx: Float,
): V2BackCardPose {
    val given = v2BackEase(progress)
    val heldXPx = edge.direction * widthPx * HeldShift * given
    val goneXPx = edge.direction * widthPx
    return V2BackCardPose(
        scale = v2BackScale(progress),
        offsetXPx = heldXPx + (goneXPx - heldXPx) * away.coerceIn(0f, 1f),
        offsetYPx = v2BackVerticalOffset(dragPx, heightPx) * given,
        cornerShare = given,
    )
}

/**
 * The page behind it. The finger brings it forward and lights it part of the way, and letting go does
 * the rest. Its blur holds until then: a new radius on every move of the finger is costly to draw.
 */
fun v2BackBeneathPose(progress: Float, away: Float): V2BackBeneathPose {
    val gone = away.coerceIn(0f, 1f)
    val held = HeldReveal * v2BackEase(progress)
    val covered = 1f - (held + (1f - held) * gone)
    return V2BackBeneathPose(scale = 1f - BeneathShrink * covered, dimShare = covered, blurShare = 1f - gone)
}

/** What a whole swipe takes off a surface's size. */
private const val BackShrink = 0.1f

/** How far to the side a whole swipe takes a page, as a share of its width. */
private const val HeldShift = 0.12f

/** The furthest a page follows the finger up or down, as a share of its height. */
private const val MaxVerticalShare = 0.08f

/** How readily it follows at first. */
private const val VerticalGive = 3f

/** How much smaller the page behind is drawn while it is covered. */
private const val BeneathShrink = 0.05f

/** How much of the way forward the page behind comes under the finger. */
private const val HeldReveal = 0.4f
