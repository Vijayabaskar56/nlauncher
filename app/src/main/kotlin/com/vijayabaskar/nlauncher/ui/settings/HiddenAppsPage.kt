package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2ProgressiveBlurEdges

/** A hidden result that is not an app: its key, its kind and the name to list it by. */
@Immutable
data class HiddenResult(
    val key: ResultKey,
    val label: String,
    /** The row, when it can still be drawn; null for one that is gone or was never saved. */
    val result: LauncherResult?,
)

/**
 * What the user hid, and how settings draws and unhides it. The activity builds it, the way it
 * hands the customise sheet its icon loaders, so settings needs no view model of its own.
 */
@Immutable
class HiddenApps(
    /** Hidden apps that are still installed, in list order. A hidden app since removed is left out. */
    val apps: List<InstalledApp>,
    val loadIcon: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val cachedIcon: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val onUnhide: (InstalledApp) -> Unit,
    /** Hidden contacts, files, settings and the rest, in the order they were hidden. */
    val others: List<HiddenResult> = emptyList(),
    val onUnhideResult: (HiddenResult) -> Unit = {},
    /** Draws a hidden result's icon; the activity passes its row icons. */
    val resultIcon: @Composable (HiddenResult) -> Unit = {},
) {
    val count: Int get() = apps.size + others.size

    companion object {
        /** For screens with nothing hidden to show, such as previews. */
        val None = HiddenApps(apps = emptyList(), loadIcon = { _, _ -> null }, cachedIcon = { _, _ -> null }, onUnhide = {})
    }
}

/** One row of the hidden list: an app, or a result of another kind. */
private sealed interface HiddenEntry {
    val id: String
    val label: String
    val kind: ResultKind

    data class App(val app: InstalledApp) : HiddenEntry {
        override val id: String get() = app.id
        override val label: String get() = app.label
        override val kind: ResultKind get() = ResultKind.App
    }

    data class Other(val hidden: HiddenResult) : HiddenEntry {
        override val id: String get() = hidden.key.serialized
        override val label: String get() = hidden.label
        override val kind: ResultKind get() = hidden.key.kind
    }
}

/** Lists everything hidden, grouped by kind with apps first, each with an Unhide button, or says that nothing is hidden. */
@Composable
internal fun HiddenAppsPage(
    hiddenApps: HiddenApps,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    bigTitle: (@Composable () -> Unit)? = null,
) {
    val iconSize = V2Spacing.leadingPlate
    val entries = remember(hiddenApps.apps, hiddenApps.others) {
        hiddenApps.apps.map(HiddenEntry::App) + hiddenApps.others.map(HiddenEntry::Other).sortedBy { entry -> entry.kind.ordinal }
    }
    val groupLabels = ResultKind.entries.associateWith { kind -> stringResource(kindGroupLabel(kind)) }
    HiddenAppsList(
        items = entries,
        key = { entry -> entry.id },
        label = { entry -> entry.label },
        group = { entry -> groupLabels.getValue(entry.kind) },
        icon = { entry ->
            when (entry) {
                is HiddenEntry.App -> AsyncIcon(
                    key = entry.app.id,
                    size = iconSize,
                    load = { sizePx -> hiddenApps.loadIcon(entry.app, sizePx) },
                    cached = { sizePx -> hiddenApps.cachedIcon(entry.app, sizePx) },
                )
                is HiddenEntry.Other -> hiddenApps.resultIcon(entry.hidden)
            }
        },
        onUnhide = { entry ->
            when (entry) {
                is HiddenEntry.App -> hiddenApps.onUnhide(entry.app)
                is HiddenEntry.Other -> hiddenApps.onUnhideResult(entry.hidden)
            }
        },
        modifier = modifier,
        listState = listState,
        bigTitle = bigTitle,
    )
}

