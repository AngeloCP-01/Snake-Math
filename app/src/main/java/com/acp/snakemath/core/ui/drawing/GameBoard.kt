package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.res.ResourcesCompat
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.SnakeMathColors
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import androidx.compose.ui.unit.Dp

/**
 * Stateless board. The owner supplies committed history, collectibles and visual phase.
 * [classicRunning]: Not null for a live round in either mode.
 */
@Composable
fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float,
    modifier: Modifier = Modifier, classicRunning: Boolean? = null, description: String? = null) {
    GameBoard(pose, apples, fraction, modifier, classicRunning, ambient = null, description)
}

@Composable
internal fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float,
    modifier: Modifier, classicRunning: Boolean?, ambient: ClassicAmbientBoard?, description: String? = null) {
    val head = rememberPreparedSnakeHead().asAndroidBitmap()
    val ambientDrawing = if (ambient != null) remember { ClassicAmbientDrawing() } else null
    val context = LocalContext.current
    val resources = LocalResources.current
    val font = remember(resources) { ResourcesCompat.getFont(context, R.font.baloo2_extra_bold) }
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val spoken = description ?: stringResource(R.string.game_board_description)
    val isClassic = classicRunning != null
    val session = classicRendererSession(isClassic)
    val board = pose.history.board
    val variant = if (HAS_BOARD_VARIANT && classicRunning != null) {
        rememberBoardVariant(board, pose.history.sessionId, classicRunning)
    } else null
    val observer = staticBoardRecordObserver()
    val shadingObserver = shadingDrawObserver()
    val workObserver = wrapWorkObserver()
    val workCompletion = wrapDrawCompletion()
    val meshObserver = classicMeshObserver()
    val probe = boardProbe()
    val style = remember(colors, dims) {
        StaticBoardStyle(colors, dims.boardFrame, dims.boardClearance, dims.boardFrameRadius,
            dims.boardFieldRadius, dims.boardGridStroke)
    }
    val static = if (session.options.retainBoard) remember(board, style, isClassic, observer) {
        Modifier.drawWithCache {
            val layout = style.fit(this, board)
            val drawing = layout?.let { style.drawing(this, it, board) }
            onDrawBehind {
                if (drawing != null) drawIntoCanvas {
                    recordClassicStaticBoard(isClassic) { drawing.draw(it.nativeCanvas) }
                    observer?.invoke()
                }
            }
        }
    } else Modifier
    val moving = Modifier.drawWithCache {
        val layout = style.fit(this, board)
        val candidate = if (isClassic) createClassicMesh(pose, head, session) else null
        if (HAS_BOARD_VARIANT && layout != null) variant?.prepare(candidate, layout.cellPx)
        val snake by lazy(LazyThreadSafetyMode.NONE) { SnakeDrawing(head, pose, session.options, probe) }
        val appleDrawing = AppleDrawing(font)
        val drawing = layout?.takeUnless { session.options.retainBoard }?.let { style.drawing(this, it, board) }
        onDrawBehind {
            if (layout != null) drawIntoCanvas { composeCanvas ->
                ClassicTrace.draw(classicRunning) { tracing ->
                    probe?.begin()
                    val work = WrapDrawWork.start(session, tracing, workObserver != null)
                    val canvas = composeCanvas.nativeCanvas
                    val effective = effectiveClassicRenderer(session, candidate, canvas)
                    val mesh = candidate.takeIf { effective === session }
                    val options = effective.options
                    val meshWork = ClassicMeshWork.start(session, effective, tracing, meshObserver != null)
                    recordClassicRendererIdentity(effective, tracing)
                    if (drawing != null) {
                        recordClassicStaticBoard(isClassic) { drawing.draw(canvas) }
                        observer?.invoke()
                    }
                    val grid = layout.playable
                    val cell = layout.cellPx.toFloat()
                    canvas.save()
                    canvas.clipRect(grid.left.toFloat(), grid.top.toFloat(), grid.right.toFloat(), grid.bottom.toFloat())
                    canvas.translate(grid.left.toFloat(), grid.top.toFloat())
                    canvas.scale(cell, cell)
                    if (HAS_BOARD_VARIANT) variant?.draw(canvas, mesh)
                    // Phase is read only in drawing; immutable resources remain cached.
                    val phase = fraction()
                    if (ambient != null) ambientDrawing?.draw(canvas, ambient, phase)
                    val geometry = ClassicTrace.prepare(tracing) {
                        mesh?.prepare(phase, meshWork) ?: buildSnakeGeometry(pose, phase).also(snake::prepare)
                    }
                    val translations = wrapTranslations(mesh?.artBounds() ?: snake.artBounds(geometry), board)
                    ClassicTrace.pose(tracing, pose, classicRunning == true, translations.size)
                    fun copies(draw: (RoutePoint) -> Unit) {
                        for (translation in translations) {
                            canvas.save(); canvas.translate(translation.x.toFloat(), translation.y.toFloat())
                            draw(translation); canvas.restore()
                        }
                    }
                    val shadowStart = if (work == null) 0L else System.nanoTime()
                    copies { translation ->
                        if (mesh != null) mesh.shadow(canvas, translation, board, cell.toDouble())
                        else snake.shadow(canvas, work)
                    }
                    work?.layersRecorded(shadowStart)
                    var fixed = 0
                    var moving = 0
                    val countShading = (tracing && !session.measureMeshWork) || shadingObserver != null
                    val bodyStart = if (work == null) 0L else System.nanoTime()
                    copies { translation ->
                        if (mesh != null) {
                            mesh.body(canvas, translation, board, cell.toDouble())
                        } else {
                            val groups = snake.body(canvas, geometry, options, translation, board, cell.toDouble(), work, meshWork)
                            if (countShading) {
                                if (groups and 1 != 0) fixed += GameDrawingTokens.RIBBONS
                                if (groups and 2 != 0) moving += GameDrawingTokens.RIBBONS
                            }
                        }
                    }
                    work?.layersRecorded(bodyStart)
                    if (countShading) {
                        ClassicTrace.shading(tracing && !session.measureMeshWork, options, translations.size, fixed, moving)
                        shadingObserver?.invoke(translations.size, fixed, moving)
                    }
                    apples.forEach { appleDrawing.draw(canvas, it) }
                    val headStart = if (work == null) 0L else System.nanoTime()
                    copies { translation ->
                        if (mesh != null) mesh.head(canvas, translation, board, cell.toDouble())
                        else snake.head(canvas, geometry, options, work, meshWork)
                    }
                    work?.layersRecorded(headStart)
                    canvas.restore()
                    if (work != null) {
                        if (tracing) work.record()
                        workObserver?.invoke(work)
                    }
                    if (HAS_BOARD_VARIANT && meshWork != null) variant?.record(meshWork, tracing)
                    meshWork?.finish(phase, translations.size, tracing, meshObserver)
                    probe?.finish(effective, pose, apples, size.width, size.height, layout, phase, translations)
                    if (tracing) work?.recordCompletion(workCompletion)
                }
            }
        }
    }
    ClassicBoardSurface(
        modifier.semantics { contentDescription = spoken },
        session, isClassic, reference = moving, static = static, moving = moving,
    )
}

