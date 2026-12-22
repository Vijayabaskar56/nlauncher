package com.vijayabaskar.nlauncher.ui.components.samples

import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.LabelledRingShape
import com.vijayabaskar.nlauncher.ui.components.SwitchRingShape
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2DotSlider
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderState
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2PlateRingShape
import com.vijayabaskar.nlauncher.ui.components.V2Switch
import com.vijayabaskar.nlauncher.ui.components.rememberV2PressState
import com.vijayabaskar.nlauncher.ui.components.v2PressLayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Every atom at rest, pressed, focused, selected and disabled, side by side: 960 wide. The states
 * are held by the same layer, ring and slider state a finger or a keyboard drives.
 */
@Composable
fun V2AtomStatesSample(mode: ThemeMode = ThemeMode.Dark) {
    NLauncherTheme(ThemeSpec(mode = mode), surface = V2Surface.Page) {
        Column(
            modifier = Modifier.fillMaxSize().background(LauncherTheme.colors.bg).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ButtonStates()
            ChipStates()
            SwitchStates()
            SliderStates()
            IconButtonStates()
            SurfaceStates()
            MessageStates()
            AskPillStates()
        }
    }
}

@Composable
private fun ButtonStates() {
    AtomRow {
        AtomState("Button") { V2ActionButton("Save", onClick = {}) }
        AtomState("Pressed") { V2ActionButton("Save", onClick = {}, modifier = Modifier.heldPressed()) }
        AtomState("Focused") { V2ActionButton("Save", onClick = {}, modifier = Modifier.heldFocused(ButtonRing)) }
        AtomState("Disabled") { V2ActionButton("Save", onClick = {}, enabled = false) }
        AtomState("Outlined") { V2ActionButton("Cancel", onClick = {}, style = V2ActionStyle.Secondary) }
        AtomState("Disabled") {
            V2ActionButton("Cancel", onClick = {}, style = V2ActionStyle.Secondary, enabled = false)
        }
        AtomState("Destructive") { V2ActionButton("Delete", onClick = {}, destructive = true) }
        AtomState("Disabled") { V2ActionButton("Delete", onClick = {}, destructive = true, enabled = false) }
    }
}

@Composable
private fun ChipStates() {
    AtomRow {
        AtomState("Chip") { V2Chip("Apps", onClick = {}) }
        AtomState("Pressed") { V2Chip("Apps", onClick = {}, modifier = Modifier.heldPressed()) }
        AtomState("Focused") { V2Chip("Apps", onClick = {}, modifier = Modifier.heldFocused(ChipRing)) }
        AtomState("Selected") { V2Chip("Apps", onClick = {}, selected = true) }
        AtomState("Disabled") { V2Chip("Apps", onClick = {}, enabled = false) }
        AtomState("Selected, disabled") { V2Chip("Apps", onClick = {}, selected = true, enabled = false) }
        AtomState("Removable") { V2Chip("Work", onClick = {}, onRemove = {}) }
        AtomState("Selected") { V2Chip("Work", onClick = {}, selected = true, onRemove = {}) }
        AtomState("Disabled") { V2Chip("Work", onClick = {}, enabled = false, onRemove = {}) }
    }
}

@Composable
private fun SwitchStates() {
    AtomRow {
        AtomState("Switch") { V2Switch(checked = false, onCheckedChange = {}) }
        AtomState("Selected") { V2Switch(checked = true, onCheckedChange = {}) }
        AtomState("Focused") {
            V2Switch(checked = true, onCheckedChange = {}, modifier = Modifier.heldFocused(SwitchRingShape))
        }
        AtomState("Disabled") { V2Switch(checked = false, onCheckedChange = {}, enabled = false) }
        AtomState("Selected, disabled") { V2Switch(checked = true, onCheckedChange = {}, enabled = false) }
    }
}

@Composable
private fun SliderStates() {
    AtomRow {
        AtomState("Slider") { V2DotSlider(SampleValue, Modifier.width(SliderWidth), onValueChange = {}) }
        AtomState("Held") {
            val held = remember { V2DotSliderState(SampleValue).apply { follow(SampleValue) } }
            V2DotSlider(SampleValue, Modifier.width(SliderWidth), onValueChange = {}, state = held)
        }
        AtomState("Focused") {
            V2DotSlider(SampleValue, Modifier.width(SliderWidth).heldFocused(), onValueChange = {})
        }
        AtomState("Disabled") {
            V2DotSlider(SampleValue, Modifier.width(SliderWidth), onValueChange = {}, enabled = false)
        }
    }
}

