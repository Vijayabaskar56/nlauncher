package com.vijayabaskar.nlauncher.ui

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppSystemFlags
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.system.placeShareText
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlinx.coroutines.launch

private val SheetPadding = V2Spacing.pageMargin
private val HeaderGap = V2Spacing.cardGap
private val ActionDescriptionGap = V2Spacing.hairline * 2

/**
 * What a long press on a row opens: a sheet headed by the row, listing what can be done with it
 * (see [resultActions]). Back, a tap on the scrim or a swipe down closes it through [onDismiss].
 *
 * An app's install flags decide whether it can be uninstalled. They are read before the sheet is
 * composed, so it opens at its final height instead of growing a row a moment later.
 *
 * Every action runs when tapped. One that leaves the launcher or opens another sheet closes this
 * one at once; one that only changes settings (favourite, hide) slides it away.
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
    onAddToHome: suspend (InstalledApp) -> AddToHomeOutcome,
    onSaveTags: (LauncherResult, List<String>) -> Unit,
    onCustomize: (InstalledApp) -> Unit,
    onHide: (LauncherResult) -> Unit,
    onAppInfo: (InstalledApp) -> Boolean,
    onUninstall: (InstalledApp) -> Boolean,
    onDismiss: () -> Unit,
) {
    val flagsLoad by produceState<FlagsLoad>(initialValue = FlagsLoad.Pending, result.id) {
        value = FlagsLoad.Done((result as? AppResult)?.let { appResult -> loadSystemFlags(appResult.app) })
    }
    val flags = (flagsLoad as? FlagsLoad.Done ?: return).flags
    // Held for this opening: a favourite toggled here slides the sheet away, and the entry must not
    // flip to its opposite while it goes.
    val actions = remember(result.id, flags) {
        when (result) {
            is AppResult -> resultActions(
                kind = ActionTargetKind.App,
                isFavorite = isFavorite,
                isOnHome = isOnHome,
                // An app whose flags could not be read gets no uninstall entry rather than one that may fail.
                isSystemApp = flags?.isSystemApp ?: true,
                isUpdatedSystemApp = flags?.isUpdatedSystemApp ?: false,
            )
            is ShortcutResult -> resultActions(ActionTargetKind.Shortcut, isFavorite = isFavorite, hasOwnerApp = result.app != null)
            is SettingResult -> resultActions(ActionTargetKind.Setting, isFavorite = isFavorite)
            is CommandResult -> when (result.command) {
                is Calculation, is Conversion, is CurrencyConversion -> resultActions(ActionTargetKind.Answer)
                is WebSearch, is OpenLink -> resultActions(ActionTargetKind.Web)
            }
            is ContactResult -> contactActions(result.contact, isFavorite = isFavorite)
            is PlaceResult -> placeActions(isFavorite = isFavorite)
            is QuickActionResult, is AccessResult -> resultActions(ActionTargetKind.QuickAction)
            is ProviderResult -> resultActions(ActionTargetKind.Found, isFavorite = isFavorite)
        }
    }
    ActionSheet(
        result = result,
        actions = actions,
        tags = tags,
        icons = icons,
        iconStyleKey = iconStyleKey,
        onOpen = onOpen,
        onSetFavorite = onSetFavorite,
        onAddToHome = onAddToHome,
        onSaveTags = onSaveTags,
        onCustomize = onCustomize,
        onHide = onHide,
        onAppInfo = onAppInfo,
        onUninstall = onUninstall,
        onDismiss = onDismiss,
    )
}

/** Whether an app's install flags have been read yet; [Done] holds null when they could not be. */
private sealed interface FlagsLoad {
    data object Pending : FlagsLoad

    data class Done(val flags: AppSystemFlags?) : FlagsLoad
}

