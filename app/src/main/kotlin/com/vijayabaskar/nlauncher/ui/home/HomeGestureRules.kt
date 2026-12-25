package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.ui.Surface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * The decisions behind the home gestures, as plain functions of distances in pixels. No Android or
 * Compose imports, so they run in JVM tests; HomeGestures.kt feeds them touch events.
 */

/**
 * Every number behind Home's swipes, in dp and dp per second. Real fingers are slower and wobblier
 * than injected swipes: they start on a slant, curve, stop before they lift and often cover less
 * than an inch, so each rule below allows for that while staying clear of the page swipe.
 */
internal object HomeGestureTuning {
    /** Vertical travel that fires a swipe up or down while the finger is still moving. */
    const val SwipeDistanceDp = 56f

    /** A shorter swipe still fires on release when it covered at least this much... */
    const val FlickDistanceDp = 24f

    /** ...and left the screen at least this fast, in its own direction. */
    const val FlickVelocityDpPerSec = 400f

    /**
     * How far from vertical a drag may lean, in degrees, and still be a swipe up or down while
     * something else wants it sideways (the pager, or a first- or last-page swipe). Over 45, so a
     * thumb's slanted start is not lost to the pager; a page swipe is rarely steeper than 30.
     */
    const val VerticalLeanDeg = 50f

    /** The lean allowed when nothing wants the drag sideways, such as on the only page. */
    const val LooseVerticalLeanDeg = 68f

    /** How far from horizontal a swipe from a screen edge may lean, in degrees. */
    const val SideLeanDeg = 40f

    /** Sideways travel that fires a first- or last-page swipe or a swipe from an edge. */
    const val SideSwipeDistanceDp = 64f

    /** How far from a screen side a touch may start to be a swipe from that edge. */
    const val EdgeZoneDp = 32f

    /**
     * The height of the band on each side that Android's back gesture leaves to Home while an edge
     * swipe is set. Android honours at most 200 dp per side.
     */
    const val EdgeBandHeightDp = 200f

    /** A pinch fires once the two fingers close to this share of their starting spread. */
    const val PinchCloseRatio = 0.7f

    /** Two fingers fire a swipe once their midpoint travels this far up or down... */
    const val TwoFingerDistanceDp = 56f

    /** ...while their spread stays within this share of the start, so a pinch never reads as one. */
    const val TwoFingerSpreadTolerance = 0.3f

    /** Release speed is measured over this last stretch of the drag. */
    const val VelocityWindowMs = 100L
}

/** Whether the pager could still turn back (to a lower page) or forward from the page showing. */
internal data class PagerRoom(val back: Boolean, val forward: Boolean) {
    companion object {
        val None = PagerRoom(back = false, forward = false)
    }
}

/** What [HomeGestureRecognizer] asks for after one pointer event. */
internal sealed interface GestureStep {
    /** Not decided yet: consume nothing and keep watching. */
    data object Watch : GestureStep

    /** Not a Home gesture: consume nothing and leave the rest of this touch to the pager or a child. */
    data object LetGo : GestureStep

    /** A Home gesture owns this touch: consume the event. */
    data object Own : GestureStep

    /** Owns the touch and runs [gesture] now. */
    data class Fire(val gesture: HomeGesture) : GestureStep

    /** Owns the touch and moves the swipe-up transition to [upwardPx] of finger travel. */
    data class Follow(val upwardPx: Float) : GestureStep

    /**
     * Owns the touch and settles the swipe-up transition, opening Search when [commit], from the
     * finger's speed as it let go: [upwardVelocityPx] a second, negative on the way down.
     */
    data class EndFollow(val commit: Boolean, val upwardVelocityPx: Float) : GestureStep
}

/**
 * Reads one touch on a home page as a Home gesture, from raw pointer samples in pixels and
 * milliseconds. [enabled] names the gestures that do something; one missing never fires and never
 * takes a touch. When [followsSwipeUp], an upward swipe drives the Search transition through
 * [GestureStep.Follow] instead of firing [HomeGesture.SwipeUp] at a threshold.
 *
 * One finger: nothing is decided inside the touch slop. Past it, a start in an edge zone moving
 * inward on a slant under [HomeGestureTuning.SideLeanDeg] is a swipe from that edge. Otherwise a
 * drag within the vertical lean is a swipe up or down, and a sideways one is left to the pager
 * unless the pager has no page that way and a first- or last-page swipe is set. Two fingers: the
 * second down takes over any undecided or unfired swipe (a following swipe-up ends as a cancel), then
 * a closing spread fires a pinch and a travelling midpoint a two-finger swipe.
 */
