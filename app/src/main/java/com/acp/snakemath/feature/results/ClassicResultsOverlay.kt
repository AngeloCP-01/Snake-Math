package com.acp.snakemath.feature.results

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.components.CardPicture
import com.acp.snakemath.core.ui.components.droppable
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.PictureCell
import com.acp.snakemath.core.ui.drawing.PictureScene

/** The head about to meet the body, as in the design. Cells from the head. */
private val bump = PictureScene(BoardRect(0.0, -.35, 9.0, 3.15),
    snake = listOf(4 to 1, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2, 5 to 2, 4 to 2, 3 to 2, 2 to 2)
        .map { PictureCell(it.first, it.second) },
    trail = (1 downTo -4).map { PictureCell(it, 2) }, phase = .12f, heading = Direction.DOWN, grows = true)

/** The end of a Classic round: a loss shows what happened, unless the round set a new best. */
@Composable
fun ClassicResultsOverlay(score: Int, best: Int?, beatenBest: Int?, completed: Boolean, onRetry: () -> Unit,
    onHome: () -> Unit, modifier: Modifier = Modifier, coins: Int = 0, coinTotal: Int? = null,
    skin: SnakeSkin = SnakeSkin.LEAFY, theme: BoardTheme = BoardTheme.GRASS) {
    ResultsCard(completed, score, best, beatenBest, stringResource(R.string.classic_mode), null, onRetry,
        onHome, modifier, coins, coinTotal) {
        if (!completed && beatenBest == null) {
            // The sentence below says what the picture shows.
            CardPicture(skin, theme, bump, "result_picture", Modifier.droppable())
            ResultsNote(stringResource(R.string.result_bumped))
        }
    }
}