@StringRes
private fun kindGroupLabel(kind: ResultKind): Int = when (kind) {
    ResultKind.App -> R.string.hidden_group_apps
    ResultKind.Shortcut -> R.string.hidden_group_shortcuts
    ResultKind.Setting -> R.string.hidden_group_settings
    ResultKind.Contact -> R.string.hidden_group_contacts
    ResultKind.Event -> R.string.hidden_group_events
    ResultKind.File -> R.string.hidden_group_files
    ResultKind.Article -> R.string.hidden_group_articles
    ResultKind.Website -> R.string.hidden_group_websites
    ResultKind.QuickAction -> R.string.hidden_group_actions
    ResultKind.Note -> R.string.filter_notes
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
    /** The heading of the run an item belongs to; a new run starts a new card under its heading. Null draws one card. */
    group: ((T) -> String)? = null,
    listState: LazyListState = rememberLazyListState(),
    /** The page's big title, drawn as the list's first item so it scrolls under the page bar. */
    bigTitle: (@Composable () -> Unit)? = null,
) {
    val disabled = rememberAnimationsDisabled()
    // Lazy, so a phone with many hidden apps loads only the icons on screen. Each row clips its own
    // part of the card, since a lazy list cannot wrap its rows in one clipped column.
    // The note fades in when the last app is unhidden, not when the page opens on an empty list: the page itself is moving then.
    val openedEmpty = remember { items.isEmpty() }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth().v2ProgressiveBlurEdges(listState)) {
        if (bigTitle != null) {
            item(key = "title", contentType = "title") {
                Box(modifier = Modifier.padding(horizontal = V2Spacing.pageMargin)) { bigTitle() }
            }
        }
        if (items.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                val visible = remember { MutableTransitionState(openedEmpty).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = visible,
                    enter = if (disabled) {
                        EnterTransition.None
                    } else {
                        fadeIn(V2Motion.enter()) + scaleIn(V2Motion.enter(), initialScale = V2Motion.startScale)
                    },
                ) {
                    SettingsCard(modifier = Modifier.padding(horizontal = V2Spacing.pageMargin)) {
                        V2Message(stringResource(R.string.hidden_apps_empty))
                    }
                }
            }
        } else {
            itemsIndexed(
                items,
                key = { _, item -> key(item) },
                contentType = { _, item -> group?.invoke(item) ?: "row" },
            ) { index, item ->
                val run = group?.invoke(item)
                val startsRun = index == 0 || run != group?.invoke(items[index - 1])
                val endsRun = index == items.lastIndex || run != group?.invoke(items[index + 1])
                Column(
                    modifier = if (disabled) {
                        Modifier
                    } else {
                        Modifier.animateItem(
                            fadeInSpec = V2Motion.enter(),
                            placementSpec = V2Motion.settleOffset,
                            fadeOutSpec = V2Motion.fast(),
                        )
                    },
                ) {
                    if (run != null && startsRun) {
                        Box(modifier = Modifier.padding(horizontal = V2Spacing.pageMargin)) {
                            SettingsSectionLabel(title = run, isFirst = index == 0)
                        }
                    }
                    HiddenAppItem(
                        label = label(item),
                        isFirst = startsRun,
                        isLast = endsRun,
                        icon = { icon(item) },
                        onUnhide = { onUnhide(item) },
                    )
                }
            }
        }
        item(key = "tail", contentType = "tail") { Spacer(modifier = Modifier.height(V2Spacing.pageTailSection)) }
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
    // Saved at once, never after an exit animation: leaving the page mid-animation cancelled the
    // save. The list's animateItem fade plays the exit instead.
    var unhiding by remember { mutableStateOf(false) }
    val unhide: () -> Unit = {
        if (!unhiding) {
            unhiding = true
            onUnhide()
        }
    }
    V2SettingsGroupPart(isFirst = isFirst, isLast = isLast, modifier = modifier.padding(horizontal = V2Spacing.pageMargin)) {
        SettingsRow(
            title = label,
            about = RowAbout.HiddenItem,
            trailing = V2SettingsTrailing.None,
            leading = icon,
            leadingSize = V2Spacing.leadingPlate,
            action = {
                NamedActionButton(
                    label = stringResource(R.string.hidden_apps_unhide),
                    spokenLabel = stringResource(R.string.hidden_apps_unhide_app, label),
                    onClick = unhide,
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            },
        )
    }
}