internal class HomeGestureRecognizer(
    private val enabled: Set<HomeGesture>,
    private val followsSwipeUp: Boolean,
    private val pxPerDp: Float,
    private val touchSlopPx: Float,
    private val widthPx: Float,
    private val heightPx: Float,
    private val pagerRoom: () -> PagerRoom,
) {
    private enum class Phase { Idle, Watching, Vertical, Following, Sideways, TwoFinger, Spent, LetGo }

    private class Track(val startX: Float, val startY: Float) {
        var x = startX
        var y = startY
    }

    private class Sample(val x: Float, val y: Float, val timeMs: Long)

    private val tracks = LinkedHashMap<Long, Track>()
    private val samples = ArrayDeque<Sample>()
    private var phase = Phase.Idle
    private var primary = -1L
    private var sideways: HomeGesture? = null
    private var sidewaysSign = 0f
    private var startSpan = 0f
    private var startMidY = 0f

    private val swipeDistancePx get() = HomeGestureTuning.SwipeDistanceDp * pxPerDp
    private val flickDistancePx get() = HomeGestureTuning.FlickDistanceDp * pxPerDp
    private val flickVelocityPx get() = HomeGestureTuning.FlickVelocityDpPerSec * pxPerDp
    private val multiFingerEnabled
        get() = TWO_FINGER_GESTURES.any { gesture -> gesture in enabled }

    /** Whether a swipe-up is driving the Search transition, so an abandoned touch must cancel it. */
    val isFollowing: Boolean get() = phase == Phase.Following

    /** Whether nothing owns the touch yet, so a child that consumes it may still take it. */
    val isWatching: Boolean get() = phase == Phase.Watching

    fun down(pointer: Long, x: Float, y: Float, timeMs: Long): GestureStep {
        if (tracks.isEmpty() || phase == Phase.Idle) {
            reset()
            primary = pointer
            tracks[pointer] = Track(x, y)
            samples.addLast(Sample(x, y, timeMs))
            phase = Phase.Watching
            return GestureStep.Watch
        }
        return when (phase) {
            Phase.LetGo -> GestureStep.LetGo
            Phase.Spent, Phase.TwoFinger -> GestureStep.Own
            Phase.Watching, Phase.Vertical, Phase.Following, Phase.Sideways -> {
                if (!multiFingerEnabled || tracks.size >= 2) return currentStep()
                val wasFollowing = phase == Phase.Following
                tracks[pointer] = Track(x, y)
                val first = tracks.getValue(primary)
                startSpan = distance(first.x, first.y, x, y)
                startMidY = (first.y + y) / 2f
                phase = Phase.TwoFinger
                if (wasFollowing) GestureStep.EndFollow(commit = false, upwardVelocityPx = 0f) else GestureStep.Own
            }
            Phase.Idle -> GestureStep.Watch
        }
    }

    fun move(pointer: Long, x: Float, y: Float, timeMs: Long): GestureStep {
        val track = tracks[pointer] ?: return currentStep()
        track.x = x
        track.y = y
        if (pointer == primary) addSample(x, y, timeMs)
        return when (phase) {
            Phase.Watching -> classify(track)
            Phase.Vertical -> verticalStep(track.y - track.startY)
            Phase.Following -> GestureStep.Follow(max(0f, track.startY - track.y))
            Phase.Sideways -> sidewaysStep(track)
            Phase.TwoFinger -> twoFingerStep()
            Phase.Spent -> GestureStep.Own
            Phase.LetGo, Phase.Idle -> GestureStep.LetGo
        }
    }

    fun up(pointer: Long, x: Float, y: Float, timeMs: Long): GestureStep {
        val track = tracks[pointer] ?: return currentStep()
        track.x = x
        track.y = y
        if (pointer != primary) {
            // A second finger lifting before a two-finger gesture fired ends it without one.
            if (phase == Phase.TwoFinger) phase = Phase.Spent
            return currentStep()
        }
        addSample(x, y, timeMs)
        val (velocityX, velocityY) = releaseVelocity()
        val step = when (phase) {
            Phase.Watching -> GestureStep.LetGo
            Phase.Vertical -> flickVertical(track.y - track.startY, velocityY)
            Phase.Following -> {
                val commit = SwipeUpRule.shouldCommit(
                    upwardPx = track.startY - track.y,
                    heightPx = heightPx,
                    upwardVelocityPxPerSec = -velocityY,
                    flickVelocityPxPerSec = SwipeUpRule.FlickVelocityDpPerSec * pxPerDp,
                )
                GestureStep.EndFollow(commit, upwardVelocityPx = -velocityY)
            }
            Phase.Sideways -> flickSideways(track, velocityX)
            Phase.TwoFinger, Phase.Spent -> GestureStep.Own
            Phase.LetGo, Phase.Idle -> GestureStep.LetGo
        }
        phase = if (step == GestureStep.LetGo) Phase.LetGo else Phase.Spent
        return step
    }

    private fun reset() {
        tracks.clear()
        samples.clear()
        sideways = null
        sidewaysSign = 0f
        startSpan = 0f
        startMidY = 0f
    }

    private fun currentStep(): GestureStep = when (phase) {
        Phase.Idle, Phase.Watching -> GestureStep.Watch
        Phase.LetGo -> GestureStep.LetGo
        else -> GestureStep.Own
    }

    private fun classify(track: Track): GestureStep {
        val dx = track.x - track.startX
        val dy = track.y - track.startY
        if (hypot(dx, dy) <= touchSlopPx) return GestureStep.Watch
        val leanFromVertical = leanDegrees(across = abs(dx), along = abs(dy))
        val leanFromHorizontal = 90f - leanFromVertical

        val edge = edgeSwipe(track.startX, dx)
        if (edge != null && leanFromHorizontal <= HomeGestureTuning.SideLeanDeg) {
            return startSideways(edge, dx, track)
        }

        val room = pagerRoom()
        val pagerTakes = (dx > 0f && room.back) || (dx < 0f && room.forward)
        val pageEnd = when {
            dx > 0f && !room.back && HomeGesture.EdgeSwipeRight in enabled -> HomeGesture.EdgeSwipeRight
            dx < 0f && !room.forward && HomeGesture.EdgeSwipeLeft in enabled -> HomeGesture.EdgeSwipeLeft
            else -> null
        }
        val sidewaysWanted = pagerTakes || pageEnd != null
        val maxLean = if (sidewaysWanted) HomeGestureTuning.VerticalLeanDeg else HomeGestureTuning.LooseVerticalLeanDeg
        val verticalEnabled = HomeGesture.SwipeUp in enabled || HomeGesture.PullDown in enabled
        if (verticalEnabled && leanFromVertical <= maxLean) {
            if (followsSwipeUp && dy < 0f) {
                phase = Phase.Following
                return GestureStep.Follow(-dy)
            }
            phase = Phase.Vertical
            return verticalStep(dy)
        }
        if (pageEnd != null && leanFromVertical > HomeGestureTuning.VerticalLeanDeg) {
            return startSideways(pageEnd, dx, track)
        }
        phase = Phase.LetGo
        return GestureStep.LetGo
    }

    private fun edgeSwipe(startX: Float, dx: Float): HomeGesture? {
        val zone = HomeGestureTuning.EdgeZoneDp * pxPerDp
        return when {
            startX <= zone && dx > 0f && HomeGesture.SwipeFromLeftEdge in enabled -> HomeGesture.SwipeFromLeftEdge
            startX >= widthPx - zone && dx < 0f && HomeGesture.SwipeFromRightEdge in enabled -> HomeGesture.SwipeFromRightEdge
            else -> null
        }
    }

    private fun startSideways(gesture: HomeGesture, dx: Float, track: Track): GestureStep {
        sideways = gesture
        sidewaysSign = if (dx > 0f) 1f else -1f
        phase = Phase.Sideways
        return sidewaysStep(track)
    }

    private fun verticalStep(dy: Float): GestureStep {
        val gesture = when {
            dy <= -swipeDistancePx && HomeGesture.SwipeUp in enabled -> HomeGesture.SwipeUp
            dy >= swipeDistancePx && HomeGesture.PullDown in enabled -> HomeGesture.PullDown
            else -> return GestureStep.Own
        }
        phase = Phase.Spent
        return GestureStep.Fire(gesture)
    }

    private fun sidewaysStep(track: Track): GestureStep {
        val gesture = sideways ?: return GestureStep.Own
        val along = (track.x - track.startX) * sidewaysSign
        if (along < HomeGestureTuning.SideSwipeDistanceDp * pxPerDp) return GestureStep.Own
        phase = Phase.Spent
        return GestureStep.Fire(gesture)
    }

    private fun twoFingerStep(): GestureStep {
        val (first, second) = tracks.values.toList()
        val span = distance(first.x, first.y, second.x, second.y)
        val spread = if (startSpan > 0f) span / startSpan else 1f
        val midTravel = (first.y + second.y) / 2f - startMidY
        val steady = abs(spread - 1f) <= HomeGestureTuning.TwoFingerSpreadTolerance
        val swipe = HomeGestureTuning.TwoFingerDistanceDp * pxPerDp
        val gesture = when {
            spread <= HomeGestureTuning.PinchCloseRatio && HomeGesture.PinchIn in enabled -> HomeGesture.PinchIn
            steady && midTravel <= -swipe && HomeGesture.TwoFingerSwipeUp in enabled -> HomeGesture.TwoFingerSwipeUp
            steady && midTravel >= swipe && HomeGesture.TwoFingerSwipeDown in enabled -> HomeGesture.TwoFingerSwipeDown
            else -> return GestureStep.Own
        }
        phase = Phase.Spent
        return GestureStep.Fire(gesture)
    }

    private fun flickVertical(dy: Float, velocityY: Float): GestureStep {
        val upFlick = dy <= -flickDistancePx && -velocityY >= flickVelocityPx && HomeGesture.SwipeUp in enabled
        val downFlick = dy >= flickDistancePx && velocityY >= flickVelocityPx && HomeGesture.PullDown in enabled
        return when {
            upFlick -> GestureStep.Fire(HomeGesture.SwipeUp)
            downFlick -> GestureStep.Fire(HomeGesture.PullDown)
            else -> GestureStep.Own
        }
    }

    private fun flickSideways(track: Track, velocityX: Float): GestureStep {
        val gesture = sideways ?: return GestureStep.Own
        val along = (track.x - track.startX) * sidewaysSign
        val speed = velocityX * sidewaysSign
        return if (along >= flickDistancePx && speed >= flickVelocityPx) GestureStep.Fire(gesture) else GestureStep.Own
    }

    private fun addSample(x: Float, y: Float, timeMs: Long) {
        samples.addLast(Sample(x, y, timeMs))
        while (samples.size > 2 && timeMs - samples.first().timeMs > HomeGestureTuning.VelocityWindowMs) {
            samples.removeFirst()
        }
    }

    /** Pixels per second over the last stretch of the primary finger's path. */
    private fun releaseVelocity(): Pair<Float, Float> {
        if (samples.size < 2) return 0f to 0f
        val first = samples.first()
        val last = samples.last()
        val elapsedMs = (last.timeMs - first.timeMs).toFloat()
        if (elapsedMs <= 0f) return 0f to 0f
        return (last.x - first.x) / elapsedMs * MS_PER_SECOND to (last.y - first.y) / elapsedMs * MS_PER_SECOND
    }

    private companion object {
        const val MS_PER_SECOND = 1000f
        val TWO_FINGER_GESTURES = setOf(HomeGesture.TwoFingerSwipeDown, HomeGesture.TwoFingerSwipeUp, HomeGesture.PinchIn)

        fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float = hypot(x2 - x1, y2 - y1)

        /** The angle in degrees between the drag and the axis it travels [along]. */
        fun leanDegrees(across: Float, along: Float): Float = Math.toDegrees(atan2(across, along).toDouble()).toFloat()
    }
}

