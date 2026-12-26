package com.acp.snakemath.feature.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.core.model.RoundState
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.PictureCell
import com.acp.snakemath.core.ui.drawing.PictureScene
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.difficulty.labelResource

/** The two saved choices that a paused player may change. */
class PauseAudio(val sound: Boolean = true, val music: Boolean = true,
    val onSound: (Boolean) -> Unit = {}, val onMusic: (Boolean) -> Unit = {})

/** The snake at rest, curled as in the design, with its trail leading in from the left. Cells from the head. */
private val resting = PictureScene(BoardRect(-.2, -.3, 9.2, 3.3),
    snake = listOf(4 to 1, 3 to 1, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2, 5 to 2, 4 to 2, 3 to 2,
        2 to 2).map { PictureCell(it.first, it.second) },
    trail = (1 downTo -4).map { PictureCell(it, 2) }, phase = .52f, grows = true)

/**
 * The card of a paused round: how it stands, what to do next, and the sound. The picture is of [skin] on
 * the board [theme].
 */
@Composable
fun PauseOverlay(round: RoundState, best: Int?, audio: PauseAudio, onResume: () -> Unit,
    onRestart: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier, skin: SnakeSkin = SnakeSkin.LEAFY,
    theme: BoardTheme = BoardTheme.GRASS) {
    val title = stringResource(R.string.game_paused)
    val dims = SnakeMathTheme.dimens
    val mdas = round as? MdasState
    RoundCard(title, false, modifier) { look ->
        CardTitle(title, false, look)
        if (mdas == null) CardModeChip(stringResource(R.string.classic_mode), null, look)
        else CardModeChip(stringResource(R.string.mdas_mode),
            stringResource(mdas.config.difficulty.labelResource()).uppercase(), look)
        CardPicture(skin, theme, resting, "pause_picture", Modifier.droppable())
        CardScores(look, { CardScore(round.score, look, it) }) { column ->
            if (mdas == null) Best(best, look, column)
            else Lives(mdas.lives, mdas.config.startingLives, look, column)
        }
        CardPrimaryButton(stringResource(R.string.game_resume), onResume, look) {
            PlayIcon(Modifier.size(dims.entryPlayIcon))
        }
        RestartAndHome(onRestart, onHome, look)
        SoundAndMusic(audio, look)
    }
}

@Composable
private fun Best(best: Int?, look: RoundCardLook, modifier: Modifier) {
    val label = stringResource(R.string.result_best_label)
    val spoken = if (best == null) stringResource(R.string.score_unavailable, label)
        else stringResource(R.string.score_description, label, best)
    CardBest(stringResource(R.string.game_best), spoken, best, trophy = true, look, modifier)
}

@Composable
private fun Lives(lives: Int, total: Int, look: RoundCardLook, modifier: Modifier) {
    val dims = SnakeMathTheme.dimens
    val spoken = stringResource(R.string.mdas_lives, lives, total)
    CardColumn(stringResource(R.string.pause_lives), modifier) {
        Box(Modifier.height(look.best.lineDp()).clearAndSetSemantics { contentDescription = spoken },
            contentAlignment = Alignment.Center) {
            Hearts(lives, total, if (look.tight) dims.pauseHeartTight else dims.pauseHeart, dims.pauseHeartGap)
        }
    }
}

@Composable
private fun RestartAndHome(onRestart: () -> Unit, onHome: () -> Unit, look: RoundCardLook) {
    val dims = SnakeMathTheme.dimens
    val restart = stringResource(R.string.game_restart)
    val home = stringResource(R.string.game_home)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Large text shrinks both labels alike.
        val room = (maxWidth - dims.pauseRowGap) / 2 - dims.pauseButtonSides * 2 - dims.secondaryIcon -
            dims.smallGap
        val style = sharedStyle(listOf(restart, home), SnakeMathTheme.typography.cardSecondary, room)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dims.pauseRowGap)) {
            CardSecondaryButton(restart, onRestart, look, Modifier.weight(1f), style, dims.pauseButtonSides) {
                RestartIcon(Modifier.size(dims.secondaryIcon))
            }
            CardSecondaryButton(home, onHome, look, Modifier.weight(1f), style, dims.pauseButtonSides) {
                HomeIcon(Modifier.size(dims.secondaryIcon))
            }
        }
    }
}

