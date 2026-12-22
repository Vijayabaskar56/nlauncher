package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppSystemFlags
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState

/**
 * What a long press on a row opens: a sheet headed by the row, listing what can be done with it
 * (see [resultActions]). Back, a tap on the scrim or a swipe down closes it through [onDismiss].
 *
 * It draws at once. Whether an app can be uninstalled takes a question to the system, so that entry
 * joins at the end of the list when [loadSystemFlags] answers.
 *
 * An action that only changes settings (favourite, hide, tags) runs on the tap, so nothing can lose
 * it, and the sheet then closes. One that leads somewhere else runs once the sheet has closed and
 * [onDismiss] has been called; what came of it is the caller's to say (see [ActionMessages]).
 */
@Composable
fun ResultActionPanel(
    result: LauncherResult,
    /** Read from the live settings, not from [result], which is a snapshot from the long press. */
    isFavorite: Boolean,
    isOnHome: Boolean,
    tags: List<String>,
    loadSystemFlags: suspend (InstalledApp) -> AppSystemFlags?,
    icons: RowIcons,
    iconStyleKey: Any?,
    onOpen: (LauncherResult) -> Unit,
    onSetFavorite: (LauncherResult, Boolean) -> Unit,
    onAddToHome: (InstalledApp) -> Unit,
    onSaveTags: (LauncherResult, List<String>) -> Unit,
    onCustomize: (InstalledApp) -> Unit,
    onHide: (LauncherResult) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
) {
    // Held for this opening: a favourite toggled here slides the sheet away, and the entry must not
    // flip to its opposite while it goes.
    val actions = remember(result.id) { actionsAtOnce(result, isFavorite = isFavorite, isOnHome = isOnHome) }
    // An app whose flags could not be read gets no uninstall entry rather than one that may fail.
    val uninstall by produceState<ResultAction?>(initialValue = null, result.id) {
        val flags = (result as? AppResult)?.let { appResult -> loadSystemFlags(appResult.app) }
        value = flags?.let { uninstallAction(it.isSystemApp, it.isUpdatedSystemApp) }
    }
    val sheetState = rememberV2SheetState()
    var isEditingTags by rememberSaveable(result.id) { mutableStateOf(false) }
    val tagEditor = rememberSaveable(result.id, saver = TagEditorState.Saver) { TagEditorState(tags) }

    fun perform(action: ResultAction) {
        val app = result.ownerApp()
        when (action) {
            // Copying is what opening an answer's row does, so both run the row.
            ResultAction.Open, ResultAction.Copy -> sheetState.closeThen { onOpen(result) }
            ResultAction.Call, ResultAction.Message, ResultAction.Email -> sheetState.closeThen {
                // Run like the row's own buttons: as a quick action, which is never remembered as a pick.
                (result as? ContactResult)?.let { contact -> contactQuickActionResult(contact.contact, action) }?.let(onOpen)
            }
            ResultAction.AddToHome -> sheetState.closeThen { app?.let(onAddToHome) }
            ResultAction.AddToFavourites, ResultAction.RemoveFromFavourites -> {
                onSetFavorite(result, action == ResultAction.AddToFavourites)
                sheetState.requestClose()
            }
            ResultAction.EditTags -> isEditingTags = true
            ResultAction.Customise -> sheetState.closeThen { app?.let(onCustomize) }
            ResultAction.Hide -> {
                onHide(result)
                sheetState.requestClose()
            }
            ResultAction.AppInfo -> sheetState.closeThen { app?.let(onAppInfo) }
            ResultAction.Uninstall, ResultAction.UninstallUpdates -> sheetState.closeThen { app?.let(onUninstall) }
        }
    }

    val animationsDisabled = rememberAnimationsDisabled()
    val slidePx = with(LocalDensity.current) { V2Motion.pageSlide.roundToPx() }
    V2BottomSheet(
        onDismiss = onDismiss,
        state = sheetState,
        title = stringResource(R.string.action_panel_label, result.title),
    ) {
        // Inside the sheet, so it comes before the sheet's own Back. The edit stays in [tagEditor]
        // until the sheet closes; Cancel is the way to drop it.
        BackHandler(enabled = isEditingTags) { isEditingTags = false }
        AnimatedContent(
            targetState = isEditingTags,
            transitionSpec = { tagEditorTransform(toEditor = targetState, slidePx, animationsDisabled) },
            label = "actionPanelBody",
        ) { editingTags ->
            if (editingTags) {
                TagEditorContent(
                    itemLabel = result.title,
                    state = tagEditor,
                    onSave = { newTags ->
                        onSaveTags(result, newTags)
                        sheetState.requestClose()
                    },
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
                    lateAction = uninstall,
                    onAction = ::perform,
                    icon = { ResultIcon(result = result, size = V2Spacing.leadingPlate, icons = icons, iconStyleKey = iconStyleKey) },
                )
            }
        }
    }
}

