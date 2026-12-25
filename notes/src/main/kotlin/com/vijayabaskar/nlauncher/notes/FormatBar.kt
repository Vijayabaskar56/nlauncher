package com.vijayabaskar.nlauncher.notes

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.Mark
import com.vijayabaskar.nlauncher.notes.text.canIndent
import com.vijayabaskar.nlauncher.notes.text.canOutdent
import com.vijayabaskar.nlauncher.notes.text.indented
import com.vijayabaskar.nlauncher.notes.text.outdented
import com.vijayabaskar.nlauncher.notes.text.toggled
import com.vijayabaskar.nlauncher.notes.text.toggledKind
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.components.V2PopupMenuItem
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.components.v2PopupMenuCard
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlinx.coroutines.launch

/** The format bar's small menus, each standing [start] in from the side, over its button. */
internal enum class FormatMenu(@StringRes val label: Int, val start: Dp) {
    Heading(R.string.format_heading, 12.dp),
    Style(R.string.format_style, 52.dp),
    Lists(R.string.format_list, 100.dp),
}

private class FormatChoice(
    @StringRes val label: Int,
    val glyph: ImageVector? = null,
    val style: SpanStyle? = null,
    val isOn: Boolean? = null,
    val enabled: Boolean = true,
    val onPick: () -> Unit,
)

/** What the line and the words at the caret can become. What they already are is lit. */
@Composable
internal fun FormatBar(
    editor: EditorState,
    onMenu: (FormatMenu) -> Unit,
    onChange: ((EditorState) -> EditorState) -> Unit,
    onLink: () -> Unit,
    onImage: () -> Unit,
    onClose: () -> Unit,
) {
    val kind = editor.doc.lines[editor.doc.lineAt(editor.start)].kind
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    /** The menus stand over where their buttons are at rest, which is at the start. */
    fun open(menu: FormatMenu) {
        scope.launch { scroll.animateScrollTo(0) }
        onMenu(menu)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        Row(
            // On a narrow phone, or with everything larger, the last ones are scrolled to.
            modifier = Modifier.weight(1f).clip(LauncherTheme.shapes.pill).background(LauncherTheme.colors.tile).horizontalScroll(scroll),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val list = when (kind) {
                LineKind.Bullet -> NoteGlyphs.BulletList
                is LineKind.Numbered -> NoteGlyphs.NumberedList
                else -> NoteGlyphs.TaskList
            }
            FormatButton(NoteGlyphs.Heading, FormatMenu.Heading.label, kind is LineKind.Heading, opensMenu = true) { open(FormatMenu.Heading) }
            FormatButton(NoteGlyphs.Text, FormatMenu.Style.label, editor.marks.isNotEmpty(), opensMenu = true) { open(FormatMenu.Style) }
            FormatButton(list, FormatMenu.Lists.label, kind is LineKind.Item, opensMenu = true) { open(FormatMenu.Lists) }
            FormatButton(NoteGlyphs.Quote, R.string.format_quote, kind == LineKind.Quote) { onChange { it.toggledKind(LineKind.Quote) } }
            FormatButton(NoteGlyphs.InlineCode, R.string.format_code_block, kind is LineKind.Code) { onChange { it.toggledKind(LineKind.Code()) } }
            FormatButton(NoteGlyphs.Link, R.string.format_link, editor.link != null, onClick = onLink)
            FormatButton(V2Glyphs.Gallery, R.string.format_image, isOn = false, onClick = onImage)
        }
        V2IconButton(V2Glyphs.Close, stringResource(R.string.format_close), onClick = onClose, plate = V2IconPlate.Inverse, plateSize = V2Spacing.touchTarget, glyphSize = 20.dp)
    }
}

@Composable
private fun FormatButton(glyph: ImageVector, @StringRes label: Int, isOn: Boolean, opensMenu: Boolean = false, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val ink = if (isOn) colors.text else colors.text2
    Row(
        modifier = Modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .v2NamedButton(stringResource(label), onClick)
            .semantics { selected = isOn },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(30.dp).then(if (isOn) Modifier.background(colors.tile3, LauncherTheme.shapes.key) else Modifier), contentAlignment = Alignment.Center) {
            V2Icon(glyph, 20.dp, ink)
        }
        if (opensMenu) {
            Box(
                Modifier.size(7.dp, 4.dp).drawBehind {
                    drawPath(Path().apply { lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, ink, alpha = 0.7f)
                },
            )
        }
    }
}

