package com.acp.snakemath.feature.results

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.acp.snakemath.R
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.ui.components.droppable
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.StillBoard
import com.acp.snakemath.core.ui.drawing.rememberPreparedSnakeHead
import com.acp.snakemath.core.ui.drawing.stillScene
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The head about to meet the body, as in the design. Cells from the head. */
private val bump = stillScene(BoardRect(0.0, -.35, 9.0, 3.15),
    listOf(4 to 1, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2, 5 to 2, 4 to 2, 3 to 2, 2 to 2), .12f,
    heading = Direction.DOWN)

/** The end of a Classic round: a loss shows what happened, unless the round set a new best. */
@Composable
fun ClassicResultsOverlay(score: Int, best: Int?, beatenBest: Int?, completed: Boolean, onRetry: () -> Unit,
    onHome: () -> Unit, modifier: Modifier = Modifier) {
    ResultsCard(completed, score, best, beatenBest, stringResource(R.string.classic_mode), null, onRetry,
        onHome, modifier) {
        if (!completed && beatenBest == null) {
            BumpPicture(Modifier.droppable())
            ResultsNote(stringResource(R.string.result_bumped))
        }
    }
}

/** A still picture. It has no words; the sentence below it says what it shows. */
@Composable
private fun BumpPicture(modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.modePictureRadius)
    Box(modifier.fillMaxWidth().height(dims.resultPictureHeight).testTag("result_picture").clip(shape)
        .background(colors.boardField).border(dims.border, colors.border, shape).padding(dims.border)) {
        StillBoard(bump, bump, 0f, rememberPreparedSnakeHead(), Modifier.fillMaxSize())
    }
}
