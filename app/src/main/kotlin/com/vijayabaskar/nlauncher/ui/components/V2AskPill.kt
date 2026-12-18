package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface

/** The three v2 states of the search pill. */
enum class V2AskPillMode {
    /** Over the launcher: glass pill with a solid inverse trailing circle holding the overflow dots. */
    Resting,

    /** Keyboard up with nothing to run: solid inverse pill, muted placeholder, overflow dots. */
    Idle,

    /** Typing: inverse pill, active query and red cursor, optional action hint and red Enter. */
    Typing,
}

@Composable
fun V2AskPill(
    modifier: Modifier = Modifier,
    mode: V2AskPillMode = V2AskPillMode.Resting,
    query: String = "",
    placeholder: String = "Search",
    actionLabel: String? = null,
    showEnter: Boolean = actionLabel != null,
    onEnterClick: (() -> Unit)? = null,
    /** Opens the three-dot overflow menu; when null the button is drawn but inert. */
    onOverflowClick: (() -> Unit)? = null,
    /** Reports the overflow button's bounds in window coordinates so its menu can anchor there. */
    onOverflowAnchor: (Rect) -> Unit = {},
    onPillClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    /** When set, the field is a live text input the user can type into. */
    onQueryChange: ((String) -> Unit)? = null,
    onGo: (() -> Unit)? = null,
    fieldModifier: Modifier = Modifier,
    enterContentDescription: String? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val overflowLabel = stringResource(R.string.launcher_more_options)
    val shape = shapes.pill
    val resting = mode == V2AskPillMode.Resting
    val onInverse = !resting
    var pillModifier = modifier
        .height(V2Spacing.askPillHeight)
        .clip(shape)
    if (resting) {
        pillModifier = pillModifier.background(colors.glass).border(1.dp, colors.glassLine, shape)
    } else {
        pillModifier = pillModifier.background(colors.inverse)
    }
    // A labelled pill takes its tap on a layer behind the content: clickable plus
    // clearAndSetSemantics there makes one button named by the label, while the overflow button
    // drawn on top stays its own button.
    val pressState = rememberV2PressState()
    val labelledClick = onPillClick != null && contentDescription != null
    if (onPillClick != null) {
        pillModifier = pillModifier.v2PressLayer(pressState)
        if (!labelledClick) {
            pillModifier = pillModifier
                .v2PressTracking(pressState)
                .clickable(role = Role.Button, onClick = onPillClick)
        }
    } else if (contentDescription != null) {
        pillModifier = pillModifier.semantics { this.contentDescription = contentDescription }
    }
    Box(modifier = pillModifier) {
        if (labelledClick) {
            Box(
                Modifier
                    .matchParentSize()
                    .v2PressTracking(pressState)
                    .clickable(role = Role.Button, onClick = onPillClick!!)
                    .clearAndSetSemantics { this.contentDescription = contentDescription!! },
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 22.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.size(V2Spacing.markSize))
            if (onQueryChange != null) {
            val fieldColor = when {
                mode == V2AskPillMode.Typing -> colors.onInverse
                resting -> colors.text2
                else -> colors.onInverse2
            }
            val textStyle = (if (mode == V2AskPillMode.Typing) typography.queryActive else typography.query)
                .copy(color = fieldColor)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).then(fieldModifier),
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo?.invoke() }),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = typography.query,
                                color = fieldColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                        innerTextField()
                    }
                },
            )
        } else {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (mode == V2AskPillMode.Typing) {
                    Text(
                        text = query,
                        style = typography.queryActive,
                        color = colors.onInverse,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        Modifier
                            .size(width = 2.dp, height = 22.dp)
                            .background(colors.accent),
                    )
                } else {
                    Text(
                        text = placeholder,
                        style = typography.query,
                        color = if (resting) colors.text2 else colors.onInverse2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // A pill with its own label reads that alone, not label plus placeholder.
                        modifier = if (contentDescription != null) Modifier.clearAndSetSemantics {} else Modifier,
                    )
                }
            }
        }
        if (mode == V2AskPillMode.Typing && actionLabel != null) {
            Text(
                text = actionLabel.uppercase(),
                style = typography.accessory,
                color = colors.onInverse2,
                maxLines = 1,
            )
        }
        val trailingShape = shapes.pill
        if (mode == V2AskPillMode.Typing && showEnter) {
            var enterModifier = Modifier
                .size(V2Spacing.touchTarget)
                .v2PopOnChange(key = enterContentDescription ?: actionLabel)
                .v2PressScale()
                .clickable(role = Role.Button, onClick = { onEnterClick?.invoke() })
            if (enterContentDescription != null) {
                // Cleared after the click so the button itself carries the name, not a child node.
                enterModifier = enterModifier.clearAndSetSemantics { this.contentDescription = enterContentDescription }
            }
            Box(modifier = enterModifier, contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(V2Spacing.lens)
                        .clip(trailingShape)
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    V2Icon(V2Glyphs.Return, 20.dp, colors.onAccent)
                }
            }
        } else {
            // A 48 dp touch target around the 44 dp trailing circle keeps the glyph centred.
            var overflowModifier = Modifier
                .size(V2Spacing.touchTarget)
                .clip(trailingShape)
            if (onOverflowClick != null) {
                overflowModifier = overflowModifier
                    .v2PressScale()
                    .clickable(role = Role.Button, onClick = onOverflowClick)
            }
            // clearAndSetSemantics after the click names the button itself, not a child node.
            overflowModifier = overflowModifier
                .clearAndSetSemantics { this.contentDescription = overflowLabel }
                .onGloballyPositioned { coordinates -> onOverflowAnchor(coordinates.boundsInWindow()) }
            Box(modifier = overflowModifier, contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(V2Spacing.lens)
                        .clip(trailingShape)
                        .then(if (resting) Modifier.background(colors.inverse) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    V2Icon(V2Glyphs.MoreDots, 22.dp, colors.onInverse)
                }
            }
        }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 22.dp)
                .size(V2Spacing.markSize)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            V2AiMark(onInverse = onInverse)
        }
    }
}

