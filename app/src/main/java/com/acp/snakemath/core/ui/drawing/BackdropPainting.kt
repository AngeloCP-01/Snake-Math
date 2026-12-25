package com.acp.snakemath.core.ui.drawing

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.WorkerThread
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.acp.snakemath.R
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** How far under the board's upper edge the dim side scenery stands, in dp. */
private const val HORIZON_UNDER_BOARD = 12f
/** With less than this above the board there is no side scenery. */
private const val LEAST_HORIZON = 120f
/** A screen this much wider than the design at the pile's scale has its corners apart, not stretched. */
private const val WIDE = 1.15f
/** How the ground rises again beside what must stay clear: how steeply, and how round its turns are. */
private const val CLEAR_SLOPE = 1.2f
private const val CLEAR_TURN = 40f
private const val CLEAR_SOFTNESS = 24f
private const val CLEAR_MARGIN = 2f
private const val SAMPLE = 2f
/** How far a stroke may reach past its piece's box in a group drawn as one. */
private const val LAYER_MARGIN = 2f
/** NIGHT's shade under the line: enough for its lightest colour, and how far out it fades. */
private const val SHADE = .45f
private const val SHADE_FEATHER = 16f

/**
 * The scenery of one board for a screen of [width] by [height] pixels, [density] to a dp, with [room] as the
 * screen measured it. Takes a while, so it is made off the main thread.
 */
@WorkerThread
internal fun renderBackdrop(scene: BackdropScene, room: BackdropRoom, width: Int, height: Int,
    density: Float): Bitmap {
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    canvas.scale(density, density)
    BackdropPainter(canvas, scene, room, width / density, height / density).paint()
    bitmap.prepareToDraw()
    return bitmap
}

/**
 * The forest picture in NIGHT's colours, at the screen's size, cropped as the forest is. Its lit leaves are
 * shaded around [line], in dp, so that cream text stays readable where it reaches them.
 */
@WorkerThread
internal fun renderNight(resources: Resources, width: Int, height: Int, line: BackdropBox, density: Float): Bitmap {
    val forest = BitmapFactory.decodeResource(resources, R.drawable.forest_background_v1,
        BitmapFactory.Options().apply { inScaled = false })
    val bitmap = createBitmap(width, height)
    val scale = max(width.toFloat() / forest.width, height.toFloat() / forest.height)
    val crop = Matrix().apply {
        setScale(scale, scale)
        postTranslate((width - forest.width * scale) / 2, (height - forest.height * scale) / 2)
    }
    Canvas(bitmap).drawBitmap(forest, crop, Paint(Paint.FILTER_BITMAP_FLAG))
    forest.recycle()
    val table = nightTable()
    // A line at a time, so that no second copy of the screen is held.
    val row = IntArray(width)
    for (y in 0 until height) {
        bitmap.getPixels(row, 0, width, 0, y, width, 1)
        for (x in 0 until width) {
            val pixel = row[x]
            val brightness = (299 * (pixel shr 16 and 0xFF) + 587 * (pixel shr 8 and 0xFF) +
                114 * (pixel and 0xFF) + 500) / 1000
            row[x] = table[brightness]
        }
        bitmap.setPixels(row, 0, width, 0, y, width, 1)
    }
    shade(bitmap, line, density, table.first())
    bitmap.prepareToDraw()
    return bitmap
}

/** Blends [dark] into [bitmap] within [box], fully inside it and less further out. */
private fun shade(bitmap: Bitmap, box: BackdropBox, density: Float, dark: Int) {
    val feather = SHADE_FEATHER * density
    val left = box.left * density
    val top = box.top * density
    val right = box.right * density
    val bottom = box.bottom * density
    val xs = max((left - feather).toInt(), 0) until min((right + feather).toInt() + 1, bitmap.width)
    val ys = max((top - feather).toInt(), 0) until min((bottom + feather).toInt() + 1, bitmap.height)
    if (xs.isEmpty()) return
    val row = IntArray(xs.last - xs.first + 1)
    for (y in ys) {
        bitmap.getPixels(row, 0, row.size, xs.first, y, row.size, 1)
        for (x in xs) {
            val away = hypot(maxOf(left - x, x - right, 0f), maxOf(top - y, y - bottom, 0f))
            val share = SHADE * (1 - away / feather)
            if (share <= 0) continue
            val pixel = row[x - xs.first]
            fun blend(shift: Int): Int {
                val from = pixel shr shift and 0xFF
                return (from + ((dark shr shift and 0xFF) - from) * share + .5f).toInt() shl shift
            }
            row[x - xs.first] = 0xFF000000.toInt() or blend(16) or blend(8) or blend(0)
        }
        bitmap.setPixels(row, 0, row.size, xs.first, y, row.size, 1)
    }
}

