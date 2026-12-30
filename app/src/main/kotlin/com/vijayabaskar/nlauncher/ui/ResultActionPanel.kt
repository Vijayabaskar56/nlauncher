package com.vijayabaskar.nlauncher.ui

import android.content.res.Resources
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.uikit.R as KitR
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2RoundAction
import com.vijayabaskar.nlauncher.ui.components.V2RoundActions
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState

/**
 * When an action was last chosen from a sheet. The sheet is gone at once, so the second tap of a double
 * tap lands on the row that was behind it, which must not open.
 */
internal class SheetAnswer(private val nowMs: () -> Long = SystemClock::uptimeMillis) {
    private var givenAtMs: Long? = null

    fun given() {
        givenAtMs = nowMs()
    }

    /** Whether a tap now is still the one that chose the action. */
    fun isDoubleTap(): Boolean = givenAtMs?.let { at -> nowMs() - at < ViewConfiguration.getDoubleTapTimeout() } == true
}

/**
 * What a long press on a row opens: a sheet headed by the row, listing what can be done with it
 * (see [resultActions]). Back, a tap on the scrim or a swipe down closes it through [onDismiss].
 *
 * An action closes the sheet through [onDismiss] and then runs, both on the tap; what came of it is
 * the caller's to say (see [SearchNotices]).
 */
