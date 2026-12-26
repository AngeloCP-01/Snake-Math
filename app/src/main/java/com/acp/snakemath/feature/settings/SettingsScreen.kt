package com.acp.snakemath.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.StillBoard
import com.acp.snakemath.core.ui.drawing.rememberPreparedSnakeHead
import com.acp.snakemath.core.ui.drawing.stillScene
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

// The snake listening, as in the design. Cells from the head. A tall field shows more of it above and below.
private val listening = listOf(4 to 1, 3 to 1, 3 to 2, 3 to 3, 2 to 3, 1 to 3)
private val flatPicture = stillScene(BoardRect(0.0, -.2, 9.0, 4.2), listening, .12f)
private val tallPicture = stillScene(BoardRect(0.0, -3.0, 9.0, 6.0), listening, .12f)

/** The notes beside its head: where each starts, in cells, and the size of one step of its 24 step grid. */
private val notes = listOf(Offset(5.7f, 1f) to .040f, Offset(6.6f, .25f) to .052f, Offset(7.5f, 1.5f) to .036f)

@Composable
fun SettingsScreen(state: SettingsUiState, onSound: (Boolean) -> Unit, onMusic: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit, onCredits: () -> Unit, onBackHome: () -> Unit, modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= dims.modeWideBreakpoint
            val tight = maxHeight < dims.modeTightHeight
            val gap = if (tight) dims.smallGap else dims.settingsGap
            Column(Modifier.fillMaxSize().padding(horizontal = dims.gutter,
                vertical = if (tight) dims.settingsGap else dims.gutter),
                verticalArrangement = Arrangement.spacedBy(gap)) {
                ScreenHeader(stringResource(R.string.settings_title), stringResource(R.string.back_home), onBackHome,
                    heading = true)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val height = maxHeight
                    val width = if (wide) (maxWidth - dims.gap) / 2 else maxWidth
                    val between = if (tight) dims.settingsGapTight else dims.settingsGap
                    val choices = @Composable {
                        Choices(state, onSound, onMusic, onVibration, onCredits, settingCardLook(width, tight, wide),
                            between)
                    }
                    val scroll = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    if (wide) {
                        // Centred in the height there is, and scrolled when it is taller.
                        Column(scroll.heightIn(min = height), verticalArrangement = Arrangement.Center) {
                            SideBySide(height, dims.gap, { Picture() }, choices)
                        }
                    } else {
                        Column(scroll) { Stacked(height, between, { Picture() }, choices) }
                    }
                }
            }
        }
    }
}

/** The back button and the screen's name, as Credits shows them. */
@Composable
internal fun ScreenTitle(title: String, backDescription: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap)) {
        EntryBackButton(backDescription, onBack)
        BasicText(title, Modifier.semantics { heading() },
            style = SnakeMathTheme.typography.title.copy(color = SnakeMathTheme.colors.cream))
    }
}

/**
 * The sizes of the cards in a column [width] wide. Large text shrinks all the names alike. The icons go when
 * a name would otherwise become smaller than the description under it.
 */
@Composable
private fun settingCardLook(width: Dp, tight: Boolean, wide: Boolean): SettingCardLook {
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val name = if (wide) type.settingNameWide else if (tight) type.settingNameTight else type.settingName
    val help = if (wide) type.settingHelpWide else if (tight) type.settingHelpTight else type.settingHelp
    val height = if (wide) dims.settingsCardHeightWide else if (tight) dims.settingsCardHeightTight
        else dims.settingsCardHeight
    val sides = if (tight) dims.settingsCardPadTight else dims.settingsCardSides
    val ends = if (tight) dims.settingsCardPadTight else dims.settingsCardEnds
    val spacing = if (tight) dims.settingsCardSpacingTight else dims.settingsCardSpacing
    val circle = if (tight) dims.settingsCircleTight else dims.settingsCircle
    val names = listOf(stringResource(R.string.settings_sound), stringResource(R.string.settings_music),
        stringResource(R.string.settings_vibration))
    val room = width - (sides + dims.border) * 2 - dims.switchWidth - spacing
    var shared: TextStyle = sharedStyle(names, name, room - circle - spacing)
    val icons = shared.fontSize.value >= help.fontSize.value
    if (!icons) shared = sharedStyle(names, name, room)
    return SettingCardLook(height, sides, ends, spacing, circle, icons, shared, help)
}

/** The picture above the settings. It is left out when it would make the screen scroll. */
@Composable
private fun Stacked(viewport: Dp, gap: Dp, picture: @Composable () -> Unit, choices: @Composable () -> Unit) {
    val dims = SnakeMathTheme.dimens
    Layout(listOf(picture, choices), Modifier.fillMaxWidth()) { (pictures, rest), constraints ->
        val free = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val below = rest.single().measure(free)
        val space = gap.roundToPx()
        val room = viewport.roundToPx() - below.height - space
        val above = if (room < dims.settingsPictureMin.roundToPx()) null else pictures.single().measure(
            Constraints.fixed(constraints.maxWidth, minOf(room, dims.settingsPictureMax.roundToPx())))
        val top = if (above == null) 0 else above.height + space
        layout(constraints.maxWidth, top + below.height) {
            above?.place(0, 0)
            below.place(0, top)
        }
    }
}