@Composable
private fun IconButtonStates() {
    AtomRow {
        for (plate in V2IconPlate.entries) {
            AtomState(plate.name) { V2IconButton(V2Glyphs.Play, "Play", onClick = {}, plate = plate) }
        }
        AtomState("Pressed") {
            V2IconButton(V2Glyphs.Play, "Play", onClick = {}, Modifier.heldPressed(), plate = V2IconPlate.Tile)
        }
        AtomState("Focused") {
            V2IconButton(V2Glyphs.Play, "Play", onClick = {}, Modifier.heldFocused(), plate = V2IconPlate.Tile)
        }
        AtomState("Dot") { V2IconButton(V2Glyphs.Play, "Play", onClick = {}, plate = V2IconPlate.Tile, dot = true) }
    }
    AtomRow {
        for (plate in V2IconPlate.entries) {
            AtomState("Disabled") {
                V2IconButton(V2Glyphs.Play, "Play", onClick = {}, plate = plate, enabled = false)
            }
        }
    }
}

@Composable
private fun SurfaceStates() {
    val mail: @Composable (Color) -> Unit = { tint -> V2Icon(V2Glyphs.Mail, V2Spacing.appIcon, tint) }
    val row = LabelledRingShape(LauncherTheme.shapes.row)
    val widget = LauncherTheme.shapes.widget
    AtomRow {
        AtomState("App") { V2AppCircle(label = "Mail", onClick = {}, icon = mail) }
        AtomState("Pressed") { V2AppCircle(Modifier.heldPressed(), label = "Mail", onClick = {}, icon = mail) }
        AtomState("Focused") { V2AppCircle(Modifier.heldFocused(row), label = "Mail", onClick = {}, icon = mail) }
        AtomState("Selected") { V2AppCircle(label = "Mail", selected = true, onClick = {}, icon = mail) }
        val apps = List(4) { mail }
        AtomState("Folder") { V2FolderTile(apps, size = V2FolderSize.OneByOne, onClick = {}) }
        AtomState("Pressed") {
            V2FolderTile(apps, Modifier.heldPressed(), size = V2FolderSize.OneByOne, onClick = {})
        }
        AtomState("Focused") {
            V2FolderTile(apps, Modifier.heldFocused(widget), size = V2FolderSize.OneByOne, onClick = {})
        }
    }
}

@Composable
private fun MessageStates() {
    AtomRow {
        AtomState("Message") { V2MessagePill("Backup saved") }
        AtomState("Success") { V2MessagePill("Added to Home", success = true) }
        AtomState("Action") { V2MessagePill("Removed Chrome", actionLabel = "Undo") }
    }
}

@Composable
private fun AskPillStates() {
    val pill = Modifier.width(AskPillWidth)
    AtomRow {
        AtomState("Ask pill") { V2AskPill(pill, onPillClick = {}) }
        AtomState("Pressed") { V2AskPill(pill.heldPressed(), onPillClick = {}) }
        AtomState("Focused") { V2AskPill(pill.heldFocused(), onPillClick = {}) }
        AtomState("Typing") { V2AskPill(pill, mode = V2AskPillMode.Typing, query = "ch") }
        AtomState("Typing, Enter") {
            V2AskPill(pill, mode = V2AskPillMode.Typing, query = "ch", actionLabel = "Open Chrome")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AtomRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun AtomState(caption: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(caption, style = LauncherTheme.typography.smallLabel, color = LauncherTheme.colors.text3)
        content()
    }
}

/** Holds a control as a finger on it does. */
@Composable
private fun Modifier.heldPressed(): Modifier {
    val state = rememberV2PressState()
    LaunchedEffect(state) { state.press(animationsDisabled = true) }
    return v2PressLayer(state)
}

/** Holds a control's focus ring as a keyboard does, around [shape] or a pill. */
@Composable
private fun Modifier.heldFocused(shape: Shape? = null): Modifier =
    indication(HeldFocus, if (shape == null) V2FocusRing else V2FocusRing(shape))

/** Tells every collector it is focused, whenever it starts to listen. */
private object HeldFocus : InteractionSource {
    override val interactions: Flow<Interaction> = flowOf(FocusInteraction.Focus())
}

private val ButtonRing = V2PlateRingShape(V2Spacing.actionButtonHeight)
private val ChipRing = V2PlateRingShape(V2Spacing.chipHeight)
private const val SampleValue = 0.6f
private val SliderWidth = 200.dp
private val AskPillWidth = 280.dp
