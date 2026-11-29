package com.acp.snakemath.debug.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.drawing.GameBoard
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import kotlinx.coroutines.isActive

@Composable
fun RendererInspectionScreen(initialBoard: BoardSize, initialScene: String? = null,
    initialInterval: Int = 0, initialPhase: Float = 0f) {
    var columns by rememberSaveable { mutableIntStateOf(initialBoard.columns) }
    var sceneId by rememberSaveable { mutableStateOf(initialScene ?: "ready") }
    var interval by rememberSaveable { mutableIntStateOf(initialInterval.coerceAtLeast(0)) }
    val phase = rememberSaveable { mutableFloatStateOf(if (initialPhase.isNaN()) 0f else initialPhase.coerceIn(0f, 1f)) }
    var speed by rememberSaveable { mutableLongStateOf(240L) }
    var playing by remember { mutableStateOf(false) }
    val scenes = remember(columns) { inspectionScenes(BoardSize(columns, 16)) }
    val scene = scenes.firstOrNull { it.id == sceneId } ?: scenes.first()
    val frame = frameAt(scene, interval)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) playing = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(playing, scene, speed) {
        if (playing) {
            var playback = InspectionPlaybackState(PlaybackPosition(interval.coerceIn(scene.frames.indices), phase.floatValue),
                true, speed, null)
            while (isActive && playback.playing) {
                playback = advancePlayback(playback, withFrameNanos { it }, scene.frames.size)
                interval = playback.position.intervalIndex
                phase.floatValue = playback.position.fraction
                if (!playback.playing) playing = false
            }
        }
    }
    fun selectPosition(position: PlaybackPosition) {
        playing = false
        val selected = seek(InspectionPlaybackState(position, false, speed, null), position, scene.frames.size)
        interval = selected.position.intervalIndex
        phase.floatValue = selected.position.fraction
    }
    fun selectScene(nextId: String) {
        playing = false; sceneId = nextId; interval = 0; phase.floatValue = 0f
    }
    val colors = SnakeMathTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.forest).safeDrawingPadding().padding(16.dp)) {
        val stackedBoardHeight = maxHeight * .52f
        val controls: @Composable (Modifier) -> Unit = { modifier ->
            InspectionControls(scene.id, interval.coerceIn(scene.frames.indices), scene.frames.size, columns, playing, speed,
                { phase.floatValue }, modifier,
                onScene = { offset -> selectScene(scenes[(scenes.indexOf(scene) + offset + scenes.size) % scenes.size].id) },
                onProfile = { selected -> playing = false; columns = selected; interval = 0; phase.floatValue = 0f },
                onPlay = {
                    val next = if (playing) pause(InspectionPlaybackState(PlaybackPosition(interval, phase.floatValue), true, speed, null))
                    else play(InspectionPlaybackState(PlaybackPosition(interval, phase.floatValue), false, speed, null), scene.frames.size)
                    interval = next.position.intervalIndex; phase.floatValue = next.position.fraction; playing = next.playing
                },
                onReset = { selectPosition(PlaybackPosition(0, 0f)) },
                onInterval = { offset -> selectPosition(PlaybackPosition(interval + offset, 0f)) },
                onPhase = { selected -> selectPosition(PlaybackPosition(interval, selected)) },
                onSpeed = { selected -> playing = false; speed = selected })
        }
        if (maxWidth >= 760.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GameBoard(frame.pose, frame.apples, { phase.floatValue }, Modifier.weight(1f).fillMaxHeight().testTag("inspection-board"))
                controls(Modifier.width(360.dp).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GameBoard(frame.pose, frame.apples, { phase.floatValue },
                    Modifier.fillMaxWidth().height(stackedBoardHeight).testTag("inspection-board"))
                controls(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun InspectionControls(sceneId: String, interval: Int, count: Int, columns: Int, playing: Boolean,
    speed: Long, phase: () -> Float, modifier: Modifier, onScene: (Int) -> Unit, onProfile: (Int) -> Unit,
    onPlay: () -> Unit, onReset: () -> Unit, onInterval: (Int) -> Unit, onPhase: (Float) -> Unit, onSpeed: (Long) -> Unit) {
    val colors = SnakeMathTheme.colors
    val type = SnakeMathTheme.typography
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(stringResource(R.string.inspection_title), style = type.title.copy(color = colors.cream))
        BasicText(stringResource(sceneLabel(sceneId)), style = type.body.copy(color = colors.cream))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InspectionButton(stringResource(R.string.inspection_previous_scene), "scene-previous", { onScene(-1) }, Modifier.weight(1f))
            InspectionButton(stringResource(R.string.inspection_next_scene), "scene-next", { onScene(1) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InspectionButton(stringResource(R.string.inspection_phone), "profile-phone", { onProfile(12) }, Modifier.weight(1f), columns == 12)
            InspectionButton(stringResource(R.string.inspection_tablet), "profile-tablet", { onProfile(20) }, Modifier.weight(1f), columns == 20)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InspectionButton(stringResource(if (playing) R.string.inspection_pause else R.string.inspection_play), "play", onPlay, Modifier.weight(1f))
            InspectionButton(stringResource(R.string.inspection_reset), "reset", onReset, Modifier.weight(1f))
        }
        BasicText(stringResource(R.string.inspection_interval, interval + 1, count),
            Modifier.testTag("interval-label"), style = type.label.copy(color = colors.cream))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InspectionButton(stringResource(R.string.inspection_previous_interval), "interval-previous", { onInterval(-1) }, Modifier.weight(1f))
            InspectionButton(stringResource(R.string.inspection_next_interval), "interval-next", { onInterval(1) }, Modifier.weight(1f))
        }
        BasicText(stringResource(R.string.inspection_phase), style = type.label.copy(color = colors.cream))
        PhaseSlider(phase, onPhase)
        for (row in listOf(listOf(0f, .25f, .35f), listOf(.5f, .75f, 1f))) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in row) InspectionButton(stringResource(R.string.inspection_phase_value, value), "phase-$value",
                    { onPhase(value) }, Modifier.weight(1f), !playing && phase() == value)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (value in listOf(240L, 480L, 960L)) InspectionButton(stringResource(R.string.inspection_speed, value), "speed-$value",
                { onSpeed(value) }, Modifier.weight(1f), speed == value)
        }
    }
}

@Composable
private fun InspectionButton(label: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    selected: Boolean = false) {
    val colors = SnakeMathTheme.colors
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box(modifier.heightIn(min = 48.dp).testTag(tag)
        .background(colors.panel, RoundedCornerShape(12.dp))
        .border(2.dp, if (focused) colors.cream else if (selected) colors.lime else colors.border, RoundedCornerShape(12.dp))
        .semantics { this.selected = selected }
        .clickable(interactionSource = interactions, indication = androidx.compose.foundation.LocalIndication.current,
            role = Role.Button, onClick = onClick).padding(8.dp), contentAlignment = Alignment.Center) {
        BasicText(label, style = SnakeMathTheme.typography.label.copy(color = colors.cream,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    }
}

@Composable
private fun PhaseSlider(phase: () -> Float, onPhase: (Float) -> Unit) {
    val label = stringResource(R.string.inspection_phase)
    val colors = SnakeMathTheme.colors
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Canvas(Modifier.fillMaxWidth().height(48.dp).testTag("phase-slider")
        .then(if (focused) Modifier.border(2.dp, colors.cream, RoundedCornerShape(8.dp)) else Modifier)
        .semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(phase(), 0f..1f)
            setProgress { onPhase(it.coerceIn(0f, 1f)); true }
        }
        .onKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key in listOf(Key.DirectionLeft, Key.DirectionRight)) {
                onPhase((phase() + if (event.key == Key.DirectionRight) .05f else -.05f).coerceIn(0f, 1f)); true
            } else false
        }.focusable(interactionSource = interactions)
        .pointerInput(onPhase) { detectTapGestures { onPhase((it.x / size.width).coerceIn(0f, 1f)) } }
        .pointerInput(onPhase) { detectHorizontalDragGestures { change, _ ->
            change.consume(); onPhase((change.position.x / size.width).coerceIn(0f, 1f))
        } }) {
        val inset = 8.dp.toPx()
        val y = size.height / 2
        drawLine(colors.border, Offset(inset, y), Offset(size.width - inset, y), 4.dp.toPx())
        val x = inset + (size.width - 2 * inset) * phase()
        drawLine(colors.lime, Offset(inset, y), Offset(x, y), 4.dp.toPx())
        drawCircle(colors.cream, 8.dp.toPx(), Offset(x, y))
    }
}