@Composable
fun ResultActionPanel(
    result: LauncherResult,
    /** Read from the live settings, not from [result], which is a snapshot from the long press. */
    isFavorite: Boolean,
    isHidden: Boolean,
    isOnHome: Boolean,
    tags: List<String>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onOpen: (LauncherResult) -> Unit,
    onSetFavorite: (LauncherResult, Boolean) -> Unit,
    onAddToHome: (InstalledApp) -> Unit,
    onSaveTags: (LauncherResult, List<String>) -> Unit,
    /** Customise an app, or rename anything else. */
    onCustomize: (LauncherResult) -> Unit,
    onSetHidden: (LauncherResult, Boolean) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
    /** An action was chosen; the sheet is gone from under the finger by the next frame. */
    onAnswer: () -> Unit = {},
) {
    // Held for this opening, so no entry flips to its opposite under the finger.
    val actions = remember(result.id) {
        actionsFor(result, isFavorite = isFavorite, isHidden = isHidden, isOnHome = isOnHome).entriesFor(result)
    }
    val rowActions = LocalResultRowActions.current
    val sheetState = rememberV2SheetState()
    var isEditingTags by rememberSaveable(result.id) { mutableStateOf(false) }
    var isExplaining by rememberSaveable(result.id) { mutableStateOf(false) }
    val tagEditor = rememberSaveable(result.id, saver = TagEditorState.Saver) { TagEditorState(tags) }

    fun answer(action: () -> Unit) = sheetState.closeThen {
        onAnswer()
        action()
    }

    fun perform(entry: ActionEntry) {
        val app = result.ownerApp()
        when (val action = entry.action) {
            // Copying is what opening an answer's row does, so both run the row.
            ResultAction.Open, ResultAction.Copy -> answer { onOpen(result) }
            ResultAction.Call, ResultAction.Message, ResultAction.Email -> answer {
                // Run as a quick action, like the row's swipe, which is never remembered as a pick.
                (result as? ContactResult)?.let { contact -> contactQuickActionResult(contact.contact, action, entry.number?.number) }?.let(onOpen)
            }
            ResultAction.Share, ResultAction.ShowInFolder, ResultAction.CopyLink, ResultAction.Directions -> answer { rowActions.run(result, action, null) }
            ResultAction.AddToHome -> answer { app?.let(onAddToHome) }
            ResultAction.AddToFavourites, ResultAction.RemoveFromFavourites ->
                answer { onSetFavorite(result, action == ResultAction.AddToFavourites) }
            ResultAction.EditTags -> isEditingTags = true
            ResultAction.Customise, ResultAction.Rename -> answer { onCustomize(result) }
            ResultAction.Hide, ResultAction.Unhide -> answer { onSetHidden(result, action == ResultAction.Hide) }
            ResultAction.AppInfo -> answer { app?.let(onAppInfo) }
            ResultAction.Uninstall, ResultAction.UninstallUpdates -> answer { app?.let(onUninstall) }
        }
    }

    V2BottomSheet(
        onDismiss = onDismiss,
        state = sheetState,
        title = if (isExplaining) stringResource(R.string.what_is_this) else stringResource(R.string.action_panel_label, result.title),
    ) {
        // Inside the sheet, so it comes before the sheet's own Back. The edit stays in [tagEditor]
        // until the sheet closes; Cancel is the way to drop it. Back leaves the explanation for its actions.
        BackHandler(enabled = (isEditingTags || isExplaining) && !sheetState.isClosing) {
            if (isExplaining) isExplaining = false else isEditingTags = false
        }
        if (isExplaining) {
            V2SheetLayout(
                title = result.title,
                subtitle = result.subtitle,
                buttons = {
                    V2ActionButton(
                        label = stringResource(KitR.string.v2_done),
                        onClick = { isExplaining = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            ) {
                Text(
                    text = whatIsThisText(result),
                    style = LauncherTheme.typography.paragraph,
                    color = LauncherTheme.colors.text2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (isEditingTags) {
            TagEditorContent(
                itemLabel = result.title,
                state = tagEditor,
                onSave = { newTags -> answer { onSaveTags(result, newTags) } },
                onCancel = {
                    tagEditor.reset(tags)
                    isEditingTags = false
                },
            )
        } else {
            ActionPanelContent(
                title = result.title,
                subtitle = result.subtitle,
                actions = actions,
                onAction = ::perform,
                onWhatIsThis = { isExplaining = true },
                icon = { ResultIcon(result = result, size = V2Spacing.sheetIcon, icons = icons, iconStyleKey = iconStyleKey) },
            )
        }
    }
}

private fun actionsFor(result: LauncherResult, isFavorite: Boolean, isHidden: Boolean, isOnHome: Boolean): List<ResultAction> = when (result) {
    is AppResult -> resultActions(
        ActionTargetKind.App,
        isFavorite = isFavorite,
        isHidden = isHidden,
        isOnHome = isOnHome,
        isSystemApp = result.app.isSystemApp,
        isUpdatedSystemApp = result.app.isUpdatedSystemApp,
    )
    is ShortcutResult -> resultActions(ActionTargetKind.Shortcut, isFavorite = isFavorite, isHidden = isHidden, canRename = result.canBeRenamed, hasOwnerApp = result.app != null)
    is SettingResult -> resultActions(ActionTargetKind.Setting, isFavorite = isFavorite, isHidden = isHidden, canRename = result.canBeRenamed)
    is CommandResult -> resultActions(if (result.isAnswer) ActionTargetKind.Answer else ActionTargetKind.Web, own = rowSwipes(result)?.actions.orEmpty())
    is ContactResult -> contactActions(result.contact, isFavorite = isFavorite, isHidden = isHidden)
    // A note can only be opened: starring, tagging or hiding it would store its private title.
    is NoteResult, is QuickActionResult, is AccessResult -> resultActions(ActionTargetKind.QuickAction)
    is ProviderResult -> resultActions(ActionTargetKind.Found, own = rowSwipes(result)?.actions.orEmpty(), isFavorite = isFavorite, isHidden = isHidden, canRename = result.canBeRenamed)
}

/** Whether opening this row copies an answer, which leaves the user where they are. */
internal val LauncherResult.isAnswer: Boolean
    get() = when (this) {
        is CommandResult -> when (command) {
            is Calculation, is Conversion, is CurrencyConversion -> true
            is WebSearch, is OpenLink -> false
        }
        else -> false
    }

/** The app an action acts on: the row's app, or the app a shortcut belongs to. */
internal fun LauncherResult.ownerApp(): InstalledApp? = when (this) {
    is AppResult -> app
    is ShortcutResult -> app
    is SettingResult, is CommandResult, is ProviderResult, is AccessResult -> null
}

/** What a thing is most often long-pressed for, as round buttons over the list. */
private val RoundActionKinds = setOf(
    ResultAction.Open,
    ResultAction.Call,
    ResultAction.Message,
    ResultAction.Email,
    ResultAction.AddToHome,
    ResultAction.Copy,
    ResultAction.AppInfo,
)

/** As many as fit side by side with their labels. */
private const val MostRoundActions = 4

private val ResultAction.isDestructive: Boolean
    get() = this == ResultAction.Uninstall || this == ResultAction.UninstallUpdates

/**
 * The panel's body: the thing it was opened on, its round buttons, a card of what else can be done with
 * it, and uninstalling in a card of its own. Stateless, so previews can draw it.
 */
@Composable
internal fun ActionPanelContent(
    title: String,
    subtitle: String?,
    actions: List<ActionEntry>,
    onAction: (ActionEntry) -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onWhatIsThis: (() -> Unit)? = null,
) {
    val panelLabel = stringResource(R.string.action_panel_label, title)
    // One round button alone would read as a decoration, so it stays a row. So does an entry for one
    // of several numbers, which needs the room to say which.
    val round = actions.filter { entry -> entry.action in RoundActionKinds && entry.number == null }.take(MostRoundActions).takeIf { it.size > 1 }.orEmpty()
    val (destructive, rows) = (actions - round.toSet()).partition { entry -> entry.action.isDestructive }
    V2SheetLayout(
        title = title,
        subtitle = subtitle,
        icon = icon,
        modifier = modifier.semantics { paneTitle = panelLabel },
    ) {
        if (round.isNotEmpty()) {
            V2RoundActions(round.map { entry -> V2RoundAction(stringResource(entry.action.label()), entry.action.glyph()) { onAction(entry) } })
        }
        ActionCard(rows, onAction)
        ActionCard(destructive, onAction)
        if (onWhatIsThis != null) {
            V2SettingsGroupCard {
                V2SettingsRow(
                    title = stringResource(R.string.what_is_this),
                    leading = { V2Icon(V2Glyphs.Info, V2Spacing.pageGlyph, LauncherTheme.colors.text2) },
                    trailing = V2SettingsTrailing.None,
                    onClick = onWhatIsThis,
                )
            }
        }
    }
}

@Composable
private fun ActionCard(actions: List<ActionEntry>, onAction: (ActionEntry) -> Unit) {
    if (actions.isEmpty()) return
    V2SettingsGroupCard {
        actions.forEachIndexed { index, entry ->
            if (index > 0) V2SettingsDivider()
            ActionRow(entry = entry, onClick = { onAction(entry) })
        }
    }
}

@Composable
private fun ActionRow(entry: ActionEntry, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val action = entry.action
    val ink = if (action.isDestructive) colors.accent else colors.text
    V2SettingsRow(
        title = entry.title(LocalResources.current),
        subtitle = when {
            action == ResultAction.Hide -> stringResource(R.string.action_hide_description)
            // Without a type the title already is the number.
            entry.number?.label != null -> entry.number.number
            else -> null
        },
        leading = { V2Icon(action.glyph(), V2Spacing.pageGlyph, ink) },
        titleColor = ink,
        trailing = V2SettingsTrailing.None,
        onClick = onClick,
    )
}

/** What a menu calls this entry: "Share", or "Call mobile" for one of several numbers. */
internal fun ActionEntry.title(resources: Resources): String {
    val verb = resources.getString(action.label())
    val which = number ?: return verb
    val type = which.label?.lowercase(resources.configuration.locales[0]) ?: which.number
    return resources.getString(R.string.action_on_number, verb, type)
}

/** [title] with the number behind it, for TalkBack's menu, which has no second line: two mobiles must not sound the same. */
internal fun ActionEntry.spokenTitle(resources: Resources): String {
    val title = title(resources)
    val which = number?.takeIf { it.label != null } ?: return title
    return resources.getString(R.string.action_on_number_spoken, title, which.number)
}

@StringRes
internal fun ResultAction.label(): Int = when (this) {
    ResultAction.Open -> R.string.action_open
    ResultAction.Call -> R.string.quick_action_call
    ResultAction.Message -> R.string.quick_action_message
    ResultAction.Email -> R.string.quick_action_email
    ResultAction.Share -> R.string.action_share
    ResultAction.ShowInFolder -> R.string.action_show_in_folder
    ResultAction.CopyLink -> R.string.action_copy_link
    ResultAction.Directions -> R.string.action_directions
    ResultAction.AddToHome -> R.string.home_add_to_home
    ResultAction.Copy -> R.string.action_copy
    ResultAction.AddToFavourites -> R.string.action_add_favourite
    ResultAction.RemoveFromFavourites -> R.string.action_remove_favourite
    ResultAction.EditTags -> R.string.action_edit_tags
    ResultAction.Customise -> R.string.action_customise
    ResultAction.Rename -> R.string.action_rename
    ResultAction.Hide -> R.string.action_hide
    ResultAction.Unhide -> R.string.hidden_apps_unhide
    ResultAction.AppInfo -> R.string.action_app_info
    ResultAction.Uninstall -> R.string.action_uninstall
    ResultAction.UninstallUpdates -> R.string.action_uninstall_updates
}

internal fun ResultAction.glyph(): ImageVector = when (this) {
    ResultAction.Open -> ActionGlyphs.Open
    ResultAction.Call -> V2Glyphs.Phone
    ResultAction.Message -> V2Glyphs.Message
    ResultAction.Email -> V2Glyphs.Mail
    ResultAction.Share -> V2Glyphs.Share
    ResultAction.ShowInFolder -> V2Glyphs.Folder
    ResultAction.CopyLink -> CommandGlyphs.Link
    ResultAction.Directions -> V2Glyphs.Navigation
    ResultAction.AddToHome -> V2Glyphs.Plus
    ResultAction.Copy -> V2Glyphs.Copy
    ResultAction.AddToFavourites -> V2Glyphs.Star
    ResultAction.RemoveFromFavourites -> ActionGlyphs.Unfavourite
    ResultAction.EditTags -> V2Glyphs.Tag
    ResultAction.Customise, ResultAction.Rename -> V2Glyphs.Edit
    ResultAction.Hide -> ActionGlyphs.Hide
    ResultAction.Unhide -> FilterGlyphs.Eye
    ResultAction.AppInfo -> V2Glyphs.Info
    ResultAction.Uninstall, ResultAction.UninstallUpdates -> ActionGlyphs.Uninstall
}
