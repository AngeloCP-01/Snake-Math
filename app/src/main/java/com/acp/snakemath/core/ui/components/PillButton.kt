package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The green face and ring of the buttons that are not the main action (DD-053). Focus turns the ring cream. */
@Composable
internal fun Modifier.secondaryFace(focused: Boolean = false): Modifier {
    val colors = SnakeMathTheme.colors
    return background(Brush.verticalGradient(listOf(colors.secondaryTop, colors.secondaryBottom)), CircleShape)
        .border(SnakeMathTheme.dimens.border, if (focused) colors.cream else colors.secondaryRing, CircleShape)
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null, labelStyle: TextStyle = SnakeMathTheme.typography.label,
    sides: Dp = SnakeMathTheme.dimens.gutter,
    /** Keeps the label on one line by shrinking it, for buttons that share a row. */
    shrink: Boolean = false) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val sink = if (pressed) dims.secondarySink else 0.dp
    Box(modifier.widthIn(min = 136.dp).heightIn(min = dims.touchMin)
        .clickable(interactions, indication = null, role = Role.Button, onClick = withTapSound(onClick))
        .then(if (focused) Modifier.border(dims.border, colors.cream, CircleShape) else Modifier),
        contentAlignment = Alignment.Center) {
        // The edge stays put and the face slides down over it.
        Box(Modifier.matchParentSize().padding(top = dims.secondaryLip).background(colors.secondaryLip, CircleShape))
        Box(Modifier.matchParentSize().padding(top = sink, bottom = dims.secondaryLip - sink).secondaryFace())
        // The raised face is decoration; the label uses the full stable hit bounds.
        Row(Modifier.padding(horizontal = sides, vertical = dims.smallGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
            icon?.invoke()
            if (shrink) FittedLine(text, labelStyle.copy(color = colors.cream), smallest = 8.sp)
            else BasicText(text, style = labelStyle.copy(color = colors.cream))
        }
    }
}

@Preview(name = "Settings button", showBackground = true, backgroundColor = 0xFF023E21, widthDp = 240)
@Composable
private fun PillButtonPreview() {
    SnakeMathTheme {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            PillButton(stringResource(R.string.settings), onClick = {}, icon = { SettingsGear(Modifier.size(26.dp)) })
        }
    }
}
