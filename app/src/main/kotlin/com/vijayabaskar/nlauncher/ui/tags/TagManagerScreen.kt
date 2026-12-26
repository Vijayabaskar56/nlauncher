package com.vijayabaskar.nlauncher.ui.tags

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.core.view.WindowCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.MAX_TAG_LENGTH
import com.vijayabaskar.nlauncher.ui.ResultIcon
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.restingSystemBars
import com.vijayabaskar.nlauncher.ui.resultKey
import com.vijayabaskar.nlauncher.ui.settings.AddRow
import com.vijayabaskar.nlauncher.ui.settings.CancelButton
import com.vijayabaskar.nlauncher.ui.settings.ConfirmDialog
import com.vijayabaskar.nlauncher.ui.settings.ListRemoveButton
import com.vijayabaskar.nlauncher.ui.settings.NavigationRow
import com.vijayabaskar.nlauncher.ui.settings.PostMessage
import com.vijayabaskar.nlauncher.ui.settings.RowAbout
import com.vijayabaskar.nlauncher.ui.settings.SettingsCard
import com.vijayabaskar.nlauncher.ui.settings.SettingsCardGap
import com.vijayabaskar.nlauncher.ui.settings.SettingsDialog
import com.vijayabaskar.nlauncher.ui.settings.SettingsDialogScope
import com.vijayabaskar.nlauncher.ui.settings.SettingsDivider
import com.vijayabaskar.nlauncher.ui.settings.SettingsMessageHost
import com.vijayabaskar.nlauncher.ui.settings.SettingsMessages
import com.vijayabaskar.nlauncher.ui.settings.SettingsPageBack
import com.vijayabaskar.nlauncher.ui.settings.SettingsPageHost
import com.vijayabaskar.nlauncher.ui.settings.SettingsRow
import com.vijayabaskar.nlauncher.ui.settings.SettingsRowIcon
import com.vijayabaskar.nlauncher.ui.settings.SettingsRowList
import com.vijayabaskar.nlauncher.ui.settings.SettingsRowMenuHost
import com.vijayabaskar.nlauncher.ui.settings.SettingsScrollPage
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionLabel
import com.vijayabaskar.nlauncher.ui.settings.SwitchRow
import com.vijayabaskar.nlauncher.ui.settings.rememberPostMessage
import com.vijayabaskar.nlauncher.ui.settings.rowEndControl

/**
 * Everything the tag manager lists, resolved by the caller from settings, so the screen takes
 * plain inputs and previews can draw it. Entries in [itemsByTag] and [favorites] carry their own
 * keys, with a placeholder where the row cannot be drawn now. [pickable] is what Add items offers
 * for [pickQuery]: the apps while it is blank, else whatever Search finds of any kind.
 */
class TagManagerContent(
    val tags: List<TagEntry>,
    val itemsByTag: Map<String, List<MarkedEntry>>,
    val favorites: List<MarkedEntry>,
    val pickable: List<LauncherResult>,
    val pickQuery: String = "",
)

/** Which part of the manager shows; saved, so a rotation keeps the open tag. */
private sealed interface TagPage {
    data object List : TagPage

    data object Favourites : TagPage

    data class Tag(val name: String) : TagPage

    data class Pick(val tag: String) : TagPage
}

/** A page whatever tag it shows, so renaming the open tag is not a move to another page. */
private enum class TagPageKind(val depth: Int) { List(0), Favourites(1), Tag(1), Pick(2) }

private val TagPage.kind: TagPageKind
    get() = when (this) {
        TagPage.List -> TagPageKind.List
        TagPage.Favourites -> TagPageKind.Favourites
        is TagPage.Tag -> TagPageKind.Tag
        is TagPage.Pick -> TagPageKind.Pick
    }

/** What [SettingsPageHost] draws. It carries [content] so a page on its way out, such as a deleted tag's, keeps its rows. */
private class TagPageTarget(val page: TagPage, val content: TagManagerContent)

