package com.vijayabaskar.nlauncher.ui.settings

import android.content.ClipData
import android.content.res.Resources
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settingsearch.CatalogEntry
import com.vijayabaskar.nlauncher.settingsearch.SettingsLink
import com.vijayabaskar.nlauncher.settingsearch.resultKey
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.CommandGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.v2Hold
import com.vijayabaskar.nlauncher.ui.restingSystemBars
import kotlinx.coroutines.launch

/** The page or card a row without a search page of its own is on, by its slug, for the row's link. Null has none. */
internal val LocalSettingsLink = compositionLocalOf<String?> { null }

/** The menu a held settings row opens. Null, as outside a [SettingsRowMenuHost], leaves rows without one. */
internal val LocalSettingsRowMenu = staticCompositionLocalOf<SettingsRowMenu?> { null }

/** The row a menu is about. [linkSlug] is the search page its link opens: its own, or the one it is on. */
@Immutable
internal data class MenuRow(val title: String, val about: RowAbout, val linkSlug: String?)

/** Which row's menu or explanation shows, and what a row's menu offers. */
@Stable
internal class SettingsRowMenu(
    private val resources: Resources,
    private val isFavourite: (key: String) -> Boolean,
    private val onCopyLink: (CatalogEntry) -> Unit,
    private val onFavouriteChange: (CatalogEntry, isFavourite: Boolean) -> Unit,
) {
    var row by mutableStateOf<MenuRow?>(null)
        private set
    var anchor by mutableStateOf<Rect?>(null)
        private set
    var isOpen by mutableStateOf(false)
        private set
    var explained by mutableStateOf<MenuRow?>(null)
        private set

    fun open(row: MenuRow, anchor: Rect) {
        this.row = row
        this.anchor = anchor
        isOpen = true
    }

    fun close() {
        isOpen = false
    }

    fun closeExplanation() {
        explained = null
    }

    /** What [row]'s menu lists, and a screen reader offers on the row itself. */
    fun actionsFor(row: MenuRow): List<V2OverflowAction> = buildList {
        add(V2OverflowAction(resources.getString(R.string.setting_about_action), V2Glyphs.Info) { explained = row })
        row.linkSlug?.let(SettingsLink::entryFor)?.let { page ->
            add(V2OverflowAction(resources.getString(R.string.setting_copy_link), CommandGlyphs.Link) { onCopyLink(page) })
        }
        row.about.slug?.let(SettingsLink::entryFor)?.let { own ->
            val starred = isFavourite(own.resultKey)
            val label = resources.getString(if (starred) R.string.action_remove_favourite else R.string.action_add_favourite)
            add(V2OverflowAction(label, V2Glyphs.Star) { onFavouriteChange(own, !starred) })
        }
    }
}

/**
 * Gives every settings row in [content] a menu on a hold: "What is this?", a link to its page, and
 * starring it as Search does. [content] is the whole screen, in the [SettingsBackdropLayer] the menu blurs
 * and is drawn over. What the menu did is said in [messages].
 */
@Composable
internal fun SettingsRowMenuHost(
    messages: SettingsMessages,
    modifier: Modifier = Modifier,
    favourites: List<String> = emptyList(),
    onFavouriteChange: (key: String, saved: SavedResult, isFavourite: Boolean) -> Unit = { _, _, _ -> },
    content: @Composable () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val latestFavourites by rememberUpdatedState(favourites)
    val latestOnFavouriteChange by rememberUpdatedState(onFavouriteChange)
    val menu = remember(resources, messages, clipboard, scope) {
        SettingsRowMenu(
            resources = resources,
            isFavourite = { key -> key in latestFavourites },
            onCopyLink = { page ->
                scope.launch {
                    val clip = ClipData.newPlainText(resources.getString(R.string.setting_link_clip_label), SettingsLink.linkTo(page))
                    clipboard.setClipEntry(ClipEntry(clip))
                    messages.show(resources.getString(R.string.setting_link_copied), success = true)
                }
            },
            onFavouriteChange = { page, isFavourite ->
                latestOnFavouriteChange(page.resultKey, SavedResult(resources.getString(page.titleRes)), isFavourite)
                messages.show(
                    resources.getString(if (isFavourite) R.string.action_favourite_added else R.string.action_favourite_removed),
                    success = true,
                )
            },
        )
    }
    SettingsBackdropLayer(modifier = modifier, overlays = { RowMenuOverlays(menu) }) {
        CompositionLocalProvider(LocalSettingsRowMenu provides menu, content = content)
    }
}

