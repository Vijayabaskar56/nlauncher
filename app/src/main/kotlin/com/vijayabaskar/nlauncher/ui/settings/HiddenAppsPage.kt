package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlinx.coroutines.launch

/**
 * The apps the user hid, and how settings draws and unhides them. The activity builds it, the way
 * it hands the customise sheet its icon loaders, so settings needs no view model of its own.
 */
@Immutable
class HiddenApps(
    /** Hidden apps that are still installed, in list order. A hidden app since removed is left out. */
    val apps: List<InstalledApp>,
    val loadIcon: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val cachedIcon: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val onUnhide: (InstalledApp) -> Unit,
) {
    companion object {
        /** For screens with nothing hidden to show, such as previews. */
        val None = HiddenApps(apps = emptyList(), loadIcon = { _, _ -> null }, cachedIcon = { _, _ -> null }, onUnhide = {})
    }
}

/** Lists the hidden apps, each with an Unhide button, or says that none are hidden. */
@Composable
internal fun HiddenAppsPage(hiddenApps: HiddenApps, modifier: Modifier = Modifier) {
    val iconSize = V2Spacing.leadingPlate
    HiddenAppsList(
        items = hiddenApps.apps,
        key = { app -> app.id },
        label = { app -> app.label },
        icon = { app ->
            AsyncIcon(
                key = app.id,
                size = iconSize,
                load = { sizePx -> hiddenApps.loadIcon(app, sizePx) },
                cached = { sizePx -> hiddenApps.cachedIcon(app, sizePx) },
            )
        },
        onUnhide = hiddenApps.onUnhide,
        modifier = modifier,
    )
}

/**
 * The page's list, generic over the item so previews can draw it with plain labels: an
 * [InstalledApp] needs a device profile to build.
 */
@Composable
internal fun <T> HiddenAppsList(
    items: List<T>,
    key: (T) -> Any,
    label: (T) -> String,
    icon: @Composable (T) -> Unit,
    onUnhide: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val disabled = rememberAnimationsDisabled()
    // Lazy, so a phone with many hidden apps loads only the icons on screen. Each row clips its own
    // part of the card, since a lazy list cannot wrap its rows in one clipped column.
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        if (items.isEmpty()) {
            item(key = "empty") {
                val visible = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = visible,
                    enter = if (disabled) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(V2Motion.surfaceEnterMs, easing = V2Motion.surfaceEasing)) +
                            scaleIn(
                                initialScale = 0.97f,
                                animationSpec = tween(V2Motion.surfaceEnterMs, easing = V2Motion.surfaceEasing),
                            )
                    },
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.pageMargin)) {
                        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                            SettingsNote(stringResource(R.string.hidden_apps_empty))
                        }
                    }
                }
            }
        } else {
            itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
                HiddenAppItem(
                    label = label(item),
                    isFirst = index == 0,
                    isLast = index == items.lastIndex,
                    icon = { icon(item) },
                    onUnhide = { onUnhide(item) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing),
                        placementSpec = tween(V2Motion.dragSettleMs, easing = V2Motion.dragSettleEasing),
                        fadeOutSpec = tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing),
                    ),
                )
            }
        }
        item { Spacer(modifier = Modifier.height(V2Spacing.pageTailSection)) }
    }
}

@Composable
private fun HiddenAppItem(
    label: String,
    isFirst: Boolean,
    isLast: Boolean,
    icon: @Composable () -> Unit,
    onUnhide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val exit = remember { Animatable(0f) }
    var exiting by remember { mutableStateOf(false) }
    val hide: () -> Unit = {
        if (!exiting) {
            if (disabled) {
                onUnhide()
            } else {
                exiting = true
                scope.launch {
                    exit.animateTo(1f, tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing))
                    onUnhide()
                }
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = exit.value
                alpha = 1f - p
                scaleX = 1f - 0.03f * p
                scaleY = 1f - 0.03f * p
            }
            .padding(horizontal = V2Spacing.pageMargin)
            .clip(LauncherTheme.shapes.group.cardPart(isFirst = isFirst, isLast = isLast))
            .background(LauncherTheme.colors.tile),
    ) {
        if (!isFirst) {
            V2SettingsDivider(
                startIndent = V2Spacing.pageRowPadding + V2Spacing.leadingPlate + V2Spacing.pageRowGap,
            )
        }
        HiddenAppRow(label = label, icon = icon, onUnhide = hide)
    }
}

private val ZeroCorner = CornerSize(0)

/** The corners a row of a card keeps: the top ones on the first row, the bottom ones on the last. */
private fun CornerBasedShape.cardPart(isFirst: Boolean, isLast: Boolean): CornerBasedShape =
    copy(
        topStart = if (isFirst) topStart else ZeroCorner,
        topEnd = if (isFirst) topEnd else ZeroCorner,
        bottomStart = if (isLast) bottomStart else ZeroCorner,
        bottomEnd = if (isLast) bottomEnd else ZeroCorner,
    )

@Composable
private fun HiddenAppRow(label: String, icon: @Composable () -> Unit, onUnhide: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.fieldLabelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(modifier = Modifier.width(V2Spacing.pageRowGap))
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(V2Spacing.pageRowGap))
        UnhideButton(appLabel = label, onClick = onUnhide)
    }
}

@Composable
private fun UnhideButton(appLabel: String, onClick: () -> Unit) {
    val spokenLabel = stringResource(R.string.hidden_apps_unhide_app, appLabel)
    NamedActionButton(
        label = stringResource(R.string.hidden_apps_unhide),
        spokenLabel = spokenLabel,
        onClick = onClick,
        compact = true,
        style = V2ActionStyle.Secondary,
    )
}