@Composable
private fun ActionSheet(
    result: LauncherResult,
    actions: List<ResultAction>,
    tags: List<String>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onOpen: (LauncherResult) -> Unit,
    onSetFavorite: (LauncherResult, Boolean) -> Unit,
    onAddToHome: suspend (InstalledApp) -> AddToHomeOutcome,
    onSaveTags: (LauncherResult, List<String>) -> Unit,
    onCustomize: (InstalledApp) -> Unit,
    onHide: (LauncherResult) -> Unit,
    onAppInfo: (InstalledApp) -> Boolean,
    onUninstall: (InstalledApp) -> Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val panelLabel = stringResource(R.string.action_panel_label, result.title)
    val sheetState = rememberV2SheetState()
    val scope = rememberCoroutineScope()
    // Back closes the whole sheet, tag editor included, dropping unsaved tags; the editor's Cancel
    // goes back to the list.
    var isEditingTags by rememberSaveable(result.id) { mutableStateOf(false) }

    fun slideAway() {
        sheetState.requestClose()
    }

    fun reportFailure(@StringRes message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun perform(action: ResultAction) {
        val app = result.ownerApp()
        when (action) {
            // Copying is what opening an answer's row does, so both run the row.
            ResultAction.Open, ResultAction.Copy -> {
                onOpen(result)
                sheetState.requestClose()
            }
            ResultAction.Call, ResultAction.Message, ResultAction.Email -> {
                // Run like the row's own buttons: as a quick action, which is never remembered as a pick.
                (result as? ContactResult)?.let { contact -> contactQuickActionResult(contact.contact, action) }?.let(onOpen)
                sheetState.requestClose()
            }
            ResultAction.Directions, ResultAction.Share -> {
                (result as? PlaceResult)?.place?.let { place ->
                    val actions = SystemActions(context)
                    if (action == ResultAction.Directions) {
                        actions.directions(place.name, place.latitude, place.longitude)
                    } else {
                        actions.share(placeShareText(place.name, place.latitude, place.longitude))
                    }
                }
                sheetState.requestClose()
            }
            ResultAction.AddToHome -> {
                scope.launch {
                    when (app?.let { target -> onAddToHome(target) }) {
                        AddToHomeOutcome.AlreadyThere -> Toast.makeText(context, R.string.action_add_to_home_already, Toast.LENGTH_SHORT).show()
                        AddToHomeOutcome.NoRoom -> Toast.makeText(context, R.string.action_add_to_home_no_room, Toast.LENGTH_SHORT).show()
                        AddToHomeOutcome.Added, null -> Unit
                    }
                    slideAway()
                }
            }
            ResultAction.AddToFavourites, ResultAction.RemoveFromFavourites -> {
                onSetFavorite(result, action == ResultAction.AddToFavourites)
                slideAway()
            }
            ResultAction.EditTags -> isEditingTags = true
            ResultAction.Customise -> {
                app?.let(onCustomize)
                sheetState.requestClose()
            }
            ResultAction.Hide -> {
                onHide(result)
                slideAway()
            }
            ResultAction.AppInfo -> {
                if (app != null && !onAppInfo(app)) reportFailure(R.string.action_app_info_failed)
                sheetState.requestClose()
            }
            ResultAction.Uninstall, ResultAction.UninstallUpdates -> {
                if (app != null && !onUninstall(app)) reportFailure(R.string.action_uninstall_failed)
                sheetState.requestClose()
            }
        }
    }

    val animationsDisabled = rememberAnimationsDisabled()
    ActionPanelSheet(sheetState = sheetState, title = panelLabel, onDismiss = onDismiss) {
        AnimatedContent(
            targetState = isEditingTags,
            transitionSpec = {
                if (animationsDisabled) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val enter = fadeIn(tween(V2Motion.menuEnterMs, easing = V2Motion.surfaceEasing)) +
                        slideInVertically(V2Motion.contentSlideSpring) { height -> height / 10 }
                    val exit = fadeOut(tween(V2Motion.menuExitMs, easing = V2Motion.surfaceEasing)) +
                        slideOutVertically(V2Motion.contentSlideSpring) { height -> height / 14 }
                    enter togetherWith exit
                }
            },
            label = "actionPanelBody",
        ) { editingTags ->
            if (editingTags) {
                TagEditorContent(
                    itemLabel = result.title,
                    initialTags = tags,
                    onSave = { newTags ->
                        onSaveTags(result, newTags)
                        slideAway()
                    },
                    onCancel = { isEditingTags = false },
                )
            } else {
                ActionPanelContent(
                    title = result.title,
                    subtitle = result.subtitle,
                    actions = actions,
                    onAction = ::perform,
                    icon = {
                        val metrics = LauncherTheme.metrics
                        ResultIcon(result = result, size = metrics.rowIconSize, icons = icons, iconStyleKey = iconStyleKey)
                    },
                )
            }
        }
    }
}

