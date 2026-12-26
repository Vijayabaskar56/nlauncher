package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Blur
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.backdropBlur
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * A surface that Back takes away. A swipe holds it as a card under the finger ([follow]); let go, it
 * leaves from there ([leave]); called off, it returns ([settleBack]). Each can take over from another
 * part way. [v2BackCard] draws the surface and [v2BackBeneath] what is behind it, as `V2BackRules.kt`
 * has it. Its values are read in the draw phase.
 */
@Stable
class V2BackCard {
    private val held = Animatable(0f)
    private val gone = Animatable(0f)
    private val drag = Animatable(0f)
    private var caughtAt = 0f
    private var caughtDragPx = 0f
    private var startYPx: Float? = null

    /** Whether it is anywhere but at rest in its place. */
    var isActive by mutableStateOf(false)
        private set

    internal var edge by mutableStateOf(V2BackEdge.Left)
        private set

    /** How far through the swipe the finger holds it, 0 to 1. */
    val progress: Float get() = held.value

    /** How far it has gone since it was let go of, 0 to 1. */
    internal val away: Float get() = gone.value

    /** How far up or down the finger has moved, in pixels. */
    internal val dragPx: Float get() = drag.value

    /** A new swipe begins. A card still on its way back is caught where it is. */
    fun begin() {
        startYPx = null
    }

    suspend fun follow(event: BackEventCompat) {
        val startY = startYPx ?: event.touchY.also { y ->
            startYPx = y
            caughtAt = held.value
            caughtDragPx = drag.value
            // Caught part way, it stays on the side it is on.
            if (!isActive) edge = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) V2BackEdge.Right else V2BackEdge.Left
        }
        isActive = true
        gone.snapTo(0f)
        held.snapTo(v2BackCaughtProgress(caughtAt, event.progress))
        drag.snapTo(caughtDragPx + event.touchY - startY)
    }

    /** Back to its place from wherever it is. */
    suspend fun settleBack() {
        if (!isActive) return
        coroutineScope {
            launch { gone.animateTo(0f, V2Motion.settle()) }
            launch { drag.animateTo(0f, V2Motion.settle(visibilityThreshold = 1f)) }
            held.animateTo(0f, V2Motion.settle())
        }
        isActive = false
    }

    /** Off the screen from wherever it is. It stays there until [reset]. */
    suspend fun leave() {
        gone.animateTo(1f, V2Motion.settle())
    }

    /** At rest, without a move. */
    suspend fun reset() {
        held.snapTo(0f)
        gone.snapTo(0f)
        drag.snapTo(0f)
        isActive = false
    }
}

@Composable
fun rememberV2BackCard(): V2BackCard = remember { V2BackCard() }

/**
 * Back for a surface drawn from [card]: a swipe holds the card, and letting go calls [onBack], which
 * takes the surface away. Called off, the card returns while [canReturn] still holds; it does not when
 * something else closed the surface under the finger. With animations off nothing moves before [onBack].
 */
@Composable
fun V2BackCardHandler(card: V2BackCard, enabled: Boolean, canReturn: () -> Boolean = { true }, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animationsDisabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentCanReturn by rememberUpdatedState(canReturn)
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled = enabled) { swipe ->
        card.begin()
        try {
            swipe.collect { event -> if (!animationsDisabled) card.follow(event) }
        } catch (cancelled: CancellationException) {
            if (currentCanReturn()) scope.launch { card.settleBack() }
            throw cancelled
        }
        currentOnBack()
    }
}

/**
 * Draws a full-screen surface as [card] has it: smaller, rounder and off to the side. [ground] is what
 * it stands on, for content with no background of its own. At rest it costs nothing.
 */
@Composable
fun Modifier.v2BackCard(card: V2BackCard, ground: Color = Color.Transparent): Modifier {
    val corners = LauncherTheme.shapes.dialog
    val line = LauncherTheme.colors.line
    return this
        .graphicsLayer {
            if (!card.isActive) return@graphicsLayer
            val pose = v2BackCardPose(card.progress, card.away, card.edge, card.dragPx, size.width, size.height)
            scaleX = pose.scale
            scaleY = pose.scale
            translationX = pose.offsetXPx
            translationY = pose.offsetYPx
            shape = RoundedCornerShape(corners.topStart.toPx(size, this) * pose.cornerShare)
            clip = true
        }
        .drawWithContent {
            if (!card.isActive) {
                drawContent()
                return@drawWithContent
            }
            drawRect(ground)
            drawContent()
            // On a black theme the dim alone does not part the card from the page behind it.
            val radius = corners.topStart.toPx(size, this) * v2BackEase(card.progress)
            drawRoundRect(line, cornerRadius = CornerRadius(radius), style = Stroke(CardLine.toPx() * 2f))
        }
}

/** Draws the page behind a [card] that Back is taking away: set back, dimmed, and blurred on Android 12 and later. Null draws it as it is. */
@Composable
fun Modifier.v2BackBeneath(card: V2BackCard?): Modifier {
    if (card == null) return this
    val dim = LauncherTheme.colors.run { scrim.copy(alpha = if (isDark) DarkBeneathDim else LightBeneathDim) }
    return this
        .drawWithContent {
            drawContent()
            if (card.isActive) drawRect(dim, alpha = v2BackBeneathPose(card.progress, card.away).dimShare)
        }
        .graphicsLayer {
            if (!card.isActive) return@graphicsLayer
            val scale = v2BackBeneathPose(card.progress, card.away).scale
            scaleX = scale
            scaleY = scale
        }
        .backdropBlur(V2Blur.beneath) { if (card.isActive) v2BackBeneathPose(card.progress, card.away).blurShare else 0f }
}

private val CardLine = 1.dp

/** The most the page behind is dimmed. A dark page needs more for the card to stand off it. */
private const val LightBeneathDim = 0.25f
private const val DarkBeneathDim = 0.5f