/** Draws [scene] in dp on a screen [wide] by [high]. */
private class BackdropPainter(private val canvas: Canvas, private val scene: BackdropScene,
    private val room: BackdropRoom, private val wide: Float, private val high: Float) {
    private val paths = HashMap<String, Path>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    /** The scale of what hangs from the top and stands at the sides. */
    private val top = minOf(wide / DESIGN_WIDTH, room.floor / DESIGN_HEIGHT, PILE_MAX)
    private val pile = fitPile(scene, room)
    private val apart = wide > DESIGN_WIDTH * pile.scale * WIDE

    fun paint() {
        sky()
        scene.hanging.forEach { put(it, across(it.x, top), it.y * top, top) }
        scene.band?.let { band ->
            layered(scene.bandAlpha) {
                // From the end of one drip to the start of the other.
                canvas.withTranslation(band.left * top) {
                    scale((wide - band.left * 2 * top) / (band.right - band.left), top)
                    translate(-band.left, 0f)
                    band.shapes.forEach { shape(it, band) }
                }
            }
        }
        // Beside the board's text, on a tablet, the ground stays plain.
        if (!room.rail) sides()
        scene.back?.let { ground(it) }
        pile.standing.forEach { stand(it) }
        ground(scene.front)
        pile.lying.forEach { stand(it) }
    }

    private fun across(x: Float, scale: Float) =
        if (x < DESIGN_WIDTH / 2) x * scale else wide - (DESIGN_WIDTH - x) * scale

    private fun stand(placed: Placed) = put(placed, across(placed.x, pile.scale),
        room.floor - (DESIGN_HEIGHT - placed.y) * pile.scale, pile.scale)

    private fun sky() {
        canvas.drawColor(scene.edge)
        paint.shader = RadialGradient(0f, 0f, 1f, scene.glow, scene.edge, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(wide * .62f, high * .62f)
                postTranslate(wide / 2, high * .42f)
            })
        }
        canvas.drawRect(0f, 0f, wide, high, paint)
        paint.shader = null
    }

    private fun sides() {
        scene.sky.forEach { put(it, it.x / DESIGN_WIDTH * wide, it.y * top, top) }
        if (room.boardTop < LEAST_HORIZON) return
        val horizon = room.boardTop + HORIZON_UNDER_BOARD
        scene.far.forEach { put(it, across(it.x, top), horizon + (it.y - DESIGN_HORIZON) * top, top) }
        val down = (high - horizon) / (DESIGN_HEIGHT - DESIGN_HORIZON)
        fill(scene.mid, samples(scene.mid).map { (x, y) ->
            x * wide / DESIGN_WIDTH to horizon + (y - DESIGN_HORIZON) * down
        })
    }

    /**
     * A ground of the bottom pile. On a wide screen its halves go to the corners with level ground between.
     * It dips under whatever must stay clear.
     */
    private fun ground(ground: Ground) {
        val scale = pile.scale
        val middle = DESIGN_WIDTH / 2
        val points = samples(ground)
        val placed = if (!apart) points.map { (x, y) -> x * wide / DESIGN_WIDTH to y }
            else points.filter { it.first <= middle }.map { (x, y) -> x * scale to y } +
                points.filter { it.first >= middle }.map { (x, y) -> wide - (DESIGN_WIDTH - x) * scale to y }
        // Points close enough together that the dips are smooth too, also on the level middle.
        val fine = ArrayList<Pair<Float, Float>>()
        for ((index, point) in placed.withIndex()) {
            if (index > 0) {
                val before = placed[index - 1]
                val steps = ((point.first - before.first) / SAMPLE).toInt()
                for (step in 1 until steps) {
                    val share = step / steps.toFloat()
                    fine += before.first + (point.first - before.first) * share to
                        before.second + (point.second - before.second) * share
                }
            }
            fine += point
        }
        fill(ground, fine.map { (x, y) -> x to room.floor - under((DESIGN_HEIGHT - y) * scale, x) })
    }

    /** [rise] above the floor at [x], or less near what must stay clear. */
    private fun under(rise: Float, x: Float): Float {
        var result = rise
        for (box in room.clear) {
            if (box.bottom > room.floor) continue
            val beside = maxOf(box.left - x, x - box.right, 0f)
            // A curve that leaves the line's edge level and comes to the slope.
            val limit = max(room.floor - box.bottom - CLEAR_MARGIN, 0f) +
                (hypot(beside, CLEAR_TURN) - CLEAR_TURN) * CLEAR_SLOPE
            // A soft minimum, never above the limit.
            val share = (.5f + .5f * (limit - result) / CLEAR_SOFTNESS).coerceIn(0f, 1f)
            result = limit + (result - limit) * share - CLEAR_SOFTNESS * share * (1 - share)
        }
        return result
    }

    /** The upper edge of [ground] in the design's units, from left to right. */
    private fun samples(ground: Ground): List<Pair<Float, Float>> {
        val measure = PathMeasure(path(ground.path), false)
        val at = FloatArray(2)
        val points = ArrayList<Pair<Float, Float>>()
        var along = 0f
        while (along < measure.length) {
            measure.getPosTan(along, at, null)
            points += at[0] to at[1]
            // The edge ends at the right side; the rest of the path only closes it.
            if (at[0] >= DESIGN_WIDTH - .5f) break
            along += SAMPLE
        }
        return points
    }

    private fun fill(ground: Ground, edge: List<Pair<Float, Float>>) {
        val shape = Path()
        shape.moveTo(0f, high)
        shape.lineTo(0f, edge.first().second)
        for ((x, y) in edge) shape.lineTo(x, y)
        shape.lineTo(wide, edge.last().second)
        shape.lineTo(wide, high)
        shape.close()
        paint.shader = LinearGradient(0f, edge.minOf { it.second }, 0f, high, ground.top, ground.bottom,
            Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        canvas.drawPath(shape, paint)
        paint.shader = null
    }

    /** [placed] with its origin at ([x], [y]), at [scale] of its size in the design. */
    private fun put(placed: Placed, x: Float, y: Float, scale: Float) {
        canvas.withTranslation(x, y) {
            rotate(placed.turn)
            scale(placed.scale * scale, placed.scale * scale)
            val piece = placed.piece
            layered(placed.alpha, RectF(piece.left - LAYER_MARGIN, piece.top - LAYER_MARGIN,
                piece.right + LAYER_MARGIN, piece.bottom + LAYER_MARGIN)) {
                piece.shapes.forEach { shape(it, piece) }
            }
        }
    }

    /** Draws [content] as one thing at [alpha], so that its parts do not show through one another. */
    private inline fun layered(alpha: Float, bounds: RectF? = null, content: () -> Unit) {
        if (alpha >= 1f) return content()
        val saved = canvas.saveLayerAlpha(bounds, (alpha * 255 + .5f).toInt())
        content()
        canvas.restoreToCount(saved)
    }

    private fun shape(shape: Shape, piece: Piece) {
        val path = path(shape.path)
        canvas.withSave {
            if (shape.turn != 0f) rotate(shape.turn, 0f, shape.pivot)
            paintShape(shape, piece, path)
        }
    }

    private fun Canvas.paintShape(shape: Shape, piece: Piece, path: Path) {
        if (shape.fill != null) {
            paint.style = Paint.Style.FILL
            paint.color = shape.fill
            if (shape.fillTo != null) {
                paint.shader = LinearGradient(0f, piece.top, 0f, piece.bottom, shape.fill, shape.fillTo,
                    Shader.TileMode.CLAMP)
            }
            drawPath(path, paint)
            paint.shader = null
        }
        if (shape.stroke != null) {
            paint.style = Paint.Style.STROKE
            paint.color = shape.stroke
            paint.strokeWidth = shape.width
            paint.strokeCap = if (shape.round) Paint.Cap.ROUND else Paint.Cap.BUTT
            paint.strokeJoin = if (shape.round) Paint.Join.ROUND else Paint.Join.MITER
            if (shape.dash > 0) paint.pathEffect = DashPathEffect(floatArrayOf(shape.dash, shape.gap), 0f)
            drawPath(path, paint)
            paint.pathEffect = null
        }
    }

    private fun path(data: String) = paths.getOrPut(data) {
        PathParser().parsePathString(data).toPath().asAndroidPath()
    }
}
