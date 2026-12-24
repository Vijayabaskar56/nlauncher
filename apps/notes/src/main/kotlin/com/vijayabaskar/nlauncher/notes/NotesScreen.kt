package com.vijayabaskar.nlauncher.notes

import android.content.ClipData
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.notes.pad.PadState
import com.vijayabaskar.nlauncher.notes.pad.Turn
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.gapAbove
import com.vijayabaskar.nlauncher.notes.text.gapBelow
import com.vijayabaskar.nlauncher.notes.text.linkAddress
import com.vijayabaskar.nlauncher.notes.text.moved
import com.vijayabaskar.nlauncher.notes.text.toHtml
import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import com.vijayabaskar.nlauncher.notes.text.toPlainText
import com.vijayabaskar.nlauncher.notes.text.withLink
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2MessageWindowMs
import kotlinx.coroutines.delay

/** The app: the pad with the open note on top, or all notes, and what opens over them. */
@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isStill by rememberUpdatedState(rememberAnimationsDisabled())
    val field = remember { NoteFieldState() }
    val pictures = remember(viewModel) { NotePictures(viewModel.images) }
    val grow = remember { Grow(scope, animates = { !isStill }) }
    // The note that came up by the pad's own last move.
    var landed by remember { mutableStateOf<String?>(null) }
    val pad = remember(viewModel) {
        PadState(
            scope = scope,
            animates = { !isStill },
            has = { turn -> viewModel.hasPage(if (turn == Turn.Previous) -1 else 1) },
            turned = { by ->
                viewModel.turn(by)
                landed = viewModel.openNote?.id
            },
            torn = {
                haptic.performV2Haptic(V2HapticType.Drop)
                viewModel.openNote?.let { open -> viewModel.tearOff(setOf(open.id)) }
                landed = viewModel.openNote?.id
            },
        )
    }
    val isOnPad = viewModel.page == NotesPage.Pad
    var menu by remember { mutableStateOf<FormatMenu?>(null) }

    // The note a picker was opened for: the app may be closed behind it, and come back to another one.
    var askedFor by rememberSaveable { mutableStateOf("") }
    val pickImage = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addImage(askedFor, context.contentResolver, uri)
    }
    fun addImage() {
        askedFor = viewModel.openNote?.id ?: return
        pickImage.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    }
    fun share(notes: List<Note>) {
        if (!context.share(notes)) viewModel.say(NotesNotice.TooLong)
    }
    fun showAll() {
        // A second Back may come before the first is drawn.
        if (viewModel.page != NotesPage.Pad) return
        pad.finish()
        field.stopWriting()
        viewModel.showAll(sorts = grow.leave())
    }

    // A note asked for from outside, or a new one, leaves nothing half turned. One the pad has brought up itself
    // may have the next turn under way.
    LaunchedEffect(viewModel.openNote?.id, isOnPad) {
        if (!isOnPad || viewModel.openNote?.id != landed) {
            pad.reset()
            landed = null
        }
        if (isOnPad) grow.stay()
    }
    LaunchedEffect(viewModel.isFormatting, field.isWriting, isOnPad) {
        if (!viewModel.isFormatting || !field.isWriting) menu = null
    }
    var wasWriting by remember { mutableStateOf(false) }
    LaunchedEffect(field.isWriting) {
        // The bar has nothing to format without a caret.
        if (wasWriting && !field.isWriting) viewModel.isFormatting = false
        wasWriting = field.isWriting
    }

    BackHandler(enabled = isOnPad, onBack = ::showAll)
    BackHandler(enabled = isOnPad && viewModel.find != null, onBack = viewModel::endFind)
    BackHandler(enabled = !isOnPad && viewModel.query.isNotEmpty()) { viewModel.query = "" }
    BackHandler(enabled = !isOnPad && viewModel.picked != null, onBack = viewModel::endPicking)

    val keyboard = WindowInsets.ime.only(WindowInsetsSides.Bottom)
    val bars = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
        val page = Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .windowInsetsPadding(WindowInsets.statusBars.add(WindowInsets(top = 4.dp)).only(WindowInsetsSides.Top))
        if (!isOnPad || grow.isMoving) {
            val bottom = keyboard.union(bars).union(WindowInsets(bottom = 26.dp)).asPaddingValues().calculateBottomPadding()
            AllNotes(viewModel, grow, bottom, onShare = ::share, modifier = page)
        }
        if (isOnPad || grow.isMoving) {
            val room = keyboard.add(WindowInsets(bottom = 10.dp)).union(bars.add(WindowInsets(bottom = 16.dp))).union(WindowInsets(bottom = 40.dp))
            Box(page.windowInsetsPadding(room.only(WindowInsetsSides.Bottom))) {
                PadPage(
                    viewModel, pad, field, pictures, grow,
                    PadActions(
                        onAll = ::showAll,
                        onActions = {
                            // For the page that is coming up, whose landing would close them.
                            pad.finish()
                            viewModel.sheet = NotesSheet.Actions
                        },
                        onNew = { viewModel.startNote() },
                        onMenu = { menu = it.takeIf { it != menu } },
                        onLink = { viewModel.dialog = NotesDialog.EditLink },
                        onImage = ::addImage,
                    ),
                )
                viewModel.openNote?.let { open -> FormatMenus(menu, open.editor, onChange = { viewModel.change(it) }, onDismiss = { menu = null }) }
            }
        }

        Sheets(viewModel, pad, askFor = { id -> askedFor = id }, askedFor = { askedFor }, addImage = ::addImage, share = { share(listOf(it)) })
        Dialogs(viewModel)
        val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
        val above = if (isOnPad) PILL_ON_PAD else PILL_ON_CARDS
        val overKeyboard = keyboard.add(WindowInsets(bottom = PILL_OVER_KEYBOARD)).takeIf { keyboard.asPaddingValues().calculateBottomPadding() > 0.dp }
        NoticePill(
            viewModel,
            saveFailed,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding((overKeyboard ?: WindowInsets(bottom = 0.dp)).union(WindowInsets(bottom = above))),
        )
    }
}