private data class StaticBoardStyle(
    val colors: SnakeMathColors,
    val frame: Dp,
    val clearance: Dp,
    val frameRadius: Dp,
    val fieldRadius: Dp,
    val gridStroke: Dp,
) {
    fun fit(scope: CacheDrawScope, board: BoardSize) = with(scope) {
        fitBoard(board, size.width.toDouble(), size.height.toDouble(),
            frame.toPx().toDouble(), clearance.toPx().toDouble())
    }

    fun drawing(scope: CacheDrawScope, layout: BoardLayout, board: BoardSize) = with(scope) {
        StaticBoardDrawing(layout, board, colors, frameRadius.toPx(), fieldRadius.toPx(), gridStroke.toPx())
    }
}

private class StaticBoardDrawing(
    layout: BoardLayout,
    private val board: BoardSize,
    private val colors: SnakeMathColors,
    private val frameRadius: Float,
    private val fieldRadius: Float,
    private val gridStroke: Float,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = layout.frame.asRectF()
    private val field = layout.field.asRectF()
    private val grid = layout.playable.asRectF()
    private val cell = layout.cellPx.toFloat()

    fun draw(canvas: Canvas) {
        paint.color = colors.boardHighlight.toArgb()
        canvas.drawRoundRect(frame, frameRadius, frameRadius, paint)
        paint.color = colors.boardFrame.toArgb()
        canvas.save()
        canvas.clipRect(frame.left, frame.top + gridStroke * 2, frame.right, frame.bottom)
        canvas.drawRoundRect(frame, frameRadius, frameRadius, paint)
        canvas.restore()
        paint.color = colors.boardField.toArgb()
        canvas.drawRoundRect(field, fieldRadius, fieldRadius, paint)
        canvas.save()
        canvas.clipRect(grid)
        paint.color = colors.boardGrid.toArgb()
        paint.strokeWidth = gridStroke
        for (x in 0..board.columns) {
            val px = grid.left + x * cell
            canvas.drawLine(px, grid.top, px, grid.bottom, paint)
        }
        for (y in 0..board.rows) {
            val py = grid.top + y * cell
            canvas.drawLine(grid.left, py, grid.right, py, paint)
        }
        canvas.restore()
    }
}

private fun BoardRect.asRectF() = RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
