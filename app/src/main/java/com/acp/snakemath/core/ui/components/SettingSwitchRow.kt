package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The whole row is one switch: its name, help and state are read together. */
@Composable
internal fun SettingSwitchRow(label: String, help: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val tick = LocalTapSound.current
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Row(modifier.fillMaxWidth().heightIn(min = dims.touchMin)
        .toggleable(checked, interactionSource = interactions, indication = null, role = Role.Switch,
            // The change comes first, so turning sound on ticks and turning it off is silent.
            onValueChange = { onCheckedChange(it); tick() })
        .then(if (focused) Modifier.border(dims.border, colors.cream, RoundedCornerShape(dims.panelRadius))
            else Modifier)
        .padding(dims.smallGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        Column(Modifier.weight(1f)) {
            BasicText(label, style = SnakeMathTheme.typography.title.copy(color = colors.cream))
            BasicText(help, style = SnakeMathTheme.typography.gameHelp.copy(color = colors.cream))
        }
        SwitchPicture(checked)
    }
}

/** Decoration only: the row carries the role and the state. */
@Composable
private fun SwitchPicture(checked: Boolean) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val track = if (checked) Modifier.background(Brush.verticalGradient(
        listOf(colors.primaryTop, colors.primaryMiddle, colors.primaryBottom)), CircleShape)
        else Modifier.background(colors.switchOffTrack, CircleShape)
            .border(dims.border, colors.switchOffBorder, CircleShape)
    Box(Modifier.size(dims.switchWidth, dims.switchHeight).then(track)
        .padding(horizontal = (dims.switchHeight - dims.switchThumb) / 2),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.size(dims.switchThumb)
            .background(if (checked) colors.cream else colors.switchOffThumb, CircleShape))
    }
}

@Preview(name = "Setting switches", widthDp = 320, showBackground = true, backgroundColor = 0xFF053F1C)
@Composable
private fun SettingSwitchRowPreview() {
    SnakeMathTheme {
        Column(Modifier.padding(8.dp)) {
            SettingSwitchRow("Sound effects", "Apples, answers and little wins.", true, {})
            SettingSwitchRow("Music", "A tune while you play.", false, {})
        }
    }
}