/**
 * The tag manager: Favourites and the user's tags with their counts. A tag opens to rename, pin
 * as a Search chip, reorder, delete, and see, add and remove its items. Favourites open to reorder
 * and remove. Every change goes through [onEdit] as a [LauncherSettings] transform from
 * `TagRules.kt`. Back steps up a page, and from the list calls [onBack].
 */
@Composable
fun TagManagerScreen(
    content: TagManagerContent,
    icons: RowIcons,
    iconStyleKey: Any?,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPickQueryChange: (String) -> Unit = {},
    initialTag: String? = null,
    initialPick: Boolean = false,
) {
    var pageName by rememberSaveable { mutableStateOf(initialTag?.let { tag -> if (initialPick) "pick:$tag" else "tag:$tag" } ?: "list") }
    // A tag is one tag whatever its case, so a page opened by a name in another case finds it.
    val shownPage = when (val page = pageOf(pageName)) {
        is TagPage.Tag -> TagPage.Tag(content.spellingOf(page.name))
        is TagPage.Pick -> TagPage.Pick(content.spellingOf(page.tag))
        else -> page
    }
    fun open(next: TagPage) {
        pageName = nameOf(next)
    }
    val beneath = when (shownPage) {
        TagPage.List -> null
        TagPage.Favourites, is TagPage.Tag -> TagPage.List
        is TagPage.Pick -> TagPage.Tag(shownPage.tag)
    }
    fun goUp() {
        if (shownPage is TagPage.Pick) onPickQueryChange("")
        if (beneath == null) onBack() else open(beneath)
    }
    PageSystemBars()
    val messages = remember { SettingsMessages() }

    val clearOfBars = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.union(restingSystemBars()))
    SettingsRowMenuHost(messages = messages, modifier = modifier.fillMaxSize()) {
    SettingsMessageHost(
        messages = messages,
        modifier = Modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg),
        messageModifier = clearOfBars,
    ) {
        SettingsPageHost(
            page = shownPage.kind,
            state = TagPageTarget(shownPage, content),
            pages = TagPageKind.entries,
            depthOf = { it.depth },
            back = beneath?.let { page -> SettingsPageBack(page.kind, TagPageTarget(page, content), onBack = ::goUp) },
            modifier = Modifier.fillMaxSize(),
            contentModifier = clearOfBars,
        ) { target ->
            TagPageSlot(
                page = target.page,
                content = target.content,
                icons = icons,
                iconStyleKey = iconStyleKey,
                messages = messages,
                onEdit = onEdit,
                onPickQueryChange = onPickQueryChange,
                onOpen = ::open,
                onBack = ::goUp,
            )
        }
    }
    }
}

@Composable
private fun TagPageSlot(
    page: TagPage,
    content: TagManagerContent,
    icons: RowIcons,
    iconStyleKey: Any?,
    messages: SettingsMessages,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onPickQueryChange: (String) -> Unit,
    onOpen: (TagPage) -> Unit,
    onBack: () -> Unit,
) {
    val postMessage = rememberPostMessage(messages)
    when (page) {
        TagPage.List -> TagListPage(
            content = content,
            onMove = { tag, by -> onEdit { current -> current.withTagMoved(tag, by) } },
            onOpenFavourites = { onOpen(TagPage.Favourites) },
            onOpenTag = { tag -> onOpen(TagPage.Tag(tag)) },
            onCreate = { name ->
                onEdit { current -> current.withNewTag(name) }
                onOpen(TagPage.Tag(name.trim()))
            },
            onBack = onBack,
        )
        TagPage.Favourites -> FavouritesPage(
            favorites = content.favorites,
            icons = icons,
            iconStyleKey = iconStyleKey,
            onMessage = postMessage,
            onEdit = onEdit,
            onBack = onBack,
        )
        is TagPage.Tag -> TagPageContent(
            // A tag just made or renamed opens before the store reports it back; a new one is unpinned.
            tag = content.tags.firstOrNull { entry -> entry.name == page.name } ?: TagEntry(page.name, pinned = false),
            tags = content.tags,
            items = content.itemsByTag[page.name].orEmpty(),
            icons = icons,
            iconStyleKey = iconStyleKey,
            onMessage = postMessage,
            onEdit = onEdit,
            // An Undo still on show would bring the old tag back with its one item.
            onRenamed = { newName ->
                messages.clear()
                onOpen(TagPage.Tag(newName))
            },
            onDeleted = {
                messages.clear()
                onBack()
            },
            onAddItems = { onOpen(TagPage.Pick(page.name)) },
            onBack = onBack,
        )
        is TagPage.Pick -> PickPage(
            tag = page.tag,
            query = content.pickQuery,
            onQueryChange = onPickQueryChange,
            pickable = content.pickable,
            tagged = content.itemsByTag[page.tag].orEmpty().mapTo(HashSet()) { entry -> entry.key.serialized },
            icons = icons,
            iconStyleKey = iconStyleKey,
            onEdit = onEdit,
            onBack = onBack,
        )
    }
}