/**
 * The bands at the left and right screen edges, in the page's pixels, that Home asks Android's back
 * gesture to leave alone while a swipe from that edge is set: [HomeGestureTuning.EdgeZoneDp] wide
 * and at most [HomeGestureTuning.EdgeBandHeightDp] tall, centred on the page's height.
 */
internal fun edgeSwipeBands(
    enabled: Set<HomeGesture>,
    widthPx: Float,
    heightPx: Float,
    pxPerDp: Float,
): List<PxRect> {
    if (widthPx <= 0f || heightPx <= 0f) return emptyList()
    val zone = HomeGestureTuning.EdgeZoneDp * pxPerDp
    val band = min(HomeGestureTuning.EdgeBandHeightDp * pxPerDp, heightPx)
    val top = (heightPx - band) / 2f
    return buildList {
        if (HomeGesture.SwipeFromLeftEdge in enabled) add(PxRect(0f, top, zone, top + band))
        if (HomeGesture.SwipeFromRightEdge in enabled) add(PxRect(widthPx - zone, top, widthPx, top + band))
    }
}

/**
 * The swipe-up-to-Search transition rules. A finger drag drives the transition 1:1 by the share
 * of the screen height it covers, rubber-banding past the end; on release a flick decides by its
 * direction, and anything slower commits past [CommitFraction] of the height.
 */
