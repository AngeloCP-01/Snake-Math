package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.abs

/**
 * Each chunk repeats its neighbor's boundary section and indexes only its own vertices. A [soft] buffer
 * has a strip along each side of the body, from inside the edge to outside it, that fades the edge.
 */
internal class ClassicMeshBuffer(private val soft: Boolean = false) {
    private val storage = mutableListOf<ClassicMeshChunk>()
    private var active = 0
    val chunks: List<ClassicMeshChunk> get() = storage.subList(0, active)
    /** [chunks] without making a list, for the drawing loops. */
    val chunkCount get() = active
    fun chunk(index: Int) = storage[index]

    /** How many intervals begin before [distance] along the body. */
    fun intervalsBefore(distance: Float): Int {
        if (distance == Float.NEGATIVE_INFINITY) return 0
        if (distance == Float.POSITIVE_INFINITY) return Int.MAX_VALUE
        var count = 0
        for (index in 0 until chunkCount) {
            val chunk = chunk(index)
            for (interval in 0 until chunk.intervalCount) {
                if (chunk.begins(interval) >= distance) return count
                count++
            }
        }
        return count
    }

    /** [edge]: half the soft edge's width in cells, so half a pixel. Ignored unless soft. */
    fun prepare(sections: List<BodySection>, edge: Float = 0f) {
        var start = 0
        active = 0
        while (start < sections.lastIndex) {
            val end = minOf(start + CHUNK_INTERVALS, sections.lastIndex)
            if (active == storage.size) storage.add(ClassicMeshChunk(soft))
            storage[active++].prepare(sections, start, end, edge)
            start = end
        }
        for (index in active until storage.size) storage[index].clear()
    }

    /**
     * Maximal runs of intervals whose quads meet [clip], as first and last section index. A run is cut only
     * at a section outside [clip], so the outlines of the runs wind like the whole outline inside it.
     */
    inline fun forEachVisibleRun(clip: BoardRect, action: (Int, Int) -> Unit) {
        var start = -1
        var offset = 0
        for (index in 0 until chunkCount) {
            val chunk = chunk(index)
            // A chunk that cannot meet the clip has no interval that does.
            val near = chunk.meets(clip)
            for (interval in 0 until chunk.intervalCount) {
                if (near && chunk.intersects(interval, clip)) {
                    if (start < 0) start = offset + interval
                } else if (start >= 0) {
                    action(start, offset + interval)
                    start = -1
                }
            }
            offset += chunk.intervalCount
        }
        if (start >= 0) action(start, offset)
    }

    /** Splits a run from [forEachVisibleRun] at the chunk borders: chunk, first interval in it, interval count. */
    inline fun forEachPart(first: Int, last: Int, action: (ClassicMeshChunk, Int, Int) -> Unit) {
        var offset = 0
        for (index in 0 until chunkCount) {
            val chunk = chunk(index)
            val from = maxOf(first - offset, 0)
            val to = minOf(last - offset, chunk.intervalCount)
            if (from < to) action(chunk, from, to - from)
            offset += chunk.intervalCount
        }
    }

    private companion object {
        const val CHUNK_INTERVALS = 1024
    }
}

internal class ClassicMeshChunk(private val soft: Boolean = false) {
    /** Points across the body in each section: its two edges, or both sides of both soft strips. */
    val verticesPerSection = if (soft) 4 else 2
    var vertices = FloatArray(0)
        private set
    var texture = FloatArray(0)
        private set
    var indices = ShortArray(0)
        private set
    var intervalCount = 0
        private set
    private var bounds = FloatArray(0)
    private var distances = FloatArray(0)
    /** Where along the body an interval begins. */
    fun begins(interval: Int) = distances[interval]
    private var left = 0f
    private var top = 0f
    private var right = 0f
    private var bottom = 0f

    fun prepare(sections: List<BodySection>, start: Int, end: Int, edge: Float = 0f) {
        intervalCount = end - start
        if (indices.size < intervalCount * (verticesPerSection - 1) * 6) reserve(intervalCount)
        val stride = verticesPerSection * 2
        for (i in 0..intervalCount) {
            val section = sections[start + i]
            if (i < intervalCount) distances[i] = section.distance.toFloat()
            val x = section.point.x.toFloat()
            val y = section.point.y.toFloat()
            val radius = section.radius.toFloat()
            val vertex = i * stride
            if (soft) {
                val half = minOf(edge, radius)
                val nx = section.normal.x.toFloat()
                val ny = section.normal.y.toFloat()
                point(vertex, x, y, nx, ny, -(radius + half))
                point(vertex + 2, x, y, nx, ny, -(radius - half))
                point(vertex + 4, x, y, nx, ny, radius - half)
                point(vertex + 6, x, y, nx, ny, radius + half)
                // A strip reaches as far into the ribbons as its inner side is from the body's edge.
                val inside = Tokens.RIBBONS * if (radius > 0f) half / (2 * radius) else .5f
                texture[vertex + 2] = SOFT_TEXELS + BIAS + inside
                texture[vertex + 4] = SOFT_TEXELS + BIAS + Tokens.RIBBONS - inside
            } else {
                val dx = section.normal.x.toFloat() * radius
                val dy = section.normal.y.toFloat() * radius
                vertices[vertex] = x - dx
                vertices[vertex + 1] = y - dy
                vertices[vertex + 2] = x + dx
                vertices[vertex + 3] = y + dy
            }
        }
        left = Float.POSITIVE_INFINITY
        top = Float.POSITIVE_INFINITY
        right = Float.NEGATIVE_INFINITY
        bottom = Float.NEGATIVE_INFINITY
        for (i in 0 until intervalCount) {
            // The outer points of both sections. Pairs, because four arguments would make an array.
            val a = i * stride
            val b = a + stride - 2
            val c = a + stride
            val d = c + stride - 2
            val v = i * 4
            bounds[v] = minOf(minOf(vertices[a], vertices[b]), minOf(vertices[c], vertices[d]))
            bounds[v + 1] = minOf(minOf(vertices[a + 1], vertices[b + 1]), minOf(vertices[c + 1], vertices[d + 1]))
            bounds[v + 2] = maxOf(maxOf(vertices[a], vertices[b]), maxOf(vertices[c], vertices[d]))
            bounds[v + 3] = maxOf(maxOf(vertices[a + 1], vertices[b + 1]), maxOf(vertices[c + 1], vertices[d + 1]))
            left = minOf(left, bounds[v])
            top = minOf(top, bounds[v + 1])
            right = maxOf(right, bounds[v + 2])
            bottom = maxOf(bottom, bounds[v + 3])
        }
    }