/** The sizes of the two switches, and their text made small enough to fit. */
private class SwitchLook(val height: Dp, val sides: Dp, val spacing: Dp, val icon: Dp, val name: TextStyle,
    val state: TextStyle)

@Composable
private fun SoundAndMusic(audio: PauseAudio, look: RoundCardLook) {
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val sound = stringResource(R.string.pause_sound)
    val music = stringResource(R.string.pause_music)
    val on = stringResource(R.string.switch_on)
    val off = stringResource(R.string.switch_off)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sides = if (look.tight) dims.pauseSwitchSidesTight else dims.pauseSwitchSides
        val spacing = if (look.tight) dims.pauseSwitchSpacingTight else dims.pauseRowGap
        val icon = if (look.tight) dims.pauseSwitchIconTight else dims.pauseSwitchIcon
        val name = if (look.tight) type.cardSwitchTight else type.cardSwitch
        val state = if (look.tight) type.cardSwitchTight else type.cardSwitchState
        val room = (maxWidth - dims.pauseRowGap) / 2 - (sides + dims.border) * 2 - icon - spacing * 2

        // One size for all four words, whichever is shown, so that switching moves nothing.
        val measurer = rememberTextMeasurer()
        val space = with(LocalDensity.current) { roomFor(room) }
        val scale = fittingScale(space) { scale ->
            listOf(sound, music).maxOf { measurer.measure(it, name.scaled(scale)).size.width } +
                listOf(on, off).maxOf { measurer.measure(it, state.scaled(scale)).size.width }
        }
        val switch = SwitchLook(if (look.tight) dims.pauseSwitchHeightTight else dims.pauseSwitchHeight, sides,
            spacing, icon, name.scaled(scale), state.scaled(scale))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dims.pauseRowGap)) {
            Switch(sound, stringResource(R.string.pause_sound_spoken), audio.sound, audio.onSound, switch,
                Modifier.weight(1f)) { size, color -> SoundIcon(size, color) }
            Switch(music, stringResource(R.string.pause_music_spoken), audio.music, audio.onMusic, switch,
                Modifier.weight(1f)) { size, color -> MusicIcon(size, color) }
        }
    }
}

/** One setting. TalkBack reads it as a switch: its name, then on or off. */
@Composable
private fun Switch(label: String, spoken: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    look: SwitchLook, modifier: Modifier, icon: @Composable (Modifier, Color) -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.panelRadius)
    val tick = LocalTapSound.current
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val color = if (checked) colors.cream else colors.offText
    Box(modifier.heightIn(min = look.height)
        .toggleable(checked, interactionSource = interactions, indication = null, role = Role.Switch,
            // The change comes first, so turning sound on ticks and turning it off is silent.
            onValueChange = { onCheckedChange(it); tick() })
        .semantics { contentDescription = spoken }
        .background(colors.questionCard, shape)
        .border(dims.border, if (focused) colors.cream else colors.border, shape)
        .padding(horizontal = look.sides + dims.border),
        contentAlignment = Alignment.Center) {
        // The words are for the eyes. The switch itself says its name and state.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(look.spacing)) {
            icon(Modifier.size(look.icon), color)
            SwitchWord(label, look.name.copy(color = color), Modifier.weight(1f))
            SwitchWord(stringResource(if (checked) R.string.switch_on else R.string.switch_off),
                look.state.copy(color = if (checked) colors.lime else color))
        }
    }
}

@Composable
private fun SwitchWord(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    BasicText(text, modifier.height(style.lineDp()).wrapContentHeight(unbounded = true), style = style,
        maxLines = 1, softWrap = false)
}