internal object SwipeUpRule {
    /**
     * Share of the screen height a drag must cover to commit on release: about 140 dp on a phone.
     * A third of the height, as before, lost the short, slow swipes real thumbs make.
     */
    const val CommitFraction = 0.15f

    /**
     * Release speed that decides regardless of distance: up commits, down cancels. 900 dp/s missed
     * relaxed flicks.
     */
    const val FlickVelocityDpPerSec = 500f

    /** How far past the end the rubber band lets the progress go at most. */
    const val MaxOverdrag = 1f

    /**
     * Transition progress for an upward drag of [upwardPx] on a surface [heightPx] tall: 0 at the
     * start, 1 when the drag covers the whole height, and a damped rubber-band overshoot above 1.
     */
    fun progress(upwardPx: Float, heightPx: Float): Float {
        if (heightPx <= 0f || upwardPx <= 0f) return 0f
        val raw = upwardPx / heightPx
        if (raw <= 1f) return raw
        val overshoot = raw - 1f
        val factor = 0.35f
        return 1f + factor * overshoot / (1f + factor * overshoot)
    }

    /**
     * Whether releasing after [upwardPx] of travel at [upwardVelocityPxPerSec], negative on the way
     * down, opens the target.
     */
    fun shouldCommit(
        upwardPx: Float,
        heightPx: Float,
        upwardVelocityPxPerSec: Float,
        flickVelocityPxPerSec: Float,
    ): Boolean = when {
        heightPx <= 0f || upwardVelocityPxPerSec < -flickVelocityPxPerSec -> false
        else -> isPastCommitPoint(upwardPx, heightPx) || upwardVelocityPxPerSec >= flickVelocityPxPerSec
    }