private fun sceneLabel(id: String): Int = when (id) {
    "ready" -> R.string.inspection_ready
    "first-up" -> R.string.inspection_first_up
    "straight-right" -> R.string.inspection_straight_right
    "straight-left" -> R.string.inspection_straight_left
    "straight-up" -> R.string.inspection_straight_up
    "straight-down" -> R.string.inspection_straight_down
    "clockwise" -> R.string.inspection_clockwise
    "counterclockwise" -> R.string.inspection_counterclockwise
    "short" -> R.string.inspection_short
    "long" -> R.string.inspection_long
    "growth" -> R.string.inspection_growth
    "lethal" -> R.string.inspection_lethal
    "terminal" -> R.string.inspection_terminal
    "head-right" -> R.string.inspection_head_right
    "head-left" -> R.string.inspection_head_left
    "head-up" -> R.string.inspection_head_up
    "head-down" -> R.string.inspection_head_down
    "tail-right" -> R.string.inspection_tail_right
    "tail-left" -> R.string.inspection_tail_left
    "tail-up" -> R.string.inspection_tail_up
    "tail-down" -> R.string.inspection_tail_down
    "corner-wrap" -> R.string.inspection_corner_wrap
    "crossing-labels" -> R.string.inspection_crossing_labels
    "full-board" -> R.string.inspection_full_board
    "repeated" -> R.string.inspection_repeated
    else -> error("Unknown inspection scene $id")
}