/** The app an action acts on: the row's app, or the app a shortcut belongs to. */
private fun LauncherResult.ownerApp(): InstalledApp? = when (this) {
    is AppResult -> app
    is ShortcutResult -> app
    is SettingResult, is CommandResult, is ProviderResult, is AccessResult -> null
}

/**
 * The launcher's bottom sheet: the theme's glass fill and sheet shape, a dimmed scrim and a slim
 * drag handle. It has no half-open stop, so a swipe down closes it in one move.
 */
@Composable
private fun ActionPanelSheet(
    sheetState: V2SheetState,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    V2BottomSheet(
        onDismiss = onDismiss,
        state = sheetState,
        title = title,
    ) {
        content()
    }
}

/** The panel's list: the row it was opened on, then one entry per action. Stateless, so previews can draw it. */
@Composable
internal fun ActionPanelContent(
    title: String,
    subtitle: String?,
    actions: List<ResultAction>,
    onAction: (ResultAction) -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val panelLabel = stringResource(R.string.action_panel_label, title)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .semantics { paneTitle = panelLabel }
            .padding(horizontal = SheetPadding)
            .padding(bottom = SheetPadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding)
                .padding(bottom = HeaderGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(modifier = Modifier.width(LauncherTheme.metrics.rowIconGap))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LauncherTheme.typography.cardHeader,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let { text ->
                    Text(
                        text = text,
                        style = LauncherTheme.typography.subtitle,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(ActionDescriptionGap))
        actions.forEach { action ->
            ActionRow(action = action, onClick = { onAction(action) })
        }
    }
}

@Composable
private fun ActionRow(action: ResultAction, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val isDestructive = action == ResultAction.Uninstall || action == ResultAction.UninstallUpdates
    val tint: Color = if (isDestructive) colors.accent else colors.textSecondary
    val description = if (action == ResultAction.Hide) stringResource(R.string.action_hide_description) else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = maxOf(metrics.rowHeight, MinTouchTarget))
            .clip(LauncherTheme.shapes.row)
            .v2PressScale()
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(metrics.rowIconSize), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = action.glyph(),
                // The label beside it names the action.
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(GlyphSize),
            )
        }
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ActionDescriptionGap)) {
            Text(
                text = stringResource(action.label()),
                style = LauncherTheme.typography.title,
                color = if (isDestructive) colors.accent else colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            description?.let { text ->
                Text(text = text, style = LauncherTheme.typography.subtitle, color = colors.textSecondary)
            }
        }
    }
}

@StringRes
private fun ResultAction.label(): Int = when (this) {
    ResultAction.Open -> R.string.action_open
    ResultAction.Call -> R.string.quick_action_call
    ResultAction.Message -> R.string.quick_action_message
    ResultAction.Email -> R.string.quick_action_email
    ResultAction.Directions -> R.string.action_directions
    ResultAction.Share -> R.string.quick_action_share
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
    ResultAction.Directions -> V2Glyphs.Navigation
    ResultAction.Share -> V2Glyphs.Send
    ResultAction.AddToHome -> ActionGlyphs.Add
    ResultAction.Copy -> ActionGlyphs.Copy
    ResultAction.AddToFavourites -> ActionGlyphs.Favourite
    ResultAction.RemoveFromFavourites -> ActionGlyphs.Unfavourite
    ResultAction.EditTags -> ActionGlyphs.Tag
    ResultAction.Customise -> ActionGlyphs.Customise
    ResultAction.Hide -> ActionGlyphs.Hide
    ResultAction.AppInfo -> ActionGlyphs.Info
    ResultAction.Uninstall, ResultAction.UninstallUpdates -> ActionGlyphs.Uninstall
}
