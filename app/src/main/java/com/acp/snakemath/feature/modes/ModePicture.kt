package com.acp.snakemath.feature.modes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.components.FruitIcon
import com.acp.snakemath.core.ui.components.lineBox
import com.acp.snakemath.core.ui.components.text
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

// The pictures of the designs, in cells. The board only has to be large enough to hold them.
private val BOARD = BoardSize(12, 16)

/** How far the head has moved past its cell. */
private const val PHASE = .62f

private fun cells(vararg at: Pair<Int, Int>) = at.map { GridPoint(it.first, it.second) }

private fun scene(view: BoardRect, snake: List<GridPoint>, vararg fruits: Pair<Fruit, Pair<Int, Int>>): StillScene {
    val ahead = BOARD.neighbor(snake.first(), Direction.RIGHT)
    // Growing keeps the tail where it is while the head moves on.
    val pose = SnakeRenderPose(RenderHistoryReducer.reset(0, BOARD, snake), Direction.RIGHT,
        PlannedMove(Direction.RIGHT, ahead, grows = true, hitsBody = false), false)
    return StillScene(pose, fruits.map { (fruit, at) ->
        RenderApple(GridPoint(at.first, at.second), fruit, GameDrawingTokens.ANSWER_FRUIT_SCALE)
    }, PHASE, view)
}

private val straight = cells(3 to 1, 2 to 1, 1 to 1)
private val classicCurved = scene(BoardRect(0.0, 0.0, 9.0, 4.4),
    cells(5 to 1, 4 to 1, 4 to 2, 4 to 3, 3 to 3, 2 to 3, 1 to 3), Fruit.APPLE to (7 to 1))
private val classicFlat = scene(BoardRect(0.0, .4, 9.0, 2.6),
    cells(4 to 1, 3 to 1, 2 to 1, 1 to 1), Fruit.APPLE to (7 to 1))
private val mdasSpread = scene(BoardRect(0.0, -.2, 10.0, 3.2), straight,
    Fruit.ORANGE to (6 to 1), Fruit.GUAVA to (8 to 0), Fruit.APPLE to (8 to 2))
private val mdasRow = scene(BoardRect(0.0, .3, 11.0, 2.7), straight,
    Fruit.ORANGE to (5 to 1), Fruit.GUAVA to (7 to 1), Fruit.APPLE to (9 to 1))

/** 5 + 3 × 2, which is 11, the orange. */
private val question = MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY))
private val answerValues = listOf(11, 16, 13)

/** A still picture of one mode. It is decoration: the card's own text says what the mode is. */
@Composable
internal fun ModePicture(mdas: Boolean, answers: Boolean, wide: Boolean, head: ImageBitmap,
    modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.modePictureRadius)
    val tag = "mode_picture_" + if (!mdas) "classic" else if (answers) "mdas_answers" else "mdas"
    Column(modifier.clearAndSetSemantics { testTag = tag }.clip(shape)
        .border(dims.modePictureFrame, SnakeMathTheme.colors.boardFrame, shape).padding(dims.modePictureFrame)) {
        if (mdas) QuestionBand(answers, wide)
        val board = Modifier.weight(1f).fillMaxWidth()
        if (mdas) StillBoard(mdasSpread, mdasRow, .3f, head, board)
        else StillBoard(classicCurved, classicFlat, .42f, head, board)
    }
}

@Composable
private fun QuestionBand(answers: Boolean, wide: Boolean) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val density = LocalDensity.current
    // Part of the picture, so its text keeps its size when the system text grows.
    fun TextStyle.fixed() = with(density) {
        copy(fontSize = fontSize.value.dp.toSp(), lineHeight = lineHeight.value.dp.toSp())
    }
    val ask = (if (wide) type.modeAskWide else if (answers) type.modeAsk else type.modeAskSmall).fixed()
    val choice = (if (wide) type.modeChoiceWide else type.modeChoice).fixed()
    Column(Modifier.fillMaxWidth().background(colors.questionCard).drawBehind {
        val line = dims.border.toPx()
        drawLine(colors.border, Offset(0f, size.height - line / 2), Offset(size.width, size.height - line / 2), line)
    }.padding(vertical = 4.dp)) {
        BasicText(stringResource(R.string.math_prompt, question.text()),
            Modifier.lineBox(with(density) { ask.lineHeight.toDp() }),
            style = ask.copy(color = colors.titleCreamBottom, textAlign = TextAlign.Center), maxLines = 1,
            softWrap = false)
        if (answers) {
            val height = with(density) { choice.lineHeight.toDp() }
            Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dims.modeChoiceSpacing, Alignment.CenterHorizontally)) {
                for ((fruit, value) in Fruit.entries.zip(answerValues)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dims.choiceGap)) {
                        FruitIcon(fruit, if (wide) dims.modeChoiceIconWide else dims.modeChoiceIcon)
                        BasicText("$value", Modifier.height(height).wrapContentHeight(unbounded = true),
                            style = choice.copy(color = colors.cream), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