    /** Whether [upwardPx] of travel is enough on its own, however slowly the finger lets go. */
    fun isPastCommitPoint(upwardPx: Float, heightPx: Float): Boolean =
        heightPx > 0f && upwardPx >= heightPx * CommitFraction
}

/** Android 9, the first version that lets an accessibility service lock the screen. */
private const val LOCK_SCREEN_MIN_SDK = 28

/** The gestures Home detects and Settings lists, in the order Settings shows them. */
internal val readyGestures: List<HomeGesture> = listOf(
    HomeGesture.SwipeUp,
    HomeGesture.PullDown,
    HomeGesture.DoubleTap,
    HomeGesture.LongPress,
    HomeGesture.HomeButton,
    HomeGesture.EdgeSwipeLeft,
    HomeGesture.EdgeSwipeRight,
    HomeGesture.SwipeFromLeftEdge,
    HomeGesture.SwipeFromRightEdge,
    HomeGesture.TwoFingerSwipeUp,
    HomeGesture.TwoFingerSwipeDown,
    HomeGesture.PinchIn,
)

/**
 * The actions the picker lists, in its order. [GestureAction.WidgetPanel] stays out until the
 * widget panel exists, so no setting does nothing.
 */
internal val readyGestureActions: List<GestureAction> = listOf(
    GestureAction.None,
    GestureAction.OpenSearch,
    GestureAction.OpenSearchKeyboardHidden,
    GestureAction.Notifications,
    GestureAction.QuickSettings,
    GestureAction.LockScreen,
    GestureAction.Recents,
    GestureAction.PowerMenu,
    GestureAction.LaunchResult,
    GestureAction.HomeMenu,
    GestureAction.TagManager,
    GestureAction.WidgetPicker,
    GestureAction.LauncherSettings,
)

/** Why the picker greys out an action on this phone. */
internal enum class GestureActionBlock {
    /** Locking the screen needs Android 9. */
    NeedsAndroid9,
}

/** One action in the picker, with why it cannot be chosen here, or null when it can. */
internal data class GestureActionChoice(val action: GestureAction, val block: GestureActionBlock?)

/** Every action the picker lists on a phone running Android [sdkInt], the unavailable ones blocked. */
internal fun gestureActionChoices(sdkInt: Int): List<GestureActionChoice> = readyGestureActions.map { action ->
    val block = if (action == GestureAction.LockScreen && sdkInt < LOCK_SCREEN_MIN_SDK) GestureActionBlock.NeedsAndroid9 else null
    GestureActionChoice(action, block)
}

