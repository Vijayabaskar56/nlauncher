package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState

/** An app or shortcut an [AppPickerSheet] offers. [icon] draws it at [V2Spacing.leadingPlate]. */
internal class AppChoice(
    val key: String,
    val label: String,
    val subtitle: String? = null,
    val icon: @Composable () -> Unit = {},
)

/** A run of choices, under [title] when the sheet holds more than one kind. */
internal class AppChoiceGroup(val title: String?, val choices: List<AppChoice>)

/** The groups with only the choices whose name holds [filter], in alphabetical order, and no empty group. */
internal fun List<AppChoiceGroup>.matching(filter: String): List<AppChoiceGroup> {
    val wanted = filter.trim()
    return mapNotNull { group ->
        val matches = group.choices
            .filter { choice -> choice.label.contains(wanted, ignoreCase = true) }
            .sortedBy { choice -> choice.label.lowercase() }
        if (matches.isEmpty()) null else AppChoiceGroup(group.title, matches)
    }
}

/**
 * Picks one app from [groups], narrowed by what is typed. [groups] is null while they are being
 * read, and [emptyText] says so when there are none at all. A pick closes the sheet at once and
 * runs after [onDismiss].
 */
@Composable
internal fun AppPickerSheet(
    title: String,
    groups: List<AppChoiceGroup>?,
    emptyText: String,
    onPick: (key: String) -> Unit,
    onDismiss: () -> Unit,
    selectedKey: String? = null,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val shown = remember(groups, filter) { groups?.matching(filter) }
    SettingsSheet(onDismiss = onDismiss) {
        val sheet = rememberV2SheetState(opensPartway = true)
        val list = rememberLazyListState()
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            V2SheetLayout(
                title = title,
                scroll = list,
                pinned = {
                    V2TextField(
                        value = filter,
                        onValueChange = { typed -> filter = typed },
                        placeholder = stringResource(R.string.app_picker_filter),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.pageMargin),
                        leading = { V2Icon(V2Glyphs.Search, V2Spacing.leadingGlyph, LauncherTheme.colors.text2) },
                    )
                },
            ) {
                LazyColumn(
                    // As tall as the sheet whatever it lists, so typing never moves the sheet.
                    modifier = Modifier.fillMaxSize().selectableGroup(),
                    state = list,
                    contentPadding = PaddingValues(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin),
                ) {
                    if (shown.isNullOrEmpty()) {
                        item(key = "message", contentType = "message") {
                            V2Message(
                                text = when {
                                    groups == null -> stringResource(R.string.app_picker_loading)
                                    groups.all { group -> group.choices.isEmpty() } -> emptyText
                                    else -> stringResource(R.string.app_picker_no_match)
                                },
                            )
                        }
                    }
                    shown?.forEach { group ->
                        if (group.title != null) {
                            item(key = "title:${group.title}", contentType = "title") { V2SectionLabelRow(title = group.title, tone = V2SectionTone.Page) }
                        }
                        itemsIndexed(
                            group.choices,
                            key = { _, choice -> choice.key },
                            contentType = { _, _ -> "choice" },
                        ) { index, choice ->
                            V2SettingsGroupPart(isFirst = index == 0, isLast = index == group.choices.lastIndex) {
                                V2ChoiceRow(
                                    title = choice.label,
                                    subtitle = choice.subtitle,
                                    selected = choice.key == selectedKey,
                                    onClick = { sheet.closeThen { onPick(choice.key) } },
                                    leading = choice.icon,
                                    leadingSize = V2Spacing.leadingPlate,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
