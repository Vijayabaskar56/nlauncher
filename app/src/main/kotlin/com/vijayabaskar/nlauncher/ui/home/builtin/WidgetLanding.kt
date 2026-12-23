package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

/**
 * Shows where a widget picked in the widget picker went: Home turns to its page while the widget
 * fades in there, with a haptic. [expect] runs on the pick; the widget may be stored much later, after its
 * app's permission or setup screen, or never. Provided through [LocalWidgetLanding].
 */
@Stable
internal class WidgetLanding {
    private var known: Set<Int>? = null

    /** The widget that is coming in. */
    var arrival by mutableStateOf<Arrival?>(null)
        private set

    /** A widget was picked: the next one that is not in [widgets] lands. */
    fun expect(widgets: List<PlacedWidget>) {
        known = widgets.mapTo(HashSet(), PlacedWidget::appWidgetId)
    }

    /** The pick was refused, so the next new widget is not the one it asked for. */
    fun cancel() {
        known = null
    }

    /** Finds the expected widget in [widgets]. Several at once are a restore, not a pick, and just show. */
    fun resolve(widgets: List<PlacedWidget>) {
        val before = known ?: return
        val added = widgets.filter { widget -> widget.appWidgetId !in before }
        if (added.isEmpty()) return
        known = null
        added.singleOrNull()?.let { widget -> arrival = Arrival(widget.appWidgetId, widget.page) }
    }

    /** [landed] shows in full from here, unless another widget has taken its place. */
    fun finish(landed: Arrival) {
        if (arrival === landed) arrival = null
    }

    class Arrival(val appWidgetId: Int, val page: Int) {
        val presence = Animatable(0f)
    }
}

internal val LocalWidgetLanding = staticCompositionLocalOf { WidgetLanding() }

/** Home's half of [landing]: turns to the page an expected widget was placed on and lets it in. */
@Composable
internal fun WidgetLandingEffect(
    landing: WidgetLanding,
    widgets: List<PlacedWidget>,
    settledPage: () -> Int,
    onShowPage: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val disabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentSettledPage by rememberUpdatedState(settledPage)
    val currentOnShowPage by rememberUpdatedState(onShowPage)
    // Before the frame that first holds the widget is drawn, so it never flashes in place.
    SideEffect { landing.resolve(widgets) }
    val arrival = landing.arrival
    LaunchedEffect(arrival) {
        if (arrival == null) return@LaunchedEffect
        try {
            if (currentSettledPage() != arrival.page) currentOnShowPage(arrival.page)
            haptics.performV2Haptic(V2HapticType.Drop)
            if (!disabled) arrival.presence.animateTo(1f, V2Motion.enter())
        } finally {
            landing.finish(arrival)
        }
    }
}

/** On the frame of widget [appWidgetId]: it fades and grows in as it lands, and is untouched otherwise. */
internal fun Modifier.widgetLanding(landing: WidgetLanding, appWidgetId: Int): Modifier = graphicsLayer {
    val presence = landing.arrival?.takeIf { arrival -> arrival.appWidgetId == appWidgetId }?.presence?.value ?: 1f
    alpha = presence
    scaleX = lerp(V2Motion.startScale, 1f, presence)
    scaleY = scaleX
}
