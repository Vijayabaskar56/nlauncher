package com.vijayabaskar.nlauncher.ui.tags

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.GlyphButton
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.MAX_TAG_LENGTH
import com.vijayabaskar.nlauncher.ui.ResultIcon
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.resultKey
import com.vijayabaskar.nlauncher.ui.settings.ConfirmDialog
import com.vijayabaskar.nlauncher.ui.settings.NavigationRow
import com.vijayabaskar.nlauncher.ui.settings.SettingsCard
import com.vijayabaskar.nlauncher.ui.settings.SettingsCardGap
import com.vijayabaskar.nlauncher.ui.settings.SettingsDialog
import com.vijayabaskar.nlauncher.ui.settings.SettingsDivider
import com.vijayabaskar.nlauncher.ui.settings.SettingsNote
import com.vijayabaskar.nlauncher.ui.settings.SettingsPageHost
import com.vijayabaskar.nlauncher.ui.settings.SettingsRowIcon
import com.vijayabaskar.nlauncher.ui.settings.SettingsScrollPage
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionLabel
import com.vijayabaskar.nlauncher.ui.settings.SwitchRow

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
    fun goUp() {
        when (shownPage) {
            TagPage.List -> onBack()
            TagPage.Favourites, is TagPage.Tag -> open(TagPage.List)
            is TagPage.Pick -> {
                onPickQueryChange("")
                open(TagPage.Tag(shownPage.tag))
            }
        }
    }
    BackHandler(enabled = shownPage != TagPage.List) { goUp() }
    PageSystemBars()

    SettingsPageHost(
        target = TagPageTarget(shownPage, content),
        pageOf = { target -> target.page.kind },
        pages = TagPageKind.entries,
        depthOf = { kind -> kind.depth },
        label = "tagPage",
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime)),
    ) { target ->
        TagPageSlot(
            page = target.page,
            content = target.content,
            icons = icons,
            iconStyleKey = iconStyleKey,
            onEdit = onEdit,
            onPickQueryChange = onPickQueryChange,
            onOpen = ::open,
            onBack = ::goUp,
        )
    }
}