    private fun point(at: Int, x: Float, y: Float, nx: Float, ny: Float, across: Float) {
        vertices[at] = x + nx * across
        vertices[at + 1] = y + ny * across
    }

    fun clear() { intervalCount = 0 }

    /** Whether any interval can meet [clip]. */
    fun meets(clip: BoardRect) = intervalCount > 0 && right >= clip.left && left <= clip.right &&
        bottom >= clip.top && top <= clip.bottom

    fun visibleRanges(clip: BoardRect): IntRange {
        if (!meets(clip)) return IntRange.EMPTY
        if (left >= clip.left && top >= clip.top && right <= clip.right && bottom <= clip.bottom) {
            return 0 until intervalCount
        }
        var first = 0
        var last = intervalCount - 1
        while (first <= last && !intersects(first, clip)) first++
        while (first < last && !intersects(last, clip)) last--
        return first..last
    }

    fun intersects(interval: Int, clip: BoardRect): Boolean {
        val i = interval * 4
        return bounds[i + 2] >= clip.left && bounds[i] <= clip.right &&
            bounds[i + 3] >= clip.top && bounds[i + 1] <= clip.bottom
    }

    private fun reserve(intervals: Int) {
        // Growing at least doubles what was there.
        val capacity = maxOf(intervals, indices.size / ((verticesPerSection - 1) * 6) * 2)
        val stride = verticesPerSection * 2
        vertices = FloatArray((capacity + 1) * stride)
        texture = FloatArray(vertices.size)
        bounds = FloatArray(capacity * 4)
        distances = FloatArray(capacity)
        for (section in 0..capacity) {
            val i = section * stride
            for (point in 0 until verticesPerSection) texture[i + point * 2 + 1] = .5f
            if (soft) {
                // The outer sides; the inner ones depend on the section's radius.
                texture[i] = 0f
                texture[i + 6] = (SOFT_TEXELS * 2 + Tokens.RIBBONS).toFloat()
            } else {
                texture[i] = BIAS
                texture[i + 2] = Tokens.RIBBONS + BIAS
            }
        }
        indices = ShortArray(capacity * (verticesPerSection - 1) * 6)
        var next = 0
        for (interval in 0 until capacity) for (quad in 0 until verticesPerSection - 1) {
            val a = interval * verticesPerSection + quad
            val c = a + verticesPerSection
            indices[next++] = a.toShort()
            indices[next++] = (a + 1).toShort()
            indices[next++] = c.toShort()
            indices[next++] = c.toShort()
            indices[next++] = (a + 1).toShort()
            indices[next++] = (c + 1).toShort()
        }
    }

    private companion object {
        /** Match the reference bands' small overlap on the preceding color. */
        const val BIAS = .006f * Tokens.RIBBONS / 2
    }
}

/**
 * Fills [out] with the sections that shape the body. Along a straight run of one width, one section per cell
 * draws the same strip as twenty-five. The cell limit keeps the visible runs of a wrapped copy short.
 */
internal fun List<BodySection>.withoutStraightRepeats(out: MutableList<BodySection>) {
    out.clear()
    for (index in indices) {
        val section = this[index]
        if (index > 0 && index < lastIndex) {
            val kept = out[out.lastIndex]
            val next = this[index + 1]
            if (next.distance - kept.distance <= 1.0 && section.continues(kept) && next.continues(kept)) continue
        }
        out.add(section)
    }
}

private fun BodySection.continues(other: BodySection) = abs(radius - other.radius) < 1e-9 &&
    abs(normal.x - other.normal.x) < 1e-9 && abs(normal.y - other.normal.y) < 1e-9

/** Board space, in a copy's own coordinates, that its outline or shadow can reach, plus two device pixels. */
internal fun outlineClip(translation: RoutePoint, board: BoardSize, cellPx: Double): BoardRect {
    val margin = 2.0 / cellPx
    return BoardRect(-translation.x - margin, -translation.y - margin - Tokens.SHADOW_OFFSET,
        board.columns - translation.x + margin, board.rows - translation.y + margin)
}