/** The stored spelling of [name], or [name] itself for a tag the store has not reported back yet. */
private fun TagManagerContent.spellingOf(name: String): String =
    tags.firstOrNull { entry -> entry.name.equals(name, ignoreCase = true) }?.name ?: name

/**
 * The manager sits in the Search stack, whose bars are drawn for the dark launcher; a light page
 * needs dark bar icons. The Search stack's own setting comes back when the manager leaves.
 */
@Composable
private fun PageSystemBars() {
    val isDark = LauncherTheme.colors.isDark
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(window, view, isDark) {
        val controller = WindowCompat.getInsetsController(window, view)
        val lightStatus = controller.isAppearanceLightStatusBars
        val lightNavigation = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatus
            controller.isAppearanceLightNavigationBars = lightNavigation
        }
    }
}

private const val PICK_PREFIX = "pick:"
private const val TAG_PREFIX = "tag:"
private const val FAVOURITES_PAGE = "favourites"

private fun pageOf(name: String): TagPage = when {
    name == FAVOURITES_PAGE -> TagPage.Favourites
    name.startsWith(PICK_PREFIX) -> TagPage.Pick(name.removePrefix(PICK_PREFIX))
    name.startsWith(TAG_PREFIX) -> TagPage.Tag(name.removePrefix(TAG_PREFIX))
    else -> TagPage.List
}

private fun nameOf(page: TagPage): String = when (page) {
    TagPage.List -> "list"
    TagPage.Favourites -> FAVOURITES_PAGE
    is TagPage.Tag -> TAG_PREFIX + page.name
    is TagPage.Pick -> PICK_PREFIX + page.tag
}

