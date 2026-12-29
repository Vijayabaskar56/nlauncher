package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

/** How much a face leaves or enters at, and how far it tips, while the next one arrives on a spring. */
private const val FaceStartScale = 0.94f
private const val FaceExitScale = 0.04f
private const val FaceTiltDegrees = 4f

/**
 * Swaps [face]'s content for the next one with a quick crossfade, a slight scale and tip, on a
 * spring. The moving values are read only in the draw phase, so a switch never recomposes the
 * faces themselves; a second switch starts from where the first had reached.
 */
@Composable
internal fun WidgetFaceMorph(
    face: Any,
    modifier: Modifier = Modifier,
    content: @Composable (Any) -> Unit,
) {
    var current by remember { mutableStateOf(face) }
    var previous by remember { mutableStateOf<Any?>(null) }
    val progress = remember { Animatable(1f) }
    val disabled = rememberAnimationsDisabled()
    LaunchedEffect(face, disabled) {
        if (face == current) return@LaunchedEffect
        if (disabled) {
            current = face
            previous = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        previous = current
        current = face
        if (progress.value >= 1f) progress.snapTo(0f)
        progress.animateTo(1f, V2Motion.settle())
        if (current == face) previous = null
    }
    Box(modifier) {
        val outgoing = previous
        if (outgoing != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val p = progress.value
                        alpha = 1f - p
                        val scale = 1f - FaceExitScale * p
                        scaleX = scale
                        scaleY = scale
                        rotationZ = -FaceTiltDegrees * p
                    },
            ) {
                content(outgoing)
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    val p = progress.value
                    alpha = p
                    val scale = FaceStartScale + (1f - FaceStartScale) * p
                    scaleX = scale
                    scaleY = scale
                    rotationZ = FaceTiltDegrees * (1f - p)
                },
        ) {
            content(current)
        }
    }
}
