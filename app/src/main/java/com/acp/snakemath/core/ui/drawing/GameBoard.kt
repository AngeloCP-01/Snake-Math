package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.graphics.withTranslation
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import androidx.compose.ui.unit.Dp

/**
 * Stateless board. The owner supplies committed history, collectibles, any gold [coin] and visual phase.
 * [classicRunning]: Not null during gameplay in either mode. [skin] changes only how the snake looks, and
 * [theme] only how the board does.
 */
@Composable
fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float,
    modifier: Modifier = Modifier, classicRunning: Boolean? = null, description: String? = null,
    coin: RenderCoin? = null, skin: SnakeSkin = SnakeSkin.LEAFY, theme: BoardTheme = BoardTheme.GRASS) {
    GameBoard(pose, apples, fraction, modifier, classicRunning, ambient = null, description, coin, skin, theme)
}

@Composable
internal fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float,
    modifier: Modifier, classicRunning: Boolean?, ambient: ClassicAmbientBoard?, description: String? = null,
    coin: RenderCoin? = null, skin: SnakeSkin = SnakeSkin.LEAFY, theme: BoardTheme = BoardTheme.GRASS,
    /** The ring of ground between the cells and the frame. */
    clearance: Dp = SnakeMathTheme.dimens.boardClearance) {
    val head = rememberSkinHead(skin)
    val look = BoardLook.of(theme)
    val isClassic = classicRunning != null
    // Both modes use the session renderer. Only Classic supplies an ambient board, even when empty.
    val classicRound = ambient != null
    val board = pose.history.board
    val ambientDrawing = if (ambient != null) {
        val atlas = rememberCritterAtlas(look.critter)
        if (atlas == null) null else remember(look, board, atlas) { ClassicAmbientDrawing(look.critter, board, atlas) }
    } else null
    val food = if (classicRound) look.food else null
    val appleDrawing = remember(food) { AppleDrawing(food) }
    val fruitWeight = remember(appleDrawing) { FruitWeight(appleDrawing, CoinDrawing()) }
    val dims = SnakeMathTheme.dimens
    val spoken = description ?: if (food == null) stringResource(R.string.game_board_description)
        else stringResource(R.string.classic_board_description, stringResource(food.label))
    val session = classicRendererSession(isClassic)
    // What the ground, the fruits and the mouth remember between frames. It only draws.
    val motion = remember(board, look) { BoardMotion(board, look = look) }
    val ground = remember(motion) { GroundDrawing(motion.grass, motion.look) }
    val bump = remember(motion, skin, classicRound) {
        SnakeBump(motion.bumps, SkinLook.of(skin).ribbons, classicRound)
    }
    val mouth = remember(skin) { MouthDrawing(SkinLook.of(skin).line) }
    val effects = LocalBoardEffects.current
    val animate = effects.animate ?: rememberAnimationsOn()
    motion.animate = animate
    motion.fruitWeight = effects.fruitWeight
    val variant = if (HAS_BOARD_VARIANT && classicRunning != null) {
        rememberBoardVariant(board, pose.history.sessionId, classicRunning)
    } else null
    val observer = staticBoardRecordObserver()
    val shadingObserver = shadingDrawObserver()
    val workObserver = wrapWorkObserver()
    val workCompletion = wrapDrawCompletion()
    val meshObserver = classicMeshObserver()
    val probe = boardProbe()
    val style = remember(dims, clearance) {
        StaticBoardStyle(dims.boardFrame, clearance, dims.boardFrameRadius,
            dims.boardFieldRadius, dims.boardGridStroke)
    }
    fun CacheDrawScope.staticBoard(layout: BoardLayout): StaticBoardDrawing {
        ground.prepare(layout, style.fieldRadius.toPx(), effects.onBake)
        ground.onRecord = effects.onRecord
        ground.layerAllowed = effects.layer
        return style.drawing(this, layout, ground, look)
    }
    val static = if (session.options.retainBoard) remember(board, style, isClassic, observer, ground, effects) {
        Modifier.drawWithCache {
            val layout = style.fit(this, board)
            val drawing = layout?.let { staticBoard(it) }
            onDrawBehind {
                if (drawing != null) drawIntoCanvas {
                    recordClassicStaticBoard(isClassic) {
                        // Where the ground is a layer, the moving parts draw it, here as everywhere.
                        drawing.draw(it.nativeCanvas, still = !ground.layers(it.nativeCanvas))
                    }
                    observer?.invoke()
                }
            }
        }
    } else Modifier
    val moving = Modifier.drawWithCache {
        val layout = style.fit(this, board)
        val candidate = if (isClassic) createClassicMesh(pose, head, session, skin) else null
        if (HAS_BOARD_VARIANT && layout != null) variant?.prepare(candidate, layout.cellPx)
        val snake by lazy(LazyThreadSafetyMode.NONE) { SnakeDrawing(head, pose, session.options, probe, skin) }
        val drawing = layout?.takeUnless { session.options.retainBoard }?.let { staticBoard(it) }
        val corners = layout?.let { FrameCorners(it, style.fieldRadius.toPx(), look) }
        // The retained experiment draws the ground on its own layer, which must be ready here as well.
        if (layout != null && drawing == null) {
            ground.prepare(layout, style.fieldRadius.toPx(), effects.onBake)
            ground.layerAllowed = effects.layer
        }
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
                    // Phase is read only in drawing; immutable resources remain cached.
                    val phase = fraction()
                    // Where the ground is a layer of its own, it is drawn again only when it changes.
                    val layered = ground.layers(canvas)
                    motion.pressEachFrame = !layered
                    motion.update(pose, apples, phase, coin?.cell, ambient)
                    if (drawing != null) {
                        recordClassicStaticBoard(isClassic) { drawing.draw(canvas, still = !layered) }
                        observer?.invoke()
                    }
                    if (layered) ground.drawLayer(canvas, motion)
                    val grid = layout.playable
                    val cell = layout.cellPx.toFloat()
                    canvas.save()
                    canvas.clipRect(grid.left.toFloat(), grid.top.toFloat(), grid.right.toFloat(), grid.bottom.toFloat())
                    canvas.translate(grid.left.toFloat(), grid.top.toFloat())
                    canvas.scale(cell, cell)
                    if (HAS_BOARD_VARIANT) variant?.draw(canvas, mesh)
                    val open = motion.mouth
                    mesh?.tongue = open <= MOUTH_SHUT
                    snake.takeIf { mesh == null }?.tongue = open <= MOUTH_SHUT
                    ground.draw(canvas, motion, layered)
                    if (ambient != null) ambientDrawing?.draw(canvas, ambient, motion.ambientPhase, motion)
                    val geometry = ClassicTrace.prepare(tracing) {
                        mesh?.prepare(phase, meshWork) ?: buildSnakeGeometry(pose, phase).also(snake::prepare)
                    }
                    val translations = wrapTranslations(mesh?.artBounds() ?: snake.artBounds(geometry), board)
                    ClassicTrace.pose(tracing, pose, classicRunning == true, translations.size)
                    bump.prepare(geometry, motion)
                    mesh?.bump = bump
                    if (mesh == null) {
                        snake.prepareBump(bump, includeFoodWidth = !canvas.isHardwareAccelerated || Build.VERSION.SDK_INT >= 29)
                    }
                    fun copies(draw: (RoutePoint) -> Unit) {
                        for (translation in translations) {
                            canvas.save(); canvas.translate(translation.x.toFloat(), translation.y.toFloat())
                            draw(translation); canvas.restore()
                        }
                    }
                    val shadowStart = if (work == null) 0L else System.nanoTime()
                    if (mesh != null) mesh.shadows(canvas, translations, board, cell.toDouble())
                    else copies { snake.shadow(canvas, work) }
                    work?.layersRecorded(shadowStart)
                    var fixed = 0
                    var moving = 0
                    val countShading = (tracing && !session.measureMeshWork) || shadingObserver != null
                    val bodyStart = if (work == null) 0L else System.nanoTime()
                    if (mesh != null) mesh.bodies(canvas, translations, board, cell.toDouble())
                    else copies { translation ->
                        val groups = snake.body(canvas, geometry, options, translation, board, cell.toDouble(), work, meshWork)
                        if (countShading) {
                            if (groups and 1 != 0) fixed += GameDrawingTokens.RIBBONS
                            if (groups and 2 != 0) moving += GameDrawingTokens.RIBBONS
                        }
                    }
                    work?.layersRecorded(bodyStart)
                    // Keep the reference renderer's food and coin layer where it was.
                    if (mesh == null) copies { bump.drawFood(canvas) }
                    if (countShading) {
                        ClassicTrace.shading(tracing && !session.measureMeshWork, options, translations.size, fixed, moving)
                        shadingObserver?.invoke(translations.size, fixed, moving)
                    }
                    fruitWeight.draw(canvas, apples, motion)
                    if (coin != null) fruitWeight.drawCoin(canvas, coin, motion, phase)
                    val headPoint = sampleRoute(geometry, geometry.headDistance).point
                    val headX = headPoint.x.toFloat()
                    val headY = headPoint.y.toFloat()
                    // The jaw and the fruit going in lie under the head picture, which keeps its shape.
                    copies {
                        if (options.drawHead && open > MOUTH_SHUT) {
                            canvas.withTranslation(headX, headY) {
                                rotate(Math.toDegrees(geometry.headAngleRadians).toFloat())
                                mouth.draw(this, open)
                            }
                        }
                        fruitWeight.drawSwallowed(canvas, apples, motion, headX, headY)
                        if (coin != null) fruitWeight.drawSwallowedCoin(canvas, coin, motion, headX, headY)
                    }
                    if (ambient != null) {
                        ambientDrawing?.drawSwallowed(canvas, ambient, motion.ambientPhase, motion, headX, headY)
                    }
                    val headStart = if (work == null) 0L else System.nanoTime()
                    copies { translation ->
                        if (mesh != null) mesh.head(canvas, translation, board, cell.toDouble())
                        else snake.head(canvas, geometry, options, work, meshWork)
                    }
                    work?.layersRecorded(headStart)
                    ground.drawFront(canvas, motion, layered)
                    canvas.restore()
                    corners?.draw(canvas)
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

    fun drawing(scope: CacheDrawScope, layout: BoardLayout, ground: GroundDrawing, look: BoardLook) = with(scope) {
        StaticBoardDrawing(layout, ground, look, frameRadius.toPx(), gridStroke.toPx())
    }
}

/** The frame and, unless it is a layer of its own, the still ground. */
private class StaticBoardDrawing(
    layout: BoardLayout,
    private val ground: GroundDrawing,
    private val look: BoardLook,
    private val frameRadius: Float,
    private val gridStroke: Float,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = layout.frame.asRectF()

    fun draw(canvas: Canvas, still: Boolean = true) {
        paint.color = look.frameHighlight
        canvas.drawRoundRect(frame, frameRadius, frameRadius, paint)
        paint.color = look.frame
        canvas.save()
        canvas.clipRect(frame.left, frame.top + gridStroke * 2, frame.right, frame.bottom)
        canvas.drawRoundRect(frame, frameRadius, frameRadius, paint)
        canvas.restore()
        if (still) ground.drawGround(canvas)
    }
}

/**
 * The corners of the cells that reach outside the rounded field, painted as frame again. Only where the ring of
 * ground is narrow do they reach out; elsewhere there is nothing to paint. Each corner is a path of its
 * own, so that what is drawn is as small as the corner and not as large as the board.
 */
private class FrameCorners(layout: BoardLayout, fieldRadius: Float, look: BoardLook) {
    private val corners: List<Path> = run {
        val cells = layout.playable.asRectF()
        val field = Path().apply {
            addRoundRect(layout.field.asRectF(), fieldRadius, fieldRadius, Path.Direction.CW)
        }
        val right = cells.right - fieldRadius
        val bottom = cells.bottom - fieldRadius
        listOf(cells.left to cells.top, right to cells.top, cells.left to bottom, right to bottom)
            .mapNotNull { (x, y) ->
                val corner = Path().apply { addRect(x, y, x + fieldRadius, y + fieldRadius, Path.Direction.CW) }
                corner.takeIf { it.op(field, Path.Op.DIFFERENCE) && !it.isEmpty }
            }
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.frame }

    fun draw(canvas: Canvas) {
        for (index in corners.indices) canvas.drawPath(corners[index], paint)
    }
}

private fun BoardRect.asRectF() = RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