@Composable
private fun TagListPage(
    content: TagManagerContent,
    onMove: (tag: String, by: Int) -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenTag: (String) -> Unit,
    onCreate: (String) -> Unit,
    onBack: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    SettingsScrollPage(title = stringResource(R.string.tags_manager_title), onBack = onBack) {
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_favourites),
                about = RowAbout.Favourites,
                description = countText(content.favorites.size),
                leading = { SettingsRowIcon(SettingRow.TagFavourites) },
                onClick = onOpenFavourites,
            )
        }
        SettingsSectionLabel(title = stringResource(R.string.tags_manager_section_tags))
        SettingsRowList(
            items = content.tags,
            key = TagEntry::name,
            emptyText = stringResource(R.string.tags_manager_none),
            onMove = { entry, move -> onMove(entry.name, move.by) },
            footer = {
                AddRow(label = stringResource(R.string.tags_manager_new), about = RowAbout.NewTag, onClick = { naming = true })
            },
        ) { entry ->
            val count = countText(content.itemsByTag[entry.name].orEmpty().size)
            SettingsRow(
                title = entry.name,
                about = RowAbout.Tag,
                subtitle = if (entry.pinned) stringResource(R.string.tags_manager_count_pinned, count) else count,
                leading = { V2Icon(V2Glyphs.Tag, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                onClick = { onOpenTag(entry.name) },
                moves = moves,
                action = { Handle() },
            )
        }
    }
    if (naming) {
        TagNameDialog(
            title = stringResource(R.string.tags_manager_new),
            initial = "",
            confirmLabel = stringResource(R.string.tags_manager_create),
            taken = content.tags.map(TagEntry::name),
            onConfirm = { name ->
                naming = false
                onCreate(name)
            },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun TagPageContent(
    tag: TagEntry,
    tags: List<TagEntry>,
    items: List<MarkedEntry>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onMessage: PostMessage,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRenamed: (String) -> Unit,
    onDeleted: () -> Unit,
    onAddItems: () -> Unit,
    onBack: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    // The tag a rename would merge this one into, while the question is open.
    var mergingInto by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    fun rename(newName: String) {
        onEdit { current -> current.withTagRenamed(tag.name, newName) }
        onRenamed(newName)
    }
    SettingsScrollPage(title = tag.name, onBack = onBack) {
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_rename),
                about = RowAbout.RenameTag,
                leading = { SettingsRowIcon(SettingRow.RenameTag) },
                showChevron = false,
                onClick = { renaming = true },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.tags_manager_pin),
                about = RowAbout.PinTag,
                description = stringResource(R.string.tags_manager_pin_description),
                checked = tag.pinned,
                onCheckedChange = { pinned -> onEdit { current -> current.withTagPinned(tag.name, pinned) } },
                leading = { SettingsRowIcon(SettingRow.PinTag) },
            )
        }
        SettingsSectionLabel(
            title = if (items.isEmpty()) stringResource(R.string.tags_manager_items_section) else countText(items.size),
        )
        SettingsRowList(
            items = items,
            key = { entry -> entry.key.serialized },
            emptyText = stringResource(R.string.tags_manager_tag_empty),
        ) { entry ->
            val key = entry.key.serialized
            ItemRow(entry = entry, about = RowAbout.TaggedItem, icons = icons, iconStyleKey = iconStyleKey, moves = moves) {
                RemoveItemButton(
                    entry = entry,
                    onMessage = onMessage,
                    onRemove = {
                        val after = items.keyBefore(key)
                        var saved: SavedResult? = null
                        onEdit { current ->
                            saved = current.savedResults[key]
                            current.withoutItemInTag(tag.name, key)
                        }
                        return@RemoveItemButton { onEdit { current -> current.withItemTaggedAfter(tag, key, after, saved) } }
                    },
                    modifier = Modifier.rowEndControl(),
                )
            }
        }
        // Its own card: a glyph row beside the items' larger icons would break their text column.
        SettingsCardGap()
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_add_items),
                about = RowAbout.AddTagItems,
                leading = { SettingsRowIcon(SettingRow.AddTagItems) },
                onClick = onAddItems,
            )
        }
        SettingsCardGap()
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_delete),
                about = RowAbout.DeleteTag,
                leading = { SettingsRowIcon(SettingRow.DeleteTag, tint = LauncherTheme.colors.accent) },
                labelColor = LauncherTheme.colors.accent,
                showChevron = false,
                onClick = { deleting = true },
            )
        }
    }
    if (renaming) {
        TagNameDialog(
            title = stringResource(R.string.tags_manager_rename),
            initial = tag.name,
            confirmLabel = stringResource(R.string.tags_manager_save),
            taken = emptyList(),
            onConfirm = { name ->
                renaming = false
                val other = tags.mergeTarget(from = tag.name, to = name)
                if (other == null) rename(name) else mergingInto = other.name
            },
            onDismiss = { renaming = false },
        )
    }
    mergingInto?.let { other ->
        ConfirmDialog(
            title = stringResource(R.string.tags_manager_merge_title, other),
            message = stringResource(R.string.tags_manager_merge_message, tag.name, other),
            confirmLabel = stringResource(R.string.tags_manager_merge_confirm),
            destructive = true,
            onConfirm = {
                mergingInto = null
                rename(other)
            },
            onDismiss = { mergingInto = null },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.tags_manager_delete_title, tag.name),
            message = stringResource(R.string.tags_manager_delete_message),
            confirmLabel = stringResource(R.string.tags_manager_delete_confirm),
            destructive = true,
            onConfirm = {
                deleting = false
                onEdit { current -> current.withoutTag(tag.name) }
                onDeleted()
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun FavouritesPage(
    favorites: List<MarkedEntry>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onMessage: PostMessage,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScrollPage(title = stringResource(R.string.tags_manager_favourites), onBack = onBack) {
        SettingsRowList(
            items = favorites,
            key = { entry -> entry.key.serialized },
            emptyText = stringResource(R.string.tags_manager_favourites_empty),
            onMove = { entry, move ->
                onEdit { current -> current.withFavoritePlacedAfter(entry.key.serialized, move.after as String?) }
            },
        ) { entry ->
            val key = entry.key.serialized
            ItemRow(entry = entry, about = RowAbout.FavouriteItem, icons = icons, iconStyleKey = iconStyleKey, moves = moves) {
                Row {
                    RemoveItemButton(
                        entry = entry,
                        onMessage = onMessage,
                        onRemove = {
                            val after = favorites.keyBefore(key)
                            var saved: SavedResult? = null
                            onEdit { current ->
                                saved = current.savedResults[key]
                                current.withFavorite(key, isFavorite = false, saved = null)
                            }
                            return@RemoveItemButton { onEdit { current -> current.withFavoritePlacedAfter(key, after, saved) } }
                        },
                    )
                    Handle()
                }
            }
        }
    }
}

/** The X on an item's row. [onRemove] takes the item out and returns what puts it back, for the message's Undo. */
@Composable
private fun RemoveItemButton(
    entry: MarkedEntry,
    onMessage: PostMessage,
    onRemove: () -> () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = entryName(entry)
    val removed = stringResource(R.string.home_removed, name)
    // Once per Undo: a second removal would find the item gone and leave its Undo nothing to restore.
    val removing = remember { booleanArrayOf(false) }
    ListRemoveButton(
        label = stringResource(R.string.tags_manager_remove_item, name),
        onRemove = remove@{
            if (removing[0]) return@remove
            removing[0] = true
            val putBack = onRemove()
            onMessage(removed) {
                removing[0] = false
                putBack()
            }
        },
        modifier = modifier,
    )
}

/** The key of the row above [key]'s, where an Undo puts it back; null at the top. */
private fun List<MarkedEntry>.keyBefore(key: String): String? =
    getOrNull(indexOfFirst { entry -> entry.key.serialized == key } - 1)?.key?.serialized

@Composable
private fun PickPage(
    tag: String,
    query: String,
    onQueryChange: (String) -> Unit,
    pickable: List<LauncherResult>,
    tagged: Set<String>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
) {
    val offered = remember(pickable) { pickable.mapNotNull { row -> row.resultKey?.let { key -> MarkedEntry(key, row.title, row) } } }
    SettingsScrollPage(title = stringResource(R.string.tags_manager_pick_title, tag), onBack = onBack) {
        V2TextField(
            value = query,
            onValueChange = onQueryChange,
            label = stringResource(R.string.tags_manager_pick_filter),
            placeholder = stringResource(R.string.tags_manager_pick_placeholder),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Search),
        )
        SettingsCardGap()
        SettingsCard {
            if (offered.isEmpty()) {
                V2Message(stringResource(R.string.tags_manager_pick_none))
            }
            offered.forEachIndexed { index, entry ->
                val key = entry.key.serialized
                // Typing changes the list; a check must not animate because another row took its place.
                key(key) {
                    if (index > 0) SettingsDivider()
                    val isTagged = key in tagged
                    V2ChoiceRow(
                        title = entryName(entry),
                        subtitle = stringResource(kindLabelOf(entry.key.kind)),
                        selected = isTagged,
                        multiple = true,
                        onClick = {
                            onEdit { current ->
                                if (isTagged) {
                                    current.withoutItemInTag(tag, key)
                                } else {
                                    current.withItemsTagged(tag, mapOf(key to entry.result?.toSavedResult()))
                                }
                            }
                        },
                        leading = { ItemIcon(entry, icons, iconStyleKey) },
                        leadingSize = V2Spacing.leadingPlate,
                    )
                }
            }
        }
    }
}

/** The name a row is read out by: its own, else what was saved, else its kind. */
@Composable
private fun entryName(entry: MarkedEntry): String = entry.title ?: stringResource(kindLabelOf(entry.key.kind))

/**
 * One marked result in a card: its icon, its name, what kind it is, and [actions] at the end. One
 * that cannot be drawn now (its provider is off or lacks access, or it is gone) is muted, with its
 * kind's glyph and saved name, and keeps its actions so it can still be removed.
 */
@Composable
private fun ItemRow(
    entry: MarkedEntry,
    about: RowAbout,
    icons: RowIcons,
    iconStyleKey: Any?,
    moves: List<CustomAccessibilityAction>,
    actions: @Composable () -> Unit,
) {
    val kindLabel = stringResource(kindLabelOf(entry.key.kind))
    val isAvailable = entry.result != null
    SettingsRow(
        title = entryName(entry),
        about = about,
        titleColor = if (isAvailable) null else LauncherTheme.colors.text2,
        subtitle = when {
            isAvailable -> kindLabel
            // The title already names the kind; saying it twice would push "Unavailable" out of a narrow row.
            entry.title == null -> stringResource(R.string.tags_manager_unavailable_unnamed)
            else -> stringResource(R.string.tags_manager_unavailable, kindLabel)
        },
        trailing = V2SettingsTrailing.None,
        leading = { ItemIcon(entry, icons, iconStyleKey) },
        leadingSize = V2Spacing.leadingPlate,
        moves = moves,
        action = actions,
    )
}

@Composable
private fun ItemIcon(entry: MarkedEntry, icons: RowIcons, iconStyleKey: Any?) {
    val result = entry.result
    if (result != null) {
        ResultIcon(result = result, size = V2Spacing.leadingPlate, icons = icons, iconStyleKey = iconStyleKey)
    } else {
        PlaceholderPlate(kindGlyph(entry.key.kind))
    }
}

/** An outlined plate for a row that cannot be drawn now: its kind's glyph on no fill. */
@Composable
private fun PlaceholderPlate(glyph: ImageVector) {
    val colors = LauncherTheme.colors
    Box(
        modifier = Modifier
            .size(V2Spacing.leadingPlate)
            .border(V2Spacing.hairline, colors.line, LauncherTheme.shapes.pill),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(glyph, V2Spacing.leadingGlyph, colors.text2)
    }
}

/** Asks for a tag's name. Saving a blank name, or one in [taken] whatever its case, says why it cannot. */
@Composable
private fun TagNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    taken: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val trimmed = name.trim()
    val problem = when {
        trimmed.isEmpty() -> R.string.tags_manager_name_blank
        taken.any { existing -> existing.equals(trimmed, ignoreCase = true) } -> R.string.tags_manager_name_taken
        else -> null
    }
    // Set by a refused save and cleared by typing, so nothing is called wrong before it is tried.
    var triedSave by rememberSaveable { mutableStateOf(false) }
    fun SettingsDialogScope.save() {
        if (problem == null) closeThen { onConfirm(trimmed) } else triedSave = true
    }
    val focusRequester = remember { FocusRequester() }
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            V2ActionButton(label = confirmLabel, onClick = { save() })
        },
        dismissButton = { CancelButton() },
    ) {
        // Owned inside the dialog content: the dialog lives in its own window, so an effect in the
        // parent page can run before the field attaches and fail with an uninitialized requester.
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        V2TextField(
            value = name,
            onValueChange = { typed ->
                name = typed.take(MAX_TAG_LENGTH)
                triedSave = false
            },
            label = stringResource(R.string.tags_manager_name_label),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            isError = triedSave && problem != null,
            supportingText = problem?.takeIf { triedSave }?.let { message -> stringResource(message) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
    }
}

@Composable
private fun countText(count: Int): String =
    if (count == 0) stringResource(R.string.tags_manager_none_items) else pluralStringResource(R.plurals.tags_manager_items, count, count)