/** Every action for [result] that needs nothing asked of the system. */
private fun actionsAtOnce(result: LauncherResult, isFavorite: Boolean, isOnHome: Boolean): List<ResultAction> = when (result) {
    // As a system app, which leaves the uninstall entry out until the flags say otherwise.
    is AppResult -> resultActions(ActionTargetKind.App, isFavorite = isFavorite, isOnHome = isOnHome, isSystemApp = true)
    is ShortcutResult -> resultActions(ActionTargetKind.Shortcut, isFavorite = isFavorite, hasOwnerApp = result.app != null)
    is SettingResult -> resultActions(ActionTargetKind.Setting, isFavorite = isFavorite)
    is CommandResult -> resultActions(if (result.isAnswer) ActionTargetKind.Answer else ActionTargetKind.Web)
    is ContactResult -> contactActions(result.contact, isFavorite = isFavorite)
    is QuickActionResult, is AccessResult -> resultActions(ActionTargetKind.QuickAction)
    is ProviderResult -> resultActions(ActionTargetKind.Found, isFavorite = isFavorite)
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
private fun LauncherResult.ownerApp(): InstalledApp? = when (this) {
    is AppResult -> app
    is ShortcutResult -> app
    is SettingResult, is CommandResult, is ProviderResult, is AccessResult -> null
}

/** The list gives way to the tag editor as one page to another, and the same way back in reverse. */
private fun tagEditorTransform(toEditor: Boolean, slidePx: Int, animationsDisabled: Boolean): ContentTransform {
    if (animationsDisabled) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
    val enterFrom = if (toEditor) slidePx else -slidePx
    val enter = fadeIn(tween(V2Motion.contentFadeInMs, easing = V2Motion.surfaceEasing)) +
        slideInVertically(V2Motion.contentSlideSpring) { enterFrom }
    val exit = fadeOut(tween(V2Motion.contentFadeOutMs, easing = V2Motion.surfaceEasing)) +
        slideOutVertically(V2Motion.contentSlideSpring) { -enterFrom }
    // The sheet clips to its own shape; a clip here would cut the page that slides.
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false))
}

/**
 * The panel's list: the row it was opened on, then one entry per action, and [lateAction] at the end
 * as soon as it is known. Stateless, so previews can draw it.
 */
@Composable
internal fun ActionPanelContent(
    title: String,
    subtitle: String?,
    actions: List<ResultAction>,
    onAction: (ResultAction) -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    lateAction: ResultAction? = null,
) {
    val panelLabel = stringResource(R.string.action_panel_label, title)
    val animationsDisabled = rememberAnimationsDisabled()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .semantics { paneTitle = panelLabel }
            .padding(bottom = V2Spacing.pageMargin),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = V2Spacing.sheetPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
        ) {
            // The header's own space under itself, so the two are centred on each other.
            Box(modifier = Modifier.padding(bottom = V2Spacing.pageRowGap)) { icon() }
            V2SheetHeader(title = title, subtitle = subtitle, horizontalPadding = 0.dp, modifier = Modifier.weight(1f))
        }
        actions.forEach { action ->
            ActionRow(action = action, onClick = { onAction(action) })
        }
        AnimatedVisibility(
            visible = lateAction != null,
            enter = if (animationsDisabled) {
                EnterTransition.None
            } else {
                fadeIn(tween(V2Motion.addMs, easing = V2Motion.smallStateEasing)) +
                    expandVertically(tween(V2Motion.addMs, easing = V2Motion.smallStateEasing), expandFrom = Alignment.Top)
            },
            exit = ExitTransition.None,
        ) {
            lateAction?.let { action -> ActionRow(action = action, onClick = { onAction(action) }) }
        }
    }
}

@Composable
private fun ActionRow(action: ResultAction, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val isDestructive = action == ResultAction.Uninstall || action == ResultAction.UninstallUpdates
    val ink = if (isDestructive) colors.accent else colors.text
    V2SettingsRow(
        title = stringResource(action.label()),
        subtitle = if (action == ResultAction.Hide) stringResource(R.string.action_hide_description) else null,
        leading = { V2Icon(action.glyph(), V2Spacing.pageGlyph, ink) },
        titleColor = ink,
        trailing = V2SettingsTrailing.None,
        horizontalPadding = V2Spacing.sheetPadding,
        onClick = onClick,
    )
}

@StringRes
private fun ResultAction.label(): Int = when (this) {
    ResultAction.Open -> R.string.action_open
    ResultAction.Call -> R.string.quick_action_call
    ResultAction.Message -> R.string.quick_action_message
    ResultAction.Email -> R.string.quick_action_email
    ResultAction.AddToHome -> R.string.home_add_to_home
    ResultAction.Copy -> R.string.action_copy
    ResultAction.AddToFavourites -> R.string.action_add_favourite
    ResultAction.RemoveFromFavourites -> R.string.action_remove_favourite
    ResultAction.EditTags -> R.string.action_edit_tags
    ResultAction.Customise -> R.string.action_customise
    ResultAction.Hide -> R.string.action_hide
    ResultAction.AppInfo -> R.string.action_app_info
    ResultAction.Uninstall -> R.string.action_uninstall
    ResultAction.UninstallUpdates -> R.string.action_uninstall_updates
}

private fun ResultAction.glyph(): ImageVector = when (this) {
    ResultAction.Open -> ActionGlyphs.Open
    ResultAction.Call -> V2Glyphs.Phone
    ResultAction.Message -> V2Glyphs.Message
    ResultAction.Email -> V2Glyphs.Mail
    ResultAction.AddToHome -> V2Glyphs.Plus
    ResultAction.Copy -> V2Glyphs.Copy
    ResultAction.AddToFavourites -> V2Glyphs.Star
    ResultAction.RemoveFromFavourites -> ActionGlyphs.Unfavourite
    ResultAction.EditTags -> V2Glyphs.Tag
    ResultAction.Customise -> V2Glyphs.Edit
    ResultAction.Hide -> ActionGlyphs.Hide
    ResultAction.AppInfo -> V2Glyphs.Info
    ResultAction.Uninstall, ResultAction.UninstallUpdates -> ActionGlyphs.Uninstall
}
