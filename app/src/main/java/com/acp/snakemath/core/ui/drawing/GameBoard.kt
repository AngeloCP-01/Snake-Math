package com.acp.snakemath.core.ui.drawing

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.res.ResourcesCompat
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** Stateless board. The owner supplies committed history, collectibles and visual phase. */
@Composable
fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float, modifier: Modifier = Modifier) {
    val head = rememberPreparedSnakeHead().asAndroidBitmap()
    val context = LocalContext.current
    val resources = LocalResources.current
    val font = remember(resources) { ResourcesCompat.getFont(context, R.font.baloo2_extra_bold) }
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val description = stringResource(R.string.game_board_description)
    Spacer(modifier.semantics { contentDescription = description }.drawWithCache {
        val layout = fitBoard(pose.history.board, size.width.toDouble(), size.height.toDouble(),
            dims.boardFrame.toPx().toDouble(), dims.boardClearance.toPx().toDouble())
        val snake = SnakeDrawing(head, pose)
        val appleDrawing = AppleDrawing(font)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val board = pose.history.board
        val fieldRadius = dims.boardFieldRadius.toPx()
        val frameRadius = dims.boardFrameRadius.toPx()
        val gridStroke = dims.boardGridStroke.toPx()
        val frameRect = layout?.frame?.asRectF()
        val fieldRect = layout?.field?.asRectF()
        onDrawBehind {
            if (layout != null && frameRect != null && fieldRect != null) drawIntoCanvas { composeCanvas ->
                val canvas = composeCanvas.nativeCanvas
                paint.color = colors.boardHighlight.toArgb()
                canvas.drawRoundRect(frameRect, frameRadius, frameRadius, paint)
                paint.color = colors.boardFrame.toArgb()
                canvas.save(); canvas.clipRect(frameRect.left, frameRect.top + gridStroke * 2, frameRect.right, frameRect.bottom)
                canvas.drawRoundRect(frameRect, frameRadius, frameRadius, paint); canvas.restore()
                paint.color = colors.boardField.toArgb()
                canvas.drawRoundRect(fieldRect, fieldRadius, fieldRadius, paint)
                val grid = layout.playable
                val cell = layout.cellPx.toFloat()
                canvas.save()
                canvas.clipRect(grid.left.toFloat(), grid.top.toFloat(), grid.right.toFloat(), grid.bottom.toFloat())
                paint.color = colors.boardGrid.toArgb()
                paint.strokeWidth = gridStroke
                for (x in 0..board.columns) {
                    val px = grid.left.toFloat() + x * cell
                    canvas.drawLine(px, grid.top.toFloat(), px, grid.bottom.toFloat(), paint)
                }
                for (y in 0..board.rows) {
                    val py = grid.top.toFloat() + y * cell
                    canvas.drawLine(grid.left.toFloat(), py, grid.right.toFloat(), py, paint)
                }
                canvas.translate(grid.left.toFloat(), grid.top.toFloat())
                canvas.scale(cell, cell)
                // Phase is read only in drawing; immutable resources remain cached.
                val geometry = buildSnakeGeometry(pose, fraction())
                snake.prepare(geometry)
                val translations = wrapTranslations(snake.artBounds(geometry), board)
                fun copies(draw: () -> Unit) {
                    for (translation in translations) {
                        canvas.save(); canvas.translate(translation.x.toFloat(), translation.y.toFloat())
                        draw(); canvas.restore()
                    }
                }
                copies { snake.shadow(canvas) }
                copies { snake.body(canvas, geometry) }
                apples.forEach { appleDrawing.draw(canvas, it) }
                copies { snake.head(canvas, geometry) }
                canvas.restore()
            }
        }
    })
}

private fun BoardRect.asRectF() = RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