/** How far the pill stands from the bottom edge: clear of the pad's foot, of New and the tools, and of the format bar. */
private val PILL_ON_PAD = 116.dp
private val PILL_ON_CARDS = 118.dp
private val PILL_OVER_KEYBOARD = 72.dp

@Composable
private fun Sheets(viewModel: NotesViewModel, pad: PadState, askFor: (String) -> Unit, askedFor: () -> String, addImage: () -> Unit, share: (Note) -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val saveMarkdown = rememberLauncherForActivityResult(CreateDocument("text/markdown")) { uri ->
        if (uri != null) viewModel.export(askedFor(), context.contentResolver, uri) { note -> note.doc.toMarkdown() }
    }
    val saveText = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.export(askedFor(), context.contentResolver, uri) { note -> note.doc.toPlainText() }
    }
    val onDismiss = { viewModel.sheet = null }
    val open = viewModel.openNote
    val now = remember(viewModel.sheet) { viewModel.now() }
    when (val sheet = viewModel.sheet) {
        NotesSheet.Actions -> if (open != null) {
            val doc = open.editor.doc
            val line = doc.lineAt(open.editor.start)
            fun move(gap: Int?): (() -> Unit)? = gap?.takeIf { open.isCaretPlaced }?.let { { viewModel.change { it.moved(line, gap) } } }
            val canAddToHome = remember { ShortcutManagerCompat.isRequestPinShortcutSupported(context) }
            ActionsSheet(
                note = open.note,
                hidesContent = settings?.hideContent == true,
                actions = NoteActions(
                    onPin = { viewModel.togglePins(setOf(open.id)) },
                    onShare = { share(open.note) },
                    onFind = viewModel::startFind,
                    onCopy = { viewModel.sheet = NotesSheet.CopyAs },
                    onDuplicate = viewModel::duplicate,
                    onExport = { viewModel.sheet = NotesSheet.Export },
                    onAddToHome = if (canAddToHome) ({ HomeShortcuts(context).add(open.note) }) else null,
                    onAddImage = addImage,
                    onMoveUp = move(doc.gapAbove(line)),
                    onMoveDown = move(doc.gapBelow(line)),
                    onHide = viewModel::setHideContent,
                    onTearOff = pad::tear,
                    onDelete = { viewModel.delete(open.id) },
                ),
                onDismiss = onDismiss,
            )
        }
        NotesSheet.CopyAs -> ChoiceSheet(
            title = stringResource(R.string.action_copy_as),
            choices = listOf<Pair<String, (NoteDoc) -> ClipData>>(
                stringResource(R.string.format_markdown) to { doc -> ClipData.newPlainText(null, doc.toMarkdown()) },
                stringResource(R.string.format_plain) to { doc -> ClipData.newPlainText(null, doc.toPlainText()) },
                stringResource(R.string.format_html) to { doc -> ClipData.newHtmlText(null, doc.toPlainText(), doc.toHtml()) },
            ).map { (label, clip) ->
                label to {
                    val doc = viewModel.openNote?.editor?.doc ?: NoteDoc.Empty
                    when {
                        !context.copy(clip(doc)) -> viewModel.say(NotesNotice.TooLong)
                        // Later versions of Android say so themselves.
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> viewModel.say(NotesNotice.Copied)
                    }
                }
            },
            onDismiss = onDismiss,
        )
        NotesSheet.Export -> {
            val name = exportName(open?.note?.title.orEmpty(), fallback = stringResource(R.string.notes_title))
            fun export(launcher: ActivityResultLauncher<String>, extension: String) {
                askFor(open?.id ?: return)
                launcher.launch("$name.$extension")
            }
            ChoiceSheet(
                title = stringResource(R.string.action_export),
                choices = listOf(
                    stringResource(R.string.format_file_markdown) to { export(saveMarkdown, "md") },
                    stringResource(R.string.format_file_text) to { export(saveText, "txt") },
                ),
                onDismiss = onDismiss,
            )
        }
        NotesSheet.TornOff -> TornOffSheet(viewModel.torn, now, viewModel::putBack, onDelete = { viewModel.delete(it.id) }, onDismiss)
        NotesSheet.Trash -> RecentlyDeletedSheet(viewModel.trash, now, viewModel::putBack, onDeleteAll = { viewModel.dialog = NotesDialog.DeleteForGood(viewModel.trash) }, onDismiss)
        is NotesSheet.Link -> LinkSheet(
            sheet.words,
            sheet.address,
            onEdit = {
                // The dialog edits the link the caret is in.
                viewModel.select(sheet.at, sheet.at)
                viewModel.dialog = NotesDialog.EditLink
            },
            onOpen = { context.openLink(sheet.address) },
            onDismiss,
        )
        null -> Unit
    }
}

