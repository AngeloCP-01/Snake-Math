package com.acp.snakemath.core.ui.drawing

import android.graphics.Paint
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import kotlin.math.min

/** A moment of a game, in cells. [view] is the part that must be seen; the grid fills the rest. */
internal class StillScene(val pose: SnakeRenderPose, val fruits: List<RenderApple>, val phase: Float,
    val view: BoardRect, val alignStart: Boolean)

// Still pictures are a few cells across. The board only has to be large enough to hold them.
private val BOARD = BoardSize(12, 16)

/**
 * A scene with a snake that moves [heading]. [snake] lists its cells from the head, and [phase] is how far
 * the head has moved past its cell. With [alignStart] spare width is left after [view], not around it.
 */
internal fun stillScene(view: BoardRect, snake: List<Pair<Int, Int>>, phase: Float,
    fruits: List<RenderApple> = emptyList(), alignStart: Boolean = false,
    heading: Direction = Direction.RIGHT): StillScene {
    val cells = snake.map { GridPoint(it.first, it.second) }
    val ahead = BOARD.neighbor(cells.first(), heading)
    // Growing keeps the tail where it is while the head moves on.
    val pose = SnakeRenderPose(RenderHistoryReducer.reset(0, BOARD, cells), heading,
        PlannedMove(heading, ahead, grows = true, hitsBody = false), false)
    return StillScene(pose, fruits, phase, view, alignStart)
}

/** Told of every draw of a still picture. Tests use it; the app leaves it unset. */
internal val LocalStillBoardObserver = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * A still picture of the game, drawn with the game's own drawing code. It shows [scene], or [flat]
 * when its height is less than [flatBelow] of its width. [over] draws on top of it, measured in cells.
 * It has no loop and no semantics, and it has its own layer, so it is drawn again only when its size or
 * scene changes.
 */
@Composable
internal fun StillBoard(scene: StillScene, flat: StillScene, flatBelow: Float, head: ImageBitmap,
    modifier: Modifier = Modifier, over: DrawScope.() -> Unit = {}) {
    val colors = SnakeMathTheme.colors
    val gridStroke = SnakeMathTheme.dimens.boardGridStroke
    val observer = LocalStillBoardObserver.current
    Spacer(modifier.graphicsLayer().drawWithCache {
        val shown = if (size.height < size.width * flatBelow) flat else scene
        val view = shown.view
        val cell = min(size.width / view.width.toFloat(), size.height / view.height.toFloat())
        val left = if (shown.alignStart) -view.left.toFloat() * cell
            else (size.width - (view.left + view.right).toFloat() * cell) / 2
        val top = (size.height - (view.top + view.bottom).toFloat() * cell) / 2
        val options = ClassicRendererOptions.Reference
        val snake = SnakeDrawing(head.asAndroidBitmap(), shown.pose, options)
        val geometry = buildSnakeGeometry(shown.pose, shown.phase).also(snake::prepare)
        val fruits = AppleDrawing()
        val grid = Paint().apply { color = colors.boardGrid.toArgb(); strokeWidth = gridStroke.toPx() }
        onDrawBehind {
            drawRect(colors.boardField)
            if (cell > 0) drawIntoCanvas {
                val canvas = it.nativeCanvas
                var x = left.mod(cell)
                while (x <= size.width) { canvas.drawLine(x, 0f, x, size.height, grid); x += cell }
                var y = top.mod(cell)
                while (y <= size.height) { canvas.drawLine(0f, y, size.width, y, grid); y += cell }
                canvas.save()
                canvas.translate(left, top)
                canvas.scale(cell, cell)
                // The order of the game: the fruits lie on the body and the head passes over them.
                snake.shadow(canvas)
                snake.body(canvas, geometry, options, RoutePoint(0.0, 0.0), shown.pose.history.board,
                    cell.toDouble())
                for (fruit in shown.fruits) fruits.draw(canvas, fruit)
                snake.head(canvas, geometry, options)
                canvas.restore()
            }
            if (cell > 0) withTransform({
                translate(left, top)
                scale(cell, cell, Offset.Zero)
            }, over)
            observer?.invoke()
        }
    })
}
