package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Every motion value a v2 screen or component may use.
 *
 * Values follow the animation guidance in `.agents/skills/animate`, `emil-design-eng`, `gestures`,
 * `choreograph` and `compose-animations`:
 *
 * - Use the strong custom curves, not the built-in CSS easings: ease-out (0.23, 1, 0.32, 1) for
 *   entrances, exits and direct feedback; ease-in-out (0.77, 0, 0.175, 1) for on-screen movement;
 *   the iOS drawer curve (0.32, 0.72, 0, 1) for full-width edge-attached sheets.
 * - Frequent UI stays short: press 100–160 ms, small state, menus and surfaces under 300 ms;
 *   sheets/drawers are the documented modal exception (200–500 ms).
 * - Exits are faster than enters so closing answers the user's decision immediately.
 * - Springs belong to anything a finger drives or can interrupt: finger release (slight bounce
 *   allowed at the end of a drag), drag settle (fast, no bounce), rubber-band (slow, no bounce).
 * - Reduced motion is not a duration token: callers ask [com.vijayabaskar.nlauncher.ui.components.animationsDisabled]
 *   and skip waits or animate opacity only.
 *
 * New code uses this object. [LauncherMotion] keeps the old constants for existing call sites and
 * now delegates its durations here, so the two never disagree.
 */
object V2Motion {
    // The whole motion language. Everything below these is an old name on its way out.
    //
    // A finger moved it: it settles from where the finger left it, at the finger's speed ([settle]).
    // No finger moved it: on the paths used all day it cuts; elsewhere it gets one short fade
    // ([fast] or [enter]). Nothing the user asked for waits for any of it.

    /** Leaving, press down and small state changes: a chip, a check, a tint. */
    const val fastMs = 100

    /** Arriving, when it was not a finger that brought it: a menu, a dialog, a message, an added item. */
    const val enterMs = 150

    /** What an arriving popup, dialog or added item grows from. */
    const val startScale = 0.95f

    /** How far a settings page travels. */
    val slide = 28.dp

    /** A fade of [fastMs]. */
    fun <T> fast(): TweenSpec<T> = tween(fastMs, easing = EaseOut)

    /** A fade of [enterMs]. */
    fun <T> enter(): TweenSpec<T> = tween(enterMs, easing = EaseOut)