@Composable
private fun Dialogs(viewModel: NotesViewModel) {
    val onDismiss = { viewModel.dialog = null }
    when (val dialog = viewModel.dialog) {
        NotesDialog.EditLink -> LinkDialog(
            address = viewModel.openNote?.editor?.link,
            onSave = { typed -> linkAddress(typed)?.let { address -> viewModel.change { it.withLink(address) } } },
            onRemove = { viewModel.change { it.withLink(null) } },
            onDismiss = onDismiss,
        )
        NotesDialog.DeletePicked -> {
            val ids = viewModel.picked?.ids.orEmpty()
            ConfirmDelete(
                title = pluralStringResource(R.plurals.delete_all_title, ids.size, ids.size),
                about = stringResource(R.string.delete_all_about),
                confirm = stringResource(R.string.delete_all_confirm),
                onConfirm = { viewModel.delete(ids) },
                onDismiss = onDismiss,
            )
        }
        is NotesDialog.DeleteForGood -> ConfirmDelete(
            title = stringResource(R.string.purge_title),
            about = stringResource(R.string.purge_about),
            confirm = stringResource(R.string.purge_confirm),
            onConfirm = { viewModel.deleteForGood(dialog.notes) },
            onDismiss = onDismiss,
        )
        null -> Unit
    }
}

@Composable
private fun NoticePill(viewModel: NotesViewModel, saveFailed: Boolean, modifier: Modifier) {
    val notice = viewModel.notice
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    // It waits for a passing notice, and then stays until someone has read it.
    val wasUnreadable = notice == null && settings?.wasUnreadable == true
    val windowMs = v2MessageWindowMs(hasAction = notice is NotesNotice.Taken)
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        delay(windowMs)
        viewModel.dismissNotice()
    }
    V2MessagePill(
        message = when {
            notice != null -> said(notice)
            wasUnreadable -> stringResource(R.string.said_unreadable)
            saveFailed -> stringResource(R.string.notes_save_failed)
            else -> null
        },
        actionLabel = when {
            notice is NotesNotice.Taken -> stringResource(R.string.note_undo)
            wasUnreadable -> stringResource(R.string.said_ok)
            else -> null
        },
        onAction = if (wasUnreadable) viewModel::dismissUnreadable else viewModel::undoTaking,
        modifier = modifier,
    )
}

@Composable
private fun said(notice: NotesNotice): String = when (notice) {
    is NotesNotice.Taken -> notice.notes.size.let { count ->
        when {
            notice.torn -> if (count == 1) stringResource(R.string.said_torn) else pluralStringResource(R.plurals.said_torn_many, count, count)
            count == 1 -> stringResource(R.string.said_deleted)
            notice.wereAll -> stringResource(R.string.said_deleted_all)
            else -> pluralStringResource(R.plurals.said_deleted_many, count, count)
        }
    }
    is NotesNotice.TextSize -> stringResource(R.string.size_percent, notice.percent)
    is NotesNotice.Exported -> stringResource(if (notice.worked) R.string.note_exported else R.string.note_export_failed)
    NotesNotice.Missing -> stringResource(R.string.note_missing)
    NotesNotice.PutBack -> stringResource(R.string.said_put_back)
    NotesNotice.Duplicated -> stringResource(R.string.said_duplicated)
    NotesNotice.PictureFailed -> stringResource(R.string.note_picture_failed)
    NotesNotice.Copied -> stringResource(R.string.note_copied)
    NotesNotice.TooLong -> stringResource(R.string.said_too_long)
}
