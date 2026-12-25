package com.acp.snakemath.feature.results

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.acp.snakemath.R
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.ui.components.CardPicture
import com.acp.snakemath.core.ui.components.droppable
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.stillScene

/** The head about to meet the body, as in the design. Cells from the head. */
private val bump = stillScene(BoardRect(0.0, -.35, 9.0, 3.15),
    listOf(4 to 1, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2, 5 to 2, 4 to 2, 3 to 2, 2 to 2), .12f,
    heading = Direction.DOWN)

/** The end of a Classic round: a loss shows what happened, unless the round set a new best. */
@Composable
fun ClassicResultsOverlay(score: Int, best: Int?, beatenBest: Int?, completed: Boolean, onRetry: () -> Unit,
    onHome: () -> Unit, modifier: Modifier = Modifier, coins: Int = 0, coinTotal: Int? = null) {
    ResultsCard(completed, score, best, beatenBest, stringResource(R.string.classic_mode), null, onRetry,
        onHome, modifier, coins, coinTotal) {
        if (!completed && beatenBest == null) {
            // The sentence below says what the picture shows.
            CardPicture(bump, "result_picture", Modifier.droppable())
            ResultsNote(stringResource(R.string.result_bumped))
        }
    }
}