/** The picture left of the settings, and both as tall as the taller one. */
@Composable
private fun SideBySide(viewport: Dp, gap: Dp, picture: @Composable () -> Unit, choices: @Composable () -> Unit) {
    Layout(listOf(picture, choices), Modifier.fillMaxWidth()) { (pictures, rest), constraints ->
        val space = gap.roundToPx()
        val column = (constraints.maxWidth - space) / 2
        val square = minOf(column, viewport.roundToPx())
        val right = rest.single().measure(Constraints(column, column, square, Constraints.Infinity))
        val left = pictures.single().measure(Constraints.fixed(column, square))
        val height = maxOf(right.height, square)
        layout(constraints.maxWidth, height) {
            left.place(0, (height - square) / 2)
            right.place(column + space, 0)
        }
    }
}

@Composable
private fun Picture() {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.settingsPictureRadius)
    Box(Modifier.testTag("settings_picture").clip(shape).background(colors.boardField)
        .border(dims.settingsPictureFrame, colors.boardFrame, shape).padding(dims.settingsPictureFrame)) {
        val shades = listOf(colors.gold, colors.lime, colors.cream)
        StillBoard(tallPicture, flatPicture, .75f, rememberPreparedSnakeHead(), Modifier.fillMaxSize()) {
            notes.forEachIndexed { index, (at, step) ->
                translate(at.x, at.y) { drawNotes(shades[index], step) }
            }
        }
    }
}

/** The three cards, then what applies to all of them and the way to the credits. */
@Composable
private fun Choices(state: SettingsUiState, onSound: (Boolean) -> Unit, onMusic: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit, onCredits: () -> Unit, look: SettingCardLook, gap: Dp) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val note = SnakeMathTheme.typography.settingsNote.copy(color = colors.cream, textAlign = TextAlign.Center)
    val noteWidth = Modifier.fillMaxWidth().padding(horizontal = dims.smallGap)
    // With height to spare, the tip and the button move down to the picture's foot.
    Column(verticalArrangement = Arrangement.SpaceBetween) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Setting(R.string.settings_sound, R.string.settings_sound_help, R.string.settings_sound_spoken,
                state.settings.sound, onSound, look) { size, color -> SoundIcon(size, color) }
            Setting(R.string.settings_music, R.string.settings_music_help, R.string.settings_music_spoken,
                state.settings.music, onMusic, look) { size, color -> MusicIcon(size, color) }
            if (state.vibrationAvailable) {
                Setting(R.string.settings_vibration, R.string.settings_vibration_help,
                    R.string.settings_vibration_spoken, state.settings.vibration, onVibration,
                    look) { size, color -> VibrationIcon(size, color) }
            } else {
                SettingUnavailableRow(stringResource(R.string.settings_vibration),
                    stringResource(R.string.settings_vibration_missing), look) { size, color ->
                    VibrationIcon(size, color)
                }
            }
        }
        Column(Modifier.padding(top = gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            BasicText(stringResource(R.string.settings_note), noteWidth, style = note)
            if (state.saveFailed) {
                BasicText(stringResource(R.string.settings_save_failed),
                    noteWidth.semantics { liveRegion = LiveRegionMode.Polite }, style = note)
            }
            PillButton(stringResource(R.string.credits_button), onCredits,
                Modifier.fillMaxWidth().heightIn(min = dims.settingsCreditsHeight),
                icon = { Hearts(1, 1, dims.settingsHeart, 0.dp) },
                labelStyle = SnakeMathTheme.typography.cardSecondary)
        }
    }
}

@Composable
private fun Setting(name: Int, help: Int, spoken: Int, checked: Boolean, onChange: (Boolean) -> Unit,
    look: SettingCardLook,
    icon: @Composable (Modifier, androidx.compose.ui.graphics.Color) -> Unit) {
    val words = stringResource(help)
    SettingSwitchRow(stringResource(name), words,
        stringResource(R.string.settings_spoken, stringResource(spoken), words), checked, onChange, look,
        icon = icon)
}

@Preview(name = "Settings phone", widthDp = 390, heightDp = 844)
@Preview(name = "Settings small phone", widthDp = 320, heightDp = 568)
@Preview(name = "Settings compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Settings tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun SettingsPreview() {
    SnakeMathTheme { SettingsScreen(SettingsUiState(), {}, {}, {}, {}, {}) }
}

@Preview(name = "Settings without vibrator, save failed", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsProblemsPreview() {
    SnakeMathTheme {
        SettingsScreen(SettingsUiState(vibrationAvailable = false, saveFailed = true), {}, {}, {}, {}, {})
    }
}