/** The open [menu], standing on the format bar. A tap beside it, or Back, closes it. */
@Composable
internal fun BoxScope.FormatMenus(menu: FormatMenu?, editor: EditorState, onChange: ((EditorState) -> EditorState) -> Unit, onDismiss: () -> Unit) {
    BackHandler(enabled = menu != null, onBack = onDismiss)
    if (menu != null) {
        Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClick = onDismiss).clearAndSetSemantics { })
    }
    for (each in FormatMenu.entries) {
        val origin = TransformOrigin(0f, 1f)
        AnimatedVisibility(
            visible = menu == each,
            enter = fadeIn(V2Motion.enter()) + scaleIn(V2Motion.enter(), V2Motion.startScale, origin),
            exit = fadeOut(V2Motion.fast()) + scaleOut(V2Motion.fast(), V2Motion.startScale, origin),
            // Clear of the bar it belongs to.
            modifier = Modifier.align(Alignment.BottomStart).padding(start = each.start, bottom = V2Spacing.touchTarget + 18.dp),
        ) {
            val title = stringResource(each.label)
            Column(Modifier.v2PopupMenuCard().semantics { paneTitle = title }) {
                for (choice in choices(each, editor, LauncherTheme.colors.tile3, onChange)) {
                    V2PopupMenuItem(
                        label = stringResource(choice.label),
                        glyph = choice.glyph,
                        labelStyle = choice.style,
                        onClick = {
                            onDismiss()
                            choice.onPick()
                        },
                        enabled = choice.enabled && menu == each,
                        selected = choice.isOn,
                        modifier = Modifier.fillMaxWidth().alpha(if (choice.enabled) 1f else V2Spacing.disabledAlpha),
                    )
                }
            }
        }
    }
}

private fun choices(
    menu: FormatMenu,
    editor: EditorState,
    marked: Color,
    onChange: ((EditorState) -> EditorState) -> Unit,
): List<FormatChoice> {
    fun kind(label: Int, kind: LineKind, glyph: ImageVector? = null) =
        FormatChoice(label, glyph, isOn = editor.isKind(kind)) { onChange { it.toggledKind(kind) } }
    fun mark(label: Int, style: SpanStyle, mark: Mark) =
        FormatChoice(label, style = style, isOn = mark in editor.marks) { onChange { it.toggled(mark) } }
    return when (menu) {
        FormatMenu.Heading -> listOf(
            kind(R.string.format_heading1, LineKind.Heading(1)),
            kind(R.string.format_heading2, LineKind.Heading(2)),
            kind(R.string.format_heading3, LineKind.Heading(3)),
            FormatChoice(R.string.format_text, isOn = editor.isKind(LineKind.Text)) { if (!editor.isKind(LineKind.Text)) onChange { it.toggledKind(LineKind.Text) } },
        )
        FormatMenu.Style -> listOf(
            mark(R.string.format_bold, SpanStyle(fontWeight = FontWeight.Bold), Mark.Bold),
            mark(R.string.format_italic, SpanStyle(fontStyle = FontStyle.Italic), Mark.Italic),
            mark(R.string.format_strikethrough, SpanStyle(textDecoration = TextDecoration.LineThrough), Mark.Strikethrough),
            mark(R.string.format_underline, SpanStyle(textDecoration = TextDecoration.Underline), Mark.Underline),
            mark(R.string.format_highlight, SpanStyle(background = marked), Mark.Highlight),
            mark(R.string.format_code, SpanStyle(fontFamily = LauncherFonts.mono), Mark.Code),
        )
        FormatMenu.Lists -> listOf(
            kind(R.string.format_task, LineKind.Task(done = false), NoteGlyphs.TaskList),
            kind(R.string.format_bullet, LineKind.Bullet, NoteGlyphs.BulletList),
            kind(R.string.format_numbered, LineKind.Numbered(1), NoteGlyphs.NumberedList),
            FormatChoice(R.string.format_indent, V2Glyphs.ChevronRight, enabled = editor.doc.canIndent(editor.selectedLines)) { onChange(EditorState::indented) },
            FormatChoice(R.string.format_outdent, V2Glyphs.ArrowLeft, enabled = editor.doc.canOutdent(editor.selectedLines)) { onChange(EditorState::outdented) },
        )
    }
}