/** The sample keyboard, 412 x 230, drawn from the v2 keyboard tokens. */
@Composable
fun V2Keyboard(
    modifier: Modifier = Modifier,
    showNumberRow: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.kbd)
            .border(width = 1.dp, color = colors.line, shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp))
            .padding(start = 5.dp, top = 10.dp, end = 5.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (showNumberRow) {
            Row(Modifier.fillMaxWidth().height(V2Spacing.keyHeight), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (key in "1234567890".map { it.toString() }) Keycap(key, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().height(V2Spacing.keyHeight), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (key in "qwertyuiop".map { it.toString() }) Keycap(key, Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().height(V2Spacing.keyHeight).padding(horizontal = 19.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (key in "asdfghjkl".map { it.toString() }) Keycap(key, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().height(V2Spacing.keyHeight), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ModifierKeycap(Modifier.width(52.dp)) { V2Icon(V2Glyphs.Shift, 20.dp, colors.text) }
            for (key in "zxcvbnm".map { it.toString() }) Keycap(key, Modifier.weight(1f))
            ModifierKeycap(Modifier.width(52.dp)) { V2Icon(V2Glyphs.Backspace, 20.dp, colors.text) }
        }
        Row(Modifier.fillMaxWidth().height(V2Spacing.keyHeight), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ModifierKeycap(Modifier.width(52.dp)) {
                Text("?123", style = typography.accessory, color = colors.text2, maxLines = 1)
            }
            ModifierKeycap(Modifier.width(40.dp)) { KeyLabel(",") }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(V2Spacing.keyHeight)
                    .background(colors.key, shapes.key),
                contentAlignment = Alignment.Center,
            ) {
                Text("SPACE", style = typography.accessory, color = colors.text3, maxLines = 1)
            }
            ModifierKeycap(Modifier.width(40.dp)) { KeyLabel(".") }
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(V2Spacing.keyHeight)
                    .background(colors.inverse, shapes.key),
                contentAlignment = Alignment.Center,
            ) {
                V2Icon(V2Glyphs.Return, 20.dp, colors.onInverse)
            }
        }
        Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 108.dp, height = 4.dp).background(colors.text3, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun Keycap(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(V2Spacing.keyHeight).background(LauncherTheme.colors.key, LauncherTheme.shapes.key),
        contentAlignment = Alignment.Center,
    ) {
        KeyLabel(label)
    }
}

@Composable
private fun KeyLabel(label: String) {
    Text(label, style = LauncherTheme.typography.key, color = LauncherTheme.colors.text, maxLines = 1)
}

@Composable
private fun ModifierKeycap(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.height(V2Spacing.keyHeight).background(LauncherTheme.colors.key2, LauncherTheme.shapes.key),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Preview(name = "Ask pill / dark", widthDp = 412, heightDp = 240, showBackground = true)
@Composable
private fun AskPillPreview() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Column(Modifier.background(LauncherTheme.colors.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Resting)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Idle)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Typing, query = "ch", actionLabel = "Open Chrome")
        }
    }
}

@Preview(name = "Keyboard / dark", widthDp = 412, heightDp = 230)
@Composable
private fun KeyboardPreview() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        V2Keyboard()
    }
}