    /**
     * Whatever travels or was let go of, with no bounce: nine tenths of the way in 100 ms. Pass it the
     * speed the finger had. For pixels, use a [visibilityThreshold] of 1.
     */
    fun settle(visibilityThreshold: Float = 0.001f): SpringSpec<Float> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = visibilityThreshold)

    /** [settle] for a position. */
    val settleOffset: SpringSpec<IntOffset> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset.VisibilityThreshold)

    /** [settle] for a size. */
    val settleSize: SpringSpec<IntSize> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntSize.VisibilityThreshold)

    // Easing curves. `animate` and `emil-design-eng` say built-in CSS easings are too weak and
    // prescribe these three custom curves instead of inventing one.
    /** Strong ease-out (0.23, 1, 0.32, 1): entering, exiting and direct feedback. */
    val EaseOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** Strong ease-in-out (0.77, 0, 0.175, 1): moving or morphing on screen. */
    val EaseInOut: Easing = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    /** iOS-like drawer curve (0.32, 0.72, 0, 1): full-width edge-attached sheets. */
    val SheetCurve: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    // Press feedback. emil-design-eng: press feedback runs 100–160 ms, buttons respond on press
    // with a subtle scale of 0.95–0.98; animate: transform and opacity only, ease-out. Release
    // springs back so a quick second press is caught from the current scale.
    /** Duration for a press-down scale/alpha feedback: 120 ms (emil: 100–160 ms). */
    const val pressDurationMs = 120

    /** How much a press takes off a control's longest side: 4 dp, so big and small ones move alike. */
    val pressTravel = 4.dp

    /** The most a press shrinks a small control: 0.95 (emil: 0.95–0.98, never scale(0)). */
    const val pressScaleMin = 0.95f

    /** The least a press shrinks a wide control: 0.98, so a full-width card still visibly moves. */
    const val pressScaleMax = 0.98f

    /** Pressed scale of a control whose longest side is [longestSide]: [pressTravel] off it, within bounds. */
    fun pressScaleFor(longestSide: Dp): Float =
        (1f - pressTravel / longestSide).coerceIn(pressScaleMin, pressScaleMax)

    /** Pressed alpha: 0.9, paired with [pressScaleFor] in the same graphics layer. */
    const val pressAlpha = 0.9f

    /** A pressed row's fill fading out: 120 ms. It comes in at once, so a quick tap still shows. */
    const val pressFillOutMs = 120

    /** Press-down easing: strong ease-out (direct feedback responds immediately). */
    val pressEasing: Easing = EaseOut

    /** Press-up spring: settles back from the current scale, slight 0.1 overshoot at most. */
    val pressReleaseSpring: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)

    // Small state changes (chips, switches, labels). animate/emil: states seen many times a day get
    // near-imperceptible motion; 160 ms is inside the 100–200 ms fast tier and uses ease-out
    // because the element is responding to the user, not travelling across the screen.
    /** Small state change duration: 160 ms, fast enough for chips, switches and labels. */
    const val smallStateDurationMs = 160

    /** Small state change curve: strong ease-out. */
    val smallStateEasing: Easing = EaseOut

    /** Small state spring: non-bouncy (damping 0.9, medium stiffness) for switches, pills and dots. */
    val smallStateSpring: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)

    // Surface enter/exit (Search, All apps, Settings, scrim). emil/animate: UI surfaces stay
    // under 300 ms; exits are shorter than enters. Entering and exiting use ease-out.
    /** Surface enter (Search, All apps, Settings): 220 ms (under the 300 ms UI cap). */
    const val surfaceEnterMs = 220

    /** Surface exit: 180 ms, faster than [surfaceEnterMs] so Back/Close feels immediate. */
    const val surfaceExitMs = 180

    /** Surface enter/exit curve: strong ease-out. */
    val surfaceEasing: Easing = EaseOut

    /** Scrim enter paired with a surface: 150 ms. */
    const val scrimEnterMs = 150

    /** Scrim exit: 120 ms, faster than [scrimEnterMs]. */
    const val scrimExitMs = 120

    // Sheets. gestures: a full-width edge-attached sheet uses the iOS drawer curve; emil lists
    // sheets/drawers as the documented exception up to 500 ms. A small floating sheet can use
    // ~200 ms; we use 320/240 with the same curve so close stays faster than open.
    /** Full-width sheet enter: 320 ms on the iOS drawer curve (gestures: 200–500 ms). */
    const val sheetEnterMs = 320

    /** Sheet exit: 240 ms, faster than [sheetEnterMs], same curve for spatial consistency. */
    const val sheetExitMs = 240

    /** Sheet curve: the iOS-like drawer curve (0.32, 0.72, 0, 1). */
    val sheetEasing: Easing = SheetCurve

    /** Dragging a sheet down past this share of its height dismisses it. */
    const val sheetDismissFraction = 0.2f

    /**
     * Downward fling speed (dp/s) that dismisses a sheet regardless of distance. 110 dp/s let a
     * slow scroll that ran out at the top close the sheet; 700 dp/s needs a deliberate flick.
     */
    const val sheetDismissVelocityDpPerSecond = 700f

    /**
     * Sheet rise: critically damped so the panel never overshoots and opens a gap at the bottom
     * edge, soft enough (settles ~330 ms) to read as the drawer motion it replaces.
     */
    val sheetEnterSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 400f)

    /** Sheet exit: the same no-bounce spring, stiffer so closing settles in ~170 ms. */
    val sheetExitSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)

    /**
     * Popup menu scale: a little bounce as it lands (damping 0.8), the one place a non-gesture
     * spring may overshoot, because the menu grows out of the button that opened it. The A-Z
     * rail's letter bubble, which grows out of the finger, lands the same way.
     */
    val menuScaleSpring: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 900f)

    /**
     * Popup menu opacity: reaches full opacity in ~90 ms, well before the scale settles, so a
     * menu is never seen half transparent over the list behind it.
     */
    const val menuFadeInMs = 90

    /** Backdrop blur ramp while a sheet, menu or Search opens over another surface. */
    val backdropSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 600f)

    // Menus and popovers. animate/emil: dropdowns/selects 150–250 ms, small popovers 125–200 ms;
    // exit faster than enter; never animate from scale(0) (start at 0.95 + opacity 0); scale in
    // from the trigger (origin-aware), not the centre.
    /** Menu/popover enter: 180 ms (dropdown range 150–250 ms). */
    const val menuEnterMs = 180

    /** Menu/popover exit: 140 ms, faster than [menuEnterMs]. */
    const val menuExitMs = 140

    /** Menu/popover starting scale: 0.95, never 0.0 (animate/emil "never scale(0)"). */
    const val menuInitialScale = 0.95f

    /** Menu/popover starting alpha: 0. */
    const val menuInitialAlpha = 0f

    /** Menu/popover curve: strong ease-out for entering/exiting. */
    val menuEasing: Easing = EaseOut

    // Folder open/close. Same surface family as Search/Settings; the tile-to-card transition is
    // a shared surface, so open 220 ms and close 180 ms keep the existing Home timing and stay
    // under 300 ms with exit faster than enter.
    /** Folder open: 220 ms. */
    const val folderOpenMs = 220

    /** Folder close: 180 ms, faster than [folderOpenMs]. */
    const val folderCloseMs = 180

    /** Dragging a member out of a folder: 400 ms, the one deliberate longer sequence. */
    const val folderDragOutMs = 400

    /** Folder open/close curve: strong ease-out. */
    val folderEasing: Easing = EaseOut

    // Page change. animate/emil: moving/morphing on screen uses ease-in-out; 250 ms stays under
    // 300 ms. The edge-flip dwell is a gesture rule (not an animation duration).
    /** Page change: 250 ms. */
    const val pageChangeMs = 250

    /** Page change curve: strong ease-in-out for on-screen movement. */
    val pageChangeEasing: Easing = EaseInOut

    /** Edge-flip dwell before a drag turns the page: 500 ms (gesture rule, not motion). */
    const val pageFlipDwellMs = 500

    /** Page indicator move: 150 ms, a small state change under 200 ms. */
    const val indicatorMs = 150

    // Drag lift/settle. Lifting is press-like feedback (100–160 ms, ease-out) with a small scale
    // increase and a shadow/elevation so the held item sits above the page. Settling is fast and
    // no-bounce; the spring variants below are used when a finger can interrupt the motion.
    /** Drag lift: 160 ms (press feedback range 100–160 ms). */
    const val dragLiftMs = 160

    /** Non-gesture drag settle tween: 200 ms, fast and gentle. */
    const val dragSettleMs = 200

    /** The most a lift grows an item: 1.06, for an app icon or a small tile. */
    const val dragLiftScale = 1.06f

    /** How much a lift adds to an item's longest side: 8 dp, so a full-width row stays inside its page margins. */
    val dragLiftTravel = 8.dp

    /** Lifted scale of an item whose longest side is [longestSide]: [dragLiftTravel] more, up to [dragLiftScale]. */
    fun dragLiftScaleFor(longestSide: Dp): Float = (1f + dragLiftTravel / longestSide).coerceAtMost(dragLiftScale)

    /** Lifted item shadow/elevation: 12 dp, enough to separate it from the page behind. */
    val dragLiftElevation = 12.dp

    /** Drag lift curve: strong ease-out. */
    val dragLiftEasing: Easing = EaseOut

    /** Non-gesture drag settle curve: strong ease-out. */
    val dragSettleEasing: Easing = EaseOut

    /** Replica scale while shrinking into the remove target: 0.65. */
    const val dragVanishScale = 0.65f

    /** Duration for a tile vanishing into a remove target: 140 ms. */
    const val dragVanishMs = 140

    /** Easing for a tile vanishing into a remove target: strong ease-out. */
    val dragVanishEasing: Easing = EaseOut

    /** Remove-target pill scale bump while hovered: +0.12. */
    const val dragHoverScale = 0.12f

    /** Folder card fade-in progress ramp: alpha = progress * 8. */
    const val folderAlphaRamp = 8f

    // Edit mode: the page scale and chrome fade in on a gentle spring so entering and leaving
    // edit mode can be interrupted halfway from the current value.
    /** Edit mode toggle spring: slightly damped, medium-low stiffness so it can be interrupted. */
    val editSpring: SpringSpec<Float> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    // Gesture springs. gestures: springs carry velocity through interruptions; bounce belongs
    // only at the end of a drag (0.1–0.3, translated to damping ~0.8), never on a button or tick;
    // snap-back is fast; rubber-band return is soft and non-bouncy.
    /** Damping for a finger release/fling (slight settle bounce). */
    const val flingDamping = 0.8f

    /** Damping for a drag settle/snap-back (critically damped, no bounce). */
    const val dragSettleDamping = 1f

    /** Finger release/fling: carries release velocity, slight settle bounce (damping 0.8). */
    val flingSpring: SpringSpec<Float> = spring(dampingRatio = flingDamping, stiffness = Spring.StiffnessMedium)

    /** Drag settle/snap-back after release: fast, critically damped (no bounce). */
    val dragSettleSpring: SpringSpec<Float> = spring(dampingRatio = dragSettleDamping, stiffness = Spring.StiffnessMedium)

    /** Rubber-band return from an over-drag boundary: soft, critically damped. */
    val rubberBandSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow)

    /** Re-rank placement for rows moved by a list change: gentle non-bouncy spring. */
    val placementSpring: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    /**
     * Content that slides as it swaps inside a surface (a sheet's tag editor, a folder's rename
     * field): no bounce, settles in ~170 ms, and a reversed swap continues from where it is.
     */
    val contentSlideSpring: SpringSpec<IntOffset> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset.VisibilityThreshold)

    /** [contentSlideSpring] for a size: rows that open their space as a setting turns on. */
    val contentSizeSpring: SpringSpec<IntSize> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntSize.VisibilityThreshold)

    /** Lazy-list item placement (animateItem) spring: same gentle non-bouncy spec as [placementSpring]. */
    val itemPlacementSpring: SpringSpec<IntOffset> = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    /** [itemPlacementSpring] for a size: a list or a flow of chips closing round an item that leaves. */
    val itemSizeSpring: SpringSpec<IntSize> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold)

    // Staggered list appearance (choreograph/emil): fade + small translate, stagger 30–80 ms
    // between items, native direction from the top, total under ~300 ms. Cap the stagger so a
    // long list never waits on index 20: items after the cap share the last delay.
    /** List item enter/fade: 180 ms. */
    const val listEnterMs = 180

    /** Stagger step between consecutive list items: 40 ms (choreograph: 30–80 ms). */
    const val listStaggerMs = 40

    /** Last index with its own stagger delay; later items share this index's delay. */
    const val listStaggerCap = 3

    /** List item enter translation: 8 dp upward into place (emil: fade + translateY(8px)). */
    val listEnterOffset = 8.dp

    /** List item enter curve: strong ease-out. */
    val listEnterEasing: Easing = EaseOut

    /**
     * List item enter after its stagger delay: critically damped, settling in ~170 ms, inside the
     * [listEnterMs] budget, so the whole stagger still lands under 300 ms.
     */
    val listEnterSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)

    /** Stagger delay for a list item at [index], capped at [listStaggerCap]. */
    fun listStaggerDelayMs(index: Int): Int = index.coerceIn(0, listStaggerCap) * listStaggerMs

    // Pages. A page slides as well as fading, mirrored on Back; its contents do not stagger inside it.
    /** How far a settings page travels as it comes in: 28 dp. */
    val pageSlide = 28.dp

    // Swaps in place. The old thing leaves first and faster, so two glyphs are never both readable.
    /** A glyph on its way out of a button that changes it (play to pause): 80 ms. */
    const val glyphSwapOutMs = 80

    /** The glyph that takes its place: 120 ms. */
    const val glyphSwapInMs = 120

    /** Scale the new glyph grows from: 0.9, more than a menu's because a glyph is small. */
    const val glyphSwapScale = 0.9f

    /** Content that replaces other content in the same place, coming in: 180 ms. */
    const val contentFadeInMs = 180

    /** The content it replaces: 120 ms, faster than [contentFadeInMs]. */
    const val contentFadeOutMs = 120

    /** Scale swapped content grows from: 0.98, since a whole panel at 0.95 would lurch. */
    const val contentFadeScale = 0.98f

    // Add and remove. In a list the neighbours close the gap on [itemPlacementSpring] as the item
    // leaves; Home's grid is fixed, so there an item may shrink further on its way out.
    /** An item added to a list or to Home, fading and growing in: 160 ms. */
    const val addMs = 160

    /** Scale an added item grows from: 0.95. */
    const val addInitialScale = 0.95f

    /** An item removed: 140 ms, faster than [addMs]. */
    const val removeMs = 140

    /** Scale a tile or widget removed from Home shrinks to: 0.65, as when dropped on the remove target. */
    const val removeHomeScale = dragVanishScale

    /** Scale an item removed from a list shrinks to: 0.95. */
    const val removeListScale = 0.95f

    // The signature moments of docs/DESIGN.md, where a dot says that a value changed.
    /** The clock's minute turning: a dot that lights, 160 ms. */
    const val clockDotInMs = 160

    /** Each of the clock's rows starts this long after the row above: seven rows turn in 238 ms. */
    const val clockRowDelayMs = 13

    /** The slider dot under the finger: 1.6 times its size, so it shows around a fingertip. */
    const val sliderHeldScale = 1.6f

    /** The dots either side of it: 1.2. Between two dots both are 1.4, so neighbours never touch. */
    const val sliderNeighbourScale = 1.2f

    /** Rings of dots a drop cell lights in, from the middle out. */
    const val dropCellRings = 5

    /** One ring of the drop cell lighting: 120 ms. */
    const val dropCellRingMs = 120

    /** Each ring starts this long after the one inside it: five rings light in 200 ms. */
    const val dropCellRingDelayMs = 20

    /** The message pill's dot check waits this long, until the pill has mostly arrived. */
    const val dotCheckDelayMs = 80

    /** One dot of the check lighting: 100 ms. */
    const val dotCheckDotMs = 100

    /** Each dot of the check starts this long after the one before: seven dots end at 252 ms. */
    const val dotCheckDotDelayMs = 12

    /** A page title's scan waits this long, until its page is mostly in place. */
    const val titleScanDelayMs = 80

    /** The scan itself: 160 ms, at one speed, as a scan moves. */
    const val titleScanMs = 160

    /** The scan's curve: none. */
    val titleScanEasing: Easing = LinearEasing
}
