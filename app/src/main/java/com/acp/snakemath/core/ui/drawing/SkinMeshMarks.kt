package com.acp.snakemath.core.ui.drawing

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader

/** A mark's two triangles, split on the diagonal drawBitmapMesh uses. */
private val MARK_CORNERS = intArrayOf(0, 2, 3, 3, 1, 0)

/**
 * A patterned skin's marks as textured triangles: each copy draws its visible marks in as few calls as it
 * has visible stretches, with no path or clip of its own (DD-054). Needs a canvas that takes drawVertices.
 */
internal class SkinMeshMarks(private val look: SkinLook) {
    private val marks = SkinMarks(look)
    private var texture = FloatArray(0)
    private var indices = ShortArray(0)
    private var atlas: SkinAtlas? = null
    private var atlasCellPx = 0.0
    /** Marks only show where there is body. */
    private val atopPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    /** For a caller that has already clipped to the body. */
    private val clippedPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    val count get() = marks.count

    fun prepare(geometry: SnakeGeometry, cellPx: Double, swell: Swell?) {
        var art = atlas
        if (art == null || cellPx != atlasCellPx) {
            art = SkinAtlas.of(look, cellPx)
            atlas = art
            atlasCellPx = cellPx
            val shader = BitmapShader(art.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            atopPaint.shader = shader
            clippedPaint.shader = shader
        }
        marks.prepare(geometry, art.boxes, swell)
        reserve(marks.count)
        for (mark in 0 until marks.count) {
            val sprite = marks.sprites[mark]
            val picture = art.sprites[sprite]
            var at = mark * MARK_POINTS * 2
            for (row in 0..1) for (column in 0..1) {
                texture[at++] = art.starts[sprite] + column * picture.width.toFloat()
                texture[at++] = (row * picture.height).toFloat()
            }
        }
    }

    /**
     * Draws the marks centred in [from] until [until] along the body that reach [clip]; [atop] unless the
     * canvas is already clipped to the body. Returns how many.
     */
    fun draw(canvas: Canvas, clip: BoardRect?, atop: Boolean, from: Float = Float.NEGATIVE_INFINITY,
        until: Float = Float.POSITIVE_INFINITY): Int {
        val paint = if (atop) atopPaint else clippedPaint
        var drawn = 0
        var start = -1
        for (mark in 0..marks.count) {
            val shows = mark < marks.count && marks.distances[mark] >= from && marks.distances[mark] < until &&
                (clip == null || meets(mark, clip))
            if (shows) {
                if (start < 0) start = mark
            } else if (start >= 0) {
                val run = mark - start
                canvas.drawVertices(Canvas.VertexMode.TRIANGLES, run * MARK_POINTS * 2, marks.points,
                    start * MARK_POINTS * 2, texture, start * MARK_POINTS * 2, null, 0, indices, 0,
                    run * MARK_CORNERS.size, paint)
                drawn += run
                start = -1
            }
        }
        return drawn
    }

    private fun meets(mark: Int, clip: BoardRect): Boolean {
        val b = mark * 4
        return marks.bounds[b + 2] >= clip.left && marks.bounds[b] <= clip.right &&
            marks.bounds[b + 3] >= clip.top && marks.bounds[b + 1] <= clip.bottom
    }

    private fun reserve(needed: Int) {
        if (needed * MARK_CORNERS.size <= indices.size) return
        val capacity = maxOf(needed, indices.size / MARK_CORNERS.size * 2)
        texture = FloatArray(capacity * MARK_POINTS * 2)
        indices = ShortArray(capacity * MARK_CORNERS.size)
        var next = 0
        for (mark in 0 until capacity) for (corner in MARK_CORNERS) {
            indices[next++] = (mark * MARK_POINTS + corner).toShort()
        }
    }
}