@Composable
private fun TagPageSlot(
    page: TagPage,
    content: TagManagerContent,
    icons: RowIcons,
    iconStyleKey: Any?,
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onPickQueryChange: (String) -> Unit,
    onOpen: (TagPage) -> Unit,
    onBack: () -> Unit,
) {
    when (page) {
        TagPage.List -> TagListPage(
            content = content,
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
            onEdit = onEdit,
            onRenamed = { newName -> onOpen(TagPage.Tag(newName)) },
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
                description = countText(content.favorites.size),
                leading = { SettingsRowIcon(SettingRow.TagFavourites) },
                onClick = onOpenFavourites,
            )
        }
        SettingsSectionLabel(title = stringResource(R.string.tags_manager_section_tags))
        SettingsCard {
            if (content.tags.isEmpty()) {
                SettingsNote(stringResource(R.string.tags_manager_none))
            }
            content.tags.forEachIndexed { index, entry ->
                if (index > 0) SettingsDivider()
                val count = countText(content.itemsByTag[entry.name].orEmpty().size)
                NavigationRow(
                    label = entry.name,
                    description = if (entry.pinned) stringResource(R.string.tags_manager_count_pinned, count) else count,
                    leading = { V2Icon(V2Glyphs.Tag, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    onClick = { onOpenTag(entry.name) },
                )
            }
        }
        SettingsCardGap()
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_new),
                leading = { SettingsRowIcon(SettingRow.NewTag) },
                showChevron = false,
                onClick = { naming = true },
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
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRenamed: (String) -> Unit,
    onAddItems: () -> Unit,
    onBack: () -> Unit,
) {
    val index = tags.indexOfFirst { entry -> entry.name == tag.name }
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
                leading = { SettingsRowIcon(SettingRow.RenameTag) },
                showChevron = false,
                onClick = { renaming = true },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.tags_manager_pin),
                description = stringResource(R.string.tags_manager_pin_description),
                checked = tag.pinned,
                onCheckedChange = { pinned -> onEdit { current -> current.withTagPinned(tag.name, pinned) } },
                leading = { SettingsRowIcon(SettingRow.PinTag) },
            )
            if (index > 0) {
                SettingsDivider()
                NavigationRow(
                    label = stringResource(R.string.tags_manager_move_up),
                    leading = { SettingsRowIcon(SettingRow.MoveTagUp) },
                    showChevron = false,
                    onClick = { onEdit { current -> current.withTagMoved(tag.name, -1) } },
                )
            }
            if (index < tags.lastIndex) {
                SettingsDivider()
                NavigationRow(
                    label = stringResource(R.string.tags_manager_move_down),
                    leading = { SettingsRowIcon(SettingRow.MoveTagDown) },
                    showChevron = false,
                    onClick = { onEdit { current -> current.withTagMoved(tag.name, 1) } },
                )
            }
        }
        SettingsSectionLabel(title = "${stringResource(R.string.tags_manager_items_section)} · ${countText(items.size)}")
        SettingsCard {
            if (items.isEmpty()) {
                SettingsNote(stringResource(R.string.tags_manager_tag_empty))
            }
            items.forEachIndexed { itemIndex, entry ->
                if (itemIndex > 0) SettingsDivider()
                ItemRow(entry = entry, icons = icons, iconStyleKey = iconStyleKey) {
                    GlyphButton(
                        glyph = V2Glyphs.Close,
                        contentDescription = stringResource(R.string.tags_manager_remove_item, entryName(entry)),
                        onClick = { onEdit { current -> current.withoutItemInTag(tag.name, entry.key.serialized) } },
                    )
                }
            }
        }
        // Its own card: a glyph row beside the items' larger icons would break their text column.
        SettingsCardGap()
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_add_items),
                leading = { SettingsRowIcon(SettingRow.AddTagItems) },
                onClick = onAddItems,
            )
        }
        SettingsCardGap()
        SettingsCard {
            NavigationRow(
                label = stringResource(R.string.tags_manager_delete),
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
                onBack()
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
    onEdit: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScrollPage(title = stringResource(R.string.tags_manager_favourites), onBack = onBack) {
        SettingsCard {
            if (favorites.isEmpty()) {
                SettingsNote(stringResource(R.string.tags_manager_favourites_empty))
            }
            favorites.forEachIndexed { index, entry ->
                if (index > 0) SettingsDivider()
                val key = entry.key.serialized
                val name = entryName(entry)
                ItemRow(entry = entry, icons = icons, iconStyleKey = iconStyleKey) {
                    // Each button keeps its column, so the arrows line up down the card.
                    if (index > 0) {
                        GlyphButton(
                            glyph = SettingRowGlyphs.MoveUp,
                            contentDescription = stringResource(R.string.tags_manager_move_item_up, name),
                            onClick = { onEdit { current -> current.withFavoriteMoved(key, -1) } },
                        )
                    } else {
                        Spacer(Modifier.width(V2Spacing.touchTarget))
                    }
                    if (index < favorites.lastIndex) {
                        GlyphButton(
                            glyph = SettingRowGlyphs.MoveDown,
                            contentDescription = stringResource(R.string.tags_manager_move_item_down, name),
                            onClick = { onEdit { current -> current.withFavoriteMoved(key, 1) } },
                        )
                    } else {
                        Spacer(Modifier.width(V2Spacing.touchTarget))
                    }
                    GlyphButton(
                        glyph = V2Glyphs.Close,
                        contentDescription = stringResource(R.string.tags_manager_remove_item, name),
                        onClick = { onEdit { current -> current.withFavorite(key, isFavorite = false, saved = null) } },
                    )
                }
            }
        }
    }
}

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
    SettingsScrollPage(
        title = stringResource(R.string.tags_manager_pick_title, tag),
        onBack = onBack,
        scrollState = rememberScrollState(),
    ) {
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
            if (pickable.isEmpty()) {
                SettingsNote(stringResource(R.string.tags_manager_pick_none))
            }
            pickable.forEachIndexed { index, row ->
                val resultKey = row.resultKey ?: return@forEachIndexed
                val key = resultKey.serialized
                if (index > 0) SettingsDivider()
                val isTagged = key in tagged
                ItemRow(
                    entry = MarkedEntry(resultKey, row.title, row),
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    modifier = Modifier.toggleable(
                        value = isTagged,
                        role = Role.Checkbox,
                        onValueChange = { checked ->
                            onEdit { current ->
                                if (checked) current.withItemsTagged(tag, mapOf(key to row.toSavedResult())) else current.withoutItemInTag(tag, key)
                            }
                        },
                    ),
                ) {
                    Box(modifier = Modifier.width(V2Spacing.touchTarget), contentAlignment = Alignment.Center) {
                        if (isTagged) V2Icon(V2Glyphs.Check, V2Spacing.leadingGlyph, LauncherTheme.colors.text)
                    }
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
    icons: RowIcons,
    iconStyleKey: Any?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    val result = entry.result
    val kindLabel = stringResource(kindLabelOf(entry.key.kind))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.pageRowGap, top = V2Spacing.fieldLabelGap, bottom = V2Spacing.fieldLabelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (result != null) {
            ResultIcon(result = result, size = V2Spacing.leadingPlate, icons = icons, iconStyleKey = iconStyleKey)
        } else {
            PlaceholderPlate(kindGlyph(entry.key.kind))
        }
        Spacer(modifier = Modifier.width(V2Spacing.pageRowGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title ?: kindLabel,
                style = LauncherTheme.typography.title,
                color = if (result != null) colors.text else colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    result != null -> kindLabel
                    // The title already names the kind; saying it twice would push "Unavailable" out of a narrow row.
                    entry.title == null -> stringResource(R.string.tags_manager_unavailable_unnamed)
                    else -> stringResource(R.string.tags_manager_unavailable, kindLabel)
                },
                style = LauncherTheme.typography.subtitle,
                color = if (result != null) colors.text2 else colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}

/** An outlined plate for a row that cannot be drawn now: its kind's glyph, faint, on no fill. */
@Composable
private fun PlaceholderPlate(glyph: ImageVector) {
    val colors = LauncherTheme.colors
    Box(
        modifier = Modifier
            .size(V2Spacing.leadingPlate)
            .border(V2Spacing.hairline, colors.text3, LauncherTheme.shapes.pill),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(glyph, V2Spacing.leadingGlyph, colors.text3)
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
    fun save() {
        if (problem == null) onConfirm(trimmed) else triedSave = true
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            V2ActionButton(label = confirmLabel, onClick = ::save)
        },
        dismissButton = {
            V2ActionButton(label = stringResource(R.string.settings_cancel), onClick = onDismiss, style = V2ActionStyle.Secondary)
        },
    ) {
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
