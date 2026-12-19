package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.components.v2RiseIn
import kotlinx.coroutines.launch

// The editor is a small form, so it takes the dialog's insets and rhythm rather than a list's.
private val EditorPadding = V2Spacing.dialogPadding
private val TitleGap = V2Spacing.sectionLabelGap
private val SectionGap = V2Spacing.dialogSpacing
private val EditorGap = V2Spacing.cardGap
private val ChipGap = V2Spacing.stackGap
private val ChipTextPadding = V2Spacing.cardGap
private val ChipOutlineWidth = V2Spacing.hairline
private val FieldHeight = V2Spacing.touchTarget
private val ButtonGap = V2Spacing.stackGap
private val ButtonHeight = V2Spacing.actionButtonHeight
private val ChipAreaMaxHeight = V2Spacing.chipAreaMaxHeight

/**
 * Saves the tags as an `ArrayList`, which a saved state bundle always accepts, whatever list the
 * edits produced. An empty list is saved too, so removing every tag survives a rotation.
 */
private val TagListSaver = Saver<List<String>, ArrayList<String>>(save = { tags -> ArrayList(tags) }, restore = { tags -> tags })

/**
 * Edits one result's tags: the current ones as removable chips and a field that adds more. A comma or
 * the keyboard's Done ends a tag; Save also keeps whatever is still in the field, so typing one tag
 * and tapping Save never loses it. Every tag follows [cleanTags]. Takes plain inputs, so previews
 * can draw it.
 */
@Composable
internal fun TagEditorContent(
    itemLabel: String,
    initialTags: List<String>,
    onSave: (List<String>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    focusFieldOnOpen: Boolean = true,
) {
    val colors = LauncherTheme.colors
    var tags by rememberSaveable(stateSaver = TagListSaver) { mutableStateOf(cleanTags(initialTags)) }
    var draft by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    fun commitDraft() {
        val input = addTypedTags(tags, draft, commitAll = true)
        tags = input.tags
        draft = input.remainder
    }

    if (focusFieldOnOpen) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .v2RiseIn()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = EditorPadding)
            .padding(top = EditorGap, bottom = EditorPadding),
    ) {
        Text(
            text = stringResource(R.string.tags_title, itemLabel),
            style = LauncherTheme.typography.cardHeader,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(TitleGap))
        Text(
            text = stringResource(R.string.tags_description),
            style = LauncherTheme.typography.subtitle,
            color = colors.text2,
        )
        Spacer(modifier = Modifier.height(SectionGap))
        if (tags.isEmpty()) {
            Text(
                text = stringResource(R.string.tags_empty),
                style = LauncherTheme.typography.body,
                color = colors.text3,
            )
        } else {
            // Bounded and scrolled, so many tags never push the field and Save under the keyboard.
            FlowRow(
                modifier = Modifier
                    .heightIn(max = ChipAreaMaxHeight)
                    .verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ChipGap),
                verticalArrangement = Arrangement.spacedBy(ChipGap),
            ) {
                tags.forEach { tag ->
                    TagChip(tag = tag, onRemove = { tags = tags - tag })
                }
            }
        }
        Spacer(modifier = Modifier.height(EditorGap))
        TagField(
            value = draft,
            onValueChange = { typed ->
                val input = addTypedTags(tags, typed, commitAll = false)
                tags = input.tags
                draft = input.remainder
            },
            onDone = ::commitDraft,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
        Spacer(modifier = Modifier.height(SectionGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap),
        ) {
            EditorButton(
                text = stringResource(R.string.tags_cancel),
                isPrimary = false,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            EditorButton(
                text = stringResource(R.string.tags_save),
                isPrimary = true,
                onClick = { onSave(addTypedTags(tags, draft, commitAll = true).tags) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TagChip(tag: String, onRemove: () -> Unit) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val enter = remember { Animatable(if (disabled) 1f else 0f) }
    val exit = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!disabled && enter.value < 1f) {
            enter.animateTo(1f, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        } else {
            enter.snapTo(1f)
        }
    }
    Row(
        modifier = Modifier
            .heightIn(min = MinTouchTarget)
            .graphicsLayer {
                val e = enter.value.coerceIn(0f, 1f)
                val x = exit.value.coerceIn(0f, 1f)
                alpha = e * (1f - x)
                val scale = (0.9f + 0.1f * e) * (1f - 0.08f * x)
                scaleX = scale
                scaleY = scale
            }
            .clip(LauncherTheme.shapes.chip)
            .background(colors.surfaceVariant)
            .border(ChipOutlineWidth, colors.separator, LauncherTheme.shapes.chip),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = tag,
            style = LauncherTheme.typography.subtitle,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(start = ChipTextPadding),
        )
        GlyphButton(
            glyph = LauncherGlyphs.Clear,
            contentDescription = stringResource(R.string.tags_remove, tag),
            onClick = {
                if (!removing) {
                    removing = true
                    scope.launch {
                        if (disabled) {
                            exit.snapTo(1f)
                        } else {
                            exit.animateTo(1f, tween(V2Motion.scrimExitMs, easing = V2Motion.surfaceEasing))
                        }
                        onRemove()
                    }
                }
            },
        )
    }
}

@Composable
private fun TagField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val textStyle = LauncherTheme.typography.body
    val fieldLabel = stringResource(R.string.tags_field_label)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .height(FieldHeight)
            .semantics { hintText = fieldLabel },
        singleLine = true,
        textStyle = textStyle.copy(color = colors.text),
        cursorBrush = SolidColor(colors.accent),
        // Done adds the tag and keeps the keyboard up, so several can be typed in a row.
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(LauncherTheme.shapes.field)
                    .background(colors.tile2)
                    .padding(start = EditorGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = stringResource(R.string.tags_field_placeholder),
                            style = textStyle,
                            color = colors.text3,
                            maxLines = 1,
                            // The field announces its label as a hint; this visible copy would be read twice.
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
                if (value.isNotBlank()) {
                    GlyphButton(glyph = ActionGlyphs.Add, contentDescription = stringResource(R.string.tags_add), onClick = onDone)
                } else {
                    Spacer(modifier = Modifier.width(EditorGap))
                }
            }
        },
    )
}

@Composable
private fun EditorButton(text: String, isPrimary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = modifier
            .heightIn(min = maxOf(MinTouchTarget, ButtonHeight))
            .clip(shape)
            .then(
                if (isPrimary) {
                    Modifier.background(colors.inverse)
                } else {
                    Modifier.background(colors.tile2).border(ChipOutlineWidth, colors.line, shape)
                },
            )
            .v2PressScale()
            .clickable(
                interactionSource = null,
                // The selection fill would hide the inverse fill, so the primary button darkens instead.
                indication = if (isPrimary) FillIndication(colors.separator) else selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = EditorPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = LauncherTheme.typography.title,
            color = if (isPrimary) colors.onInverse else colors.text,
            maxLines = 1,
        )
    }
}
