package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface

/** The three v2 states of the search pill. */
enum class V2AskPillMode {
    /** Over the launcher: glass pill with a solid inverse trailing circle holding the overflow dots. */
    Resting,

    /** Keyboard up with nothing to run: solid inverse pill, muted placeholder, overflow dots. */
    Idle,

    /** Typing: inverse pill, active query and ink cursor, optional action hint and red Enter. */
    Typing,
}

/**
 * The search pill. It carries one red at a time: the mark's centre, until a red Enter shows and
 * the centre turns grey. The change is a cut, since red never animates.
 */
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
    /** The centre dot of the leading mark; Home, which carries no red, passes a grey. */
    markCentre: Color = LauncherTheme.colors.accent,
    /** When set, the field is a live text input the user can type into. */
    onQueryChange: ((String) -> Unit)? = null,
    onGo: (() -> Unit)? = null,
    fieldModifier: Modifier = Modifier,
    enterContentDescription: String? = null,
    /**
     * The Search surfaces' denser pill: lower, with less inset, and the overflow drawn as a plain
     * glyph button in every mode rather than a filled circle while resting.
     */
    compact: Boolean = false,
    /**
     * Glyph buttons drawn before ⋯ while nothing is typed, such as Search's eye and filter button;
     * they get the tint the pill's own glyphs use in this mode.
     */
    trailingActions: (@Composable (tint: Color) -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val overflowLabel = stringResource(R.string.launcher_more_options)
    val shape = shapes.pill
    val resting = mode == V2AskPillMode.Resting
    val active = activePillColors()
    val onInverse = !resting && active.inverse
    val disabled = rememberAnimationsDisabled()
    val density = LocalDensity.current
    val modeFraction = remember { Animatable(if (resting) 0f else 1f) }
    LaunchedEffect(resting, disabled) {
        val target = if (resting) 0f else 1f
        if (disabled) {
            modeFraction.snapTo(target)
        } else {
            modeFraction.animateTo(
                target,
                tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing),
            )
        }
    }
    val borderStroke = remember(density) { Stroke(width = with(density) { V2Spacing.hairline.toPx() }) }
    val contentStart = if (compact) V2Spacing.askPillCompactPaddingStart else ContentStart
    val pressState = rememberV2PressState()
    val pillClick = onPillClick
    var pillModifier = modifier
        .height(if (compact) V2Spacing.askPillCompactHeight else V2Spacing.askPillHeight)
    // Before the plate, so the plate shrinks with its contents. Search's own field takes no tap,
    // and pays for no layer.
    if (pillClick != null) pillModifier = pillModifier.v2PressLayer(pressState)
    pillModifier = pillModifier
        .clip(shape)
        .drawBehind {
            val fraction = modeFraction.value.coerceIn(0f, 1f)
            val radius = CornerRadius(size.height / 2f)
            if (fraction < 1f) {
                drawRoundRect(
                    color = colors.glass,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                    alpha = 1f - fraction,
                )
                val inset = borderStroke.width / 2f
                drawRoundRect(
                    color = colors.glassLine,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = radius,
                    alpha = 1f - fraction,
                    style = borderStroke,
                )
            }
            if (fraction > 0f) {
                drawRoundRect(
                    color = active.fill,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                    alpha = fraction,
                )
                if (!active.inverse) {
                    val inset = borderStroke.width / 2f
                    drawRoundRect(
                        color = colors.line,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                        cornerRadius = radius,
                        alpha = fraction,
                        style = borderStroke,
                    )
                }
            }
        }
    // A labelled pill takes its tap on a layer behind the content: clickable plus
    // clearAndSetSemantics there makes one button named by the label, while the overflow button
    // drawn on top stays its own button.
    val pillLabel = contentDescription
    val labelledClick = pillClick != null && pillLabel != null
    if (pillClick != null) {
        if (!labelledClick) {
            pillModifier = pillModifier
                .v2PressTracking(pressState, disabled)
                .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = pillClick)
        }
    } else if (pillLabel != null) {
        pillModifier = pillModifier.semantics { this.contentDescription = pillLabel }
    }
    Box(modifier = pillModifier) {
        if (labelledClick) {
            val click = pillClick!!
            val label = pillLabel!!
            Box(
                Modifier
                    .matchParentSize()
                    .v2PressTracking(pressState, disabled)
                    .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = click)
                    .clearAndSetSemantics {
                        this.contentDescription = label
                        role = Role.Button
                        onClick(label = label) {
                            click()
                            true
                        }
                    },
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(start = contentStart, end = if (compact) CompactContentEnd else ContentEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) V2Spacing.askPillCompactContentGap else ContentGap),
        ) {
            Spacer(Modifier.size(V2Spacing.markSize))
            if (onQueryChange != null) {
                AskPillField(
                    query = query,
                    typing = mode == V2AskPillMode.Typing,
                    placeholder = placeholder,
                    modeFraction = modeFraction,
                    onQueryChange = onQueryChange,
                    onGo = onGo,
                    modifier = Modifier.weight(1f).then(fieldModifier),
                )
            } else {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CursorWidth),
                ) {
                    if (mode == V2AskPillMode.Typing) {
                        Text(
                            text = query,
                            style = typography.queryActive,
                            color = active.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            Modifier
                                .size(width = CursorWidth, height = CursorHeight)
                                .background(active.ink),
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            Text(
                                text = placeholder,
                                style = typography.query,
                                color = colors.text2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // A pill with its own label reads that alone, not label plus placeholder.
                                modifier = Modifier
                                    .graphicsLayer { alpha = 1f - modeFraction.value }
                                    .then(if (contentDescription != null) Modifier.clearAndSetSemantics {} else Modifier),
                            )
                            Text(
                                text = placeholder,
                                style = typography.query,
                                color = active.ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .graphicsLayer { alpha = modeFraction.value }
                                    .clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
            if (mode == V2AskPillMode.Typing && actionLabel != null) {
                Text(
                    text = actionLabel.uppercase(),
                    style = typography.accessory,
                    color = active.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // A long title (a site's, a contact's) must leave room for the query and Enter.
                    modifier = Modifier.widthIn(max = MaxActionLabelWidth),
                )
            }
            if (trailingActions != null && mode != V2AskPillMode.Typing) {
                trailingActions(if (resting) colors.text else active.ink)
            }
            val trailingShape = shapes.pill
            val showEnterButton = mode == V2AskPillMode.Typing && showEnter
            AnimatedContent(
                targetState = showEnterButton,
                transitionSpec = {
                    // The glyph swap of docs/DESIGN.md, but overlapping: Enter must not wait for ⋯ to go.
                    if (disabled) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val enter = fadeIn(tween(V2Motion.glyphSwapInMs, easing = V2Motion.EaseOut)) +
                            scaleIn(
                                animationSpec = tween(V2Motion.glyphSwapInMs, easing = V2Motion.EaseOut),
                                initialScale = V2Motion.glyphSwapScale,
                            )
                        enter togetherWith fadeOut(tween(V2Motion.glyphSwapOutMs, easing = V2Motion.EaseOut))
                    }
                },
                label = "askPillTrailing",
            ) { typing ->
                if (typing) {
                    val enterLabel = enterContentDescription
                    val enterClick = onEnterClick
                    var enterModifier = Modifier
                        .size(V2Spacing.touchTarget)
                        .v2PressScale()
                        .clickable(
                            interactionSource = null,
                            indication = V2FocusRing,
                            role = Role.Button,
                            onClick = { enterClick?.invoke() },
                        )
                    if (enterLabel != null) {
                        enterModifier = enterModifier.clearAndSetSemantics {
                            this.contentDescription = enterLabel
                            role = Role.Button
                            onClick {
                                enterClick?.invoke()
                                true
                            }
                        }
                    }
                    Box(modifier = enterModifier, contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(if (compact) V2Spacing.leadingPlate else V2Spacing.lens)
                                .clip(trailingShape)
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            V2Icon(V2Glyphs.Return, V2Spacing.leadingGlyph, colors.onAccent)
                        }
                    }
                } else {
                    val overflowClick = onOverflowClick
                    var overflowModifier: Modifier = Modifier.size(V2Spacing.touchTarget)
                    if (overflowClick != null) {
                        overflowModifier = overflowModifier
                            .v2PressScale()
                            .clickable(
                                interactionSource = null,
                                indication = V2FocusRing,
                                role = Role.Button,
                                onClick = overflowClick,
                            )
                    }
                    overflowModifier = overflowModifier
                        .clearAndSetSemantics {
                            this.contentDescription = overflowLabel
                            if (overflowClick != null) {
                                role = Role.Button
                                onClick {
                                    overflowClick.invoke()
                                    true
                                }
                            }
                        }
                        .onGloballyPositioned { coordinates -> onOverflowAnchor(coordinates.boundsInWindow()) }
                    // A 48 dp touch target around the 44 dp trailing circle keeps the glyph centred.
                    Box(modifier = overflowModifier, contentAlignment = Alignment.Center) {
                        if (compact) {
                            // A plain glyph on the pill, the same in every mode, like the field's
                            // other icon buttons.
                            V2Icon(V2Glyphs.MoreVertical, V2Spacing.askPillCompactGlyph, if (resting) colors.text else active.ink)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(V2Spacing.lens)
                                    .clip(trailingShape)
                                    .then(if (resting) Modifier.background(colors.inverse) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                V2Icon(V2Glyphs.MoreDots, V2Spacing.pageGlyph, if (resting) colors.onInverse else active.ink)
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = contentStart)
                .size(V2Spacing.markSize)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            val enterHoldsTheRed = mode == V2AskPillMode.Typing && showEnter
            V2AiMark(onInverse = onInverse, centre = if (enterHoldsTheRed) active.ink2 else markCentre)
        }
    }
}

/**
 * The pill's live text field. Its own composable so it skips when only the pill's label or Enter
 * target changes, which happens on every set of results, not only on a keystroke.
 */
@Composable
private fun AskPillField(
    query: String,
    typing: Boolean,
    placeholder: String,
    modeFraction: Animatable<Float, *>,
    onQueryChange: (String) -> Unit,
    onGo: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val active = activePillColors()
    val textStyle = (if (typing) typography.queryActive else typography.query).copy(color = active.ink)
    val keyboardActions = remember(onGo) { KeyboardActions(onGo = { onGo?.invoke() }) }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(active.ink),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = keyboardActions,
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = typography.query,
                        color = colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .graphicsLayer { alpha = 1f - modeFraction.value }
                            .clearAndSetSemantics {},
                    )
                    Text(
                        text = placeholder,
                        style = typography.query,
                        color = active.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .graphicsLayer { alpha = modeFraction.value }
                            .clearAndSetSemantics {},
                    )
                }
                innerTextField()
            }
        },
    )
}

