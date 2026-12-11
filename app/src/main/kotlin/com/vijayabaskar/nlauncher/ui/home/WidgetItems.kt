package com.vijayabaskar.nlauncher.ui.home

import android.graphics.Outline
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetSizeDp
import kotlin.math.roundToInt

private val WidgetVerticalGap = 4.dp

/** The key of a widget's item in the list. */
fun homeWidgetKey(appWidgetId: Int): String = "home:widget:$appWidgetId"

/** One item per placed widget, in the order the user put them. */
@Composable
internal fun rememberWidgetItems(widgets: List<PlacedWidget>): List<HomeItem> {
    val host = LocalWidgetHost.current ?: return emptyList()
    return remember(host, widgets) {
        // A widget whose provider is gone has nothing to draw; start-up reconciling drops it.
        widgets.filter { widget -> host.infoFor(widget.appWidgetId) != null }.map { widget ->
            HomeItem(homeWidgetKey(widget.appWidgetId)) { HomeWidget(host = host, widget = widget) }
        }
    }
}

/** A widget as wide as the rows and as tall as the user set it, with the rows' corners. */
@Composable
private fun HomeWidget(host: WidgetHost, widget: PlacedWidget) {
    val density = LocalDensity.current
    val shape = LauncherTheme.shapes.row
    val appWidgetId = widget.appWidgetId
    AndroidView(
        // The frame clips, not the widget's own view: AppWidgetHostView resets its outline and clip
        // on every layout to enforce the system's widget corners.
        factory = { context ->
            FrameLayout(context).apply {
                host.viewFor(appWidgetId)?.let { widgetView -> addView(widgetView, MATCH_PARENT, MATCH_PARENT) }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = WidgetVerticalGap)
            .height(widget.heightDp.dp)
            .onSizeChanged { size ->
                with(density) {
                    host.reportSize(appWidgetId, WidgetSizeDp(size.width.toDp().value.roundToInt(), size.height.toDp().value.roundToInt()))
                }
            },
        // Compose's clip does not reach a platform view, so the frame clips itself to the shape.
        update = { view ->
            view.outlineProvider = ShapeOutline(shape, density)
            view.clipToOutline = true
        },
    )
}

/** A rounded-rectangle outline with [shape]'s top-start corner, which the row shapes use all round. */
private class ShapeOutline(private val shape: CornerBasedShape, private val density: Density) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        val radius = shape.topStart.toPx(Size(view.width.toFloat(), view.height.toFloat()), density)
        outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}