/** The actions that run through the launcher's accessibility service, which the user turns on. */
internal val GestureAction.needsAccessService: Boolean
    get() = this == GestureAction.LockScreen || this == GestureAction.PowerMenu || this == GestureAction.Recents

/**
 * Whether [gesture] does something with this settings: an action other than None, and for "Open an
 * app" a stored target. An app or shortcut that has since gone is caught when the gesture runs.
 */
internal fun HomeSettings.gestureDoesSomething(gesture: HomeGesture): Boolean = when (actionFor(gesture)) {
    GestureAction.None, GestureAction.WidgetPanel -> false
    GestureAction.LaunchResult -> gestureTargets[gesture] != null
    GestureAction.Notifications, GestureAction.QuickSettings, GestureAction.LauncherSettings,
    GestureAction.LockScreen, GestureAction.OpenSearch, GestureAction.HomeMenu,
    GestureAction.PowerMenu, GestureAction.Recents, GestureAction.OpenSearchKeyboardHidden,
    GestureAction.TagManager, GestureAction.WidgetPicker -> true
}

/**
 * The gestures that do something on [surface], with what they do. A gesture missing here gets no
 * detector. Search has no home gestures: pages swipe sideways and the only way back is Back.
 */
internal fun HomeSettings.activeGestureActions(surface: Surface): Map<HomeGesture, GestureAction> {
    if (surface != Surface.Home) return emptyMap()
    return readyGestures
        .filter(::gestureDoesSomething)
        .associateWith(::actionFor)
}

/** [gesture] set to open [targetKey], a `ResultKey.serialized` app or shortcut. */
internal fun HomeSettings.withGestureTarget(gesture: HomeGesture, targetKey: String): HomeSettings =
    withGestureAction(gesture, GestureAction.LaunchResult).copy(gestureTargets = gestureTargets + (gesture to targetKey))

/** [gesture] set to [action]. A gesture back on its default action is dropped from the stored map. */
internal fun HomeSettings.withGestureAction(gesture: HomeGesture, action: GestureAction): HomeSettings {
    val changed = if (action == gesture.defaultAction) gestures - gesture else gestures + (gesture to action)
    // A target only means something to "Open an app"; leaving that action drops it.
    val targets = if (action == GestureAction.LaunchResult) gestureTargets else gestureTargets - gesture
    return copy(gestures = changed, gestureTargets = targets)
}

/** A rectangle in pixels, edges inclusive. */
internal data class PxRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float): Boolean = x >= left && x <= right && y >= top && y <= bottom
    val centerX: Float get() = (left + right) / 2f
}

/** The cells one placed item covers on a page. */
internal data class CellBox(val x: Int, val y: Int, val spanX: Int, val spanY: Int)

/** What Home is doing right now, as far as the page swiper and page gestures care. */
internal data class HomeInteraction(
    /** A tile or widget is lifted by a long press or being dragged. */
    val itemHeld: Boolean = false,
    val editing: Boolean = false,
    /** The widget resize frame is up. */
    val resizing: Boolean = false,
)

/**
 * Which gesture owns a touch on Home. A held item owns the finger outright: the pager does not
 * follow it (edge flips are driven by the drag itself) and no swipe, double tap or long press on
 * the page may fire. Taps and long presses on the page only start on empty space, so a widget's
 * own touches and its long press never also open the Home menu or lock the screen.
 */
internal object HomeGestureArbiter {
    fun pageSwipeAllowed(interaction: HomeInteraction): Boolean =
        !interaction.itemHeld && !interaction.resizing

    fun pageGesturesAllowed(interaction: HomeInteraction): Boolean =
        !interaction.itemHeld && !interaction.editing && !interaction.resizing

    fun isEmptySpace(x: Float, y: Float, items: List<PxRect>): Boolean = items.none { rect -> rect.contains(x, y) }

    /** The page-pixel rects of [cells] on a grid that starts [padH] from the page's left edge. */
    fun itemRects(
        cells: List<CellBox>,
        padH: Float,
        cellWidth: Float,
        cellHeight: Float,
        gap: Float,
    ): List<PxRect> = cells.map { cell ->
        val left = padH + cell.x * (cellWidth + gap)
        val top = cell.y * (cellHeight + gap)
        PxRect(
            left = left,
            top = top,
            right = left + cell.spanX * cellWidth + (cell.spanX - 1) * gap,
            bottom = top + cell.spanY * cellHeight + (cell.spanY - 1) * gap,
        )
    }
}