/** [menu] beside the row it is about, clear of the system bars and the keyboard, and the explanation it opens. */
@Composable
private fun RowMenuOverlays(menu: SettingsRowMenu) {
    val row = menu.row
    V2OverflowMenuOverlay(
        open = menu.isOpen,
        anchor = menu.anchor,
        actions = row?.let(menu::actionsFor).orEmpty(),
        onDismiss = menu::close,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.union(restingSystemBars())),
        fromStart = true,
        title = row?.title,
    )
    menu.explained?.let { explained -> RowExplanationSheet(explained, onDismiss = menu::closeExplanation) }
}

/** What a setting is for, under its own name. */
@Composable
private fun RowExplanationSheet(row: MenuRow, onDismiss: () -> Unit) {
    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = rememberV2SheetState(), title = row.title) {
            V2SheetLayout(title = row.title) {
                Text(
                    text = stringResource(row.about.text),
                    style = LauncherTheme.typography.body,
                    color = LauncherTheme.colors.text,
                    // Under the centred title.
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.pageRowPadding, bottom = V2Spacing.pageRowPadding),
                )
            }
        }
    }
}

/** How one row answers a hold. [actions] offer the menu's items to a screen reader without opening it. */
@Stable
internal class RowHold(val actions: List<CustomAccessibilityAction>, private val place: RowPlace, private val onOpen: (Rect) -> Unit) {
    /** Notes where the row is, for the menu to open beside. */
    val placed: Modifier = Modifier.onPlaced { coordinates -> place.coordinates = coordinates }

    fun open() {
        place.coordinates?.takeIf(LayoutCoordinates::isAttached)?.let { coordinates -> onOpen(coordinates.boundsInWindow()) }
    }
}

/** Where a row is, read only when it is held; nothing is drawn from it. */
internal class RowPlace(var coordinates: LayoutCoordinates? = null)

/** Where a row's text starts, which its menu lines up with. */
internal fun rowTextStart(leadingSize: Dp = V2Spacing.pageGlyph): Dp = V2Spacing.pageRowPadding + leadingSize + V2Spacing.pageRowGap

/** The hold of a row called [title], or null where no [SettingsRowMenuHost] shows its menu. */
@Composable
internal fun rememberRowHold(title: String, about: RowAbout, textStart: Dp = rowTextStart()): RowHold? {
    val menu = LocalSettingsRowMenu.current ?: return null
    val row = MenuRow(title, about, linkSlug = about.slug ?: LocalSettingsLink.current)
    val place = remember { RowPlace() }
    val inset = with(LocalDensity.current) { textStart.toPx() }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    return RowHold(
        actions = menu.actionsFor(row).map { item ->
            CustomAccessibilityAction(item.label) {
                item.onClick()
                true
            }
        },
        place = place,
        onOpen = { bounds ->
            menu.open(row, if (isLtr) bounds.copy(left = bounds.left + inset) else bounds.copy(right = bounds.right - inset))
        },
    )
}

/** Opens [hold]'s menu on a hold anywhere on a row that is mostly its control, the control included. */
@Composable
internal fun Modifier.heldOverControls(hold: RowHold?): Modifier =
    if (hold == null) this else then(hold.placed).v2Hold(overControls = true, onHold = hold::open)

/**
 * Offers [hold]'s menu items to a screen reader on this node, after [moves], such as a list row's
 * "Move up". They go together: a node keeps one list of actions.
 */
internal fun Modifier.rowActions(hold: RowHold?, moves: List<CustomAccessibilityAction> = emptyList()): Modifier {
    val actions = moves + hold?.actions.orEmpty()
    return if (actions.isEmpty()) this else semantics(mergeDescendants = true) { customActions = actions }
}
