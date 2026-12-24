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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The sizes of the setting cards on one screen. All of them share it, so that they match. */
internal class SettingCardLook(val height: Dp, val sides: Dp, val ends: Dp, val spacing: Dp, val circle: Dp,
    val icons: Boolean, val name: TextStyle, val help: TextStyle)

/** A card that is one switch from edge to edge. TalkBack reads [spoken], then on or off. */
@Composable
internal fun SettingSwitchRow(name: String, help: String, spoken: String, checked: Boolean,
    onCheckedChange: (Boolean) -> Unit, look: SettingCardLook, modifier: Modifier = Modifier,
    icon: @Composable (Modifier, Color) -> Unit) {
    val tick = LocalTapSound.current
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    SettingCard(name, help, checked, look, icon, modifier
        .toggleable(checked, interactionSource = interactions, indication = null, role = Role.Switch,
            // The change comes first, so turning sound on ticks and turning it off is silent.
            onValueChange = { onCheckedChange(it); tick() })
        .semantics { contentDescription = spoken },
        // The words are for the eyes. The switch itself says them and its state.
        Modifier.clearAndSetSemantics {}, focused) { SwitchPicture(checked) }
}

/** The same card for a setting that this device does not have. It says why and cannot be changed. */
@Composable
internal fun SettingUnavailableRow(name: String, reason: String, look: SettingCardLook,
    modifier: Modifier = Modifier, icon: @Composable (Modifier, Color) -> Unit) {
    SettingCard(name, reason, false, look, icon, modifier.semantics(mergeDescendants = true) {}, Modifier, false) {}
}

/** The card itself: its icon, its words and, at its end, [trailing]. [lit] shows that it is on. */
@Composable
private fun SettingCard(name: String, help: String, lit: Boolean, look: SettingCardLook,
    icon: @Composable (Modifier, Color) -> Unit, modifier: Modifier, content: Modifier, focused: Boolean,
    trailing: @Composable () -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.modeCardRadius)
    val ring = if (focused) colors.cream else if (lit) colors.secondaryRing else colors.border
    Box(modifier.fillMaxWidth().heightIn(min = look.height).cardShadow(shape).background(colors.panel, shape)
        .border(dims.border, ring, shape)
        .padding(horizontal = look.sides + dims.border, vertical = look.ends + dims.border),
        contentAlignment = Alignment.Center, propagateMinConstraints = true) {
        Row(content.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(look.spacing)) {
            if (look.icons) IconCircle(lit, look, icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(dims.settingsHelpGap)) {
                BasicText(name, style = look.name.copy(color = colors.cream), maxLines = 1, softWrap = false)
                BasicText(help, style = look.help.copy(color = colors.cream))
            }
            trailing()
        }
    }
}

@Composable
private fun IconCircle(lit: Boolean, look: SettingCardLook, icon: @Composable (Modifier, Color) -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val face = if (lit) Modifier.background(Brush.verticalGradient(
        listOf(colors.secondaryTop, colors.secondaryBottom)), CircleShape)
        else Modifier.background(colors.questionCard, CircleShape)
    Box(Modifier.size(look.circle).then(face)
        .border(dims.border, if (lit) colors.secondaryRing else colors.border, CircleShape),
        contentAlignment = Alignment.Center) {
        icon(Modifier.size(dims.settingsIcon), if (lit) colors.cream else colors.offText)
    }
}

/** The switch and the word under it. Decoration only: the card carries the role and the state. */
@Composable
private fun SwitchPicture(checked: Boolean) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val track = if (checked) Modifier.background(Brush.verticalGradient(
        listOf(colors.primaryTop, colors.primaryBottom)), CircleShape)
        else Modifier.background(colors.switchOffTrack, CircleShape)
            .border(dims.border, colors.switchOffBorder, CircleShape)
    Column(Modifier.width(dims.switchWidth), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dims.settingsHelpGap)) {
        Box(Modifier.size(dims.switchWidth, dims.switchHeight).then(track)
            .padding(horizontal = (dims.switchHeight - dims.switchThumb) / 2),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(dims.switchThumb)
                .background(if (checked) colors.cream else colors.offText, CircleShape))
        }
        BasicText(stringResource(if (checked) R.string.switch_on else R.string.switch_off),
            style = SnakeMathTheme.typography.settingState.copy(
                color = if (checked) colors.lime else colors.offText, textAlign = TextAlign.Center),
            maxLines = 1, softWrap = false)
    }
}

@Preview(name = "Setting cards", widthDp = 358, showBackground = true, backgroundColor = 0xFF023E21)
@Composable
private fun SettingSwitchRowPreview() {
    SnakeMathTheme {
        val dims = SnakeMathTheme.dimens
        val type = SnakeMathTheme.typography
        val look = SettingCardLook(dims.settingsCardHeight, dims.settingsCardSides, dims.settingsCardEnds,
            dims.settingsCardSpacing, dims.settingsCircle, true, type.settingName, type.settingHelp)
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(dims.settingsGap)) {
            SettingSwitchRow("SOUND", "Bites, wins and taps", "Sound", true, {}, look) { size, color ->
                SoundIcon(size, color)
            }
            SettingSwitchRow("VIBRATION", "A short buzz as you eat", "Vibration", false, {}, look) { size, color ->
                VibrationIcon(size, color)
            }
        }
    }
}