/**
 * The pill's colours while the keyboard is up. It is the inverse pill (white in dark mode, black on a
 * light page), except on the Launcher surface in light mode, where Search is a light page over the
 * wallpaper: there it is a white tile with a hairline and dark ink, like Home's resting pill.
 */
private class ActivePillColors(val fill: Color, val ink: Color, val ink2: Color, val inverse: Boolean)

@Composable
private fun activePillColors(): ActivePillColors {
    val colors = LauncherTheme.colors
    return if (LauncherTheme.isLauncher && !colors.isDark) {
        ActivePillColors(fill = colors.tile, ink = colors.text, ink2 = colors.text2, inverse = false)
    } else {
        ActivePillColors(fill = colors.inverse, ink = colors.onInverse, ink2 = colors.onInverse2, inverse = true)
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

@Preview(name = "Ask pill / dark", widthDp = 412, heightDp = 460, showBackground = true)
@Composable
private fun AskPillPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Column(Modifier.background(LauncherTheme.colors.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Resting)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Idle)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Typing, query = "ch", actionLabel = "Open Chrome")
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Resting, compact = true)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Idle, compact = true)
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Typing, query = "ch", actionLabel = "Open Chrome", compact = true)
        }
    }
}

@Preview(name = "Keyboard / dark", widthDp = 412, heightDp = 230)
@Composable
private fun KeyboardPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        V2Keyboard()
    }
}

private val MaxActionLabelWidth = 160.dp

// The pill over the launcher; Search's denser one takes its insets from V2Spacing.askPillCompact*.
private val ContentStart = 22.dp
private val ContentEnd = 6.dp
private val CompactContentEnd = 2.dp
private val ContentGap = 14.dp

/** The cursor of a pill that only shows a query; a live field draws its own. */
private val CursorWidth = 2.dp
private val CursorHeight = 22.dp
