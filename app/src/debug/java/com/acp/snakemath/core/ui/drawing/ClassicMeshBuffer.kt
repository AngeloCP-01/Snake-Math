package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Each chunk repeats its neighbor's boundary section and indexes only its own vertices. */
internal class ClassicMeshBuffer {
    private val storage = mutableListOf<ClassicMeshChunk>()
    private var active = 0
    val chunks: List<ClassicMeshChunk> get() = storage.subList(0, active)

    fun prepare(sections: List<BodySection>) {
        var start = 0
        active = 0
        while (start < sections.lastIndex) {
            val end = minOf(start + CHUNK_INTERVALS, sections.lastIndex)
            if (active == storage.size) storage.add(ClassicMeshChunk())
            storage[active++].prepare(sections, start, end)
            start = end
        }
        for (index in active until storage.size) storage[index].clear()
    }

    /**
     * Maximal runs of intervals whose quads meet [clip], as first and last section index. A run is cut only
     * at a section outside [clip], so the outlines of the runs wind like the whole outline inside it.
     */
    fun forEachVisibleRun(clip: BoardRect, action: (Int, Int) -> Unit) {
        var start = -1
        var offset = 0
        for (chunk in chunks) {
            for (interval in 0 until chunk.intervalCount) {
                if (chunk.intersects(interval, clip)) {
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

    private companion object {
        const val CHUNK_INTERVALS = 1024
    }
}

internal class ClassicMeshChunk {
    var vertices = FloatArray(0)
        private set
    var texture = FloatArray(0)
        private set
    var indices = ShortArray(0)
        private set
    var intervalCount = 0
        private set
    private var bounds = FloatArray(0)
    private var left = 0f
    private var top = 0f
    private var right = 0f
    private var bottom = 0f

    fun prepare(sections: List<BodySection>, start: Int, end: Int) {
        intervalCount = end - start
        if (indices.size < intervalCount * 6) reserve(intervalCount)
        for (i in 0..intervalCount) {
            val section = sections[start + i]
            val x = section.point.x.toFloat()
            val y = section.point.y.toFloat()
            val radius = section.radius.toFloat()
            val dx = section.normal.x.toFloat() * radius
            val dy = section.normal.y.toFloat() * radius
            val vertex = i * 4
            vertices[vertex] = x - dx
            vertices[vertex + 1] = y - dy
            vertices[vertex + 2] = x + dx
            vertices[vertex + 3] = y + dy
        }
        left = Float.POSITIVE_INFINITY
        top = Float.POSITIVE_INFINITY
        right = Float.NEGATIVE_INFINITY
        bottom = Float.NEGATIVE_INFINITY
        for (i in 0 until intervalCount) {
            val v = i * 4
            bounds[v] = minOf(vertices[v], vertices[v + 2], vertices[v + 4], vertices[v + 6])
            bounds[v + 1] = minOf(vertices[v + 1], vertices[v + 3], vertices[v + 5], vertices[v + 7])
            bounds[v + 2] = maxOf(vertices[v], vertices[v + 2], vertices[v + 4], vertices[v + 6])
            bounds[v + 3] = maxOf(vertices[v + 1], vertices[v + 3], vertices[v + 5], vertices[v + 7])
            left = minOf(left, bounds[v])
            top = minOf(top, bounds[v + 1])
            right = maxOf(right, bounds[v + 2])
            bottom = maxOf(bottom, bounds[v + 3])
        }
    }

    fun clear() { intervalCount = 0 }

    fun visibleRanges(clip: BoardRect): IntRange {
        if (intervalCount == 0 || right < clip.left || left > clip.right ||
            bottom < clip.top || top > clip.bottom
        ) return IntRange.EMPTY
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
        val capacity = maxOf(intervals, indices.size / 3)
        vertices = FloatArray((capacity + 1) * 4)
        texture = FloatArray(vertices.size)
        bounds = FloatArray(capacity * 4)
        // Match the reference bands' small overlap on the preceding color.
        val bias = .006f * Tokens.RIBBONS / 2
        for (section in 0..capacity) {
            val i = section * 4
            texture[i] = bias
            texture[i + 1] = .5f
            texture[i + 2] = Tokens.RIBBONS + bias
            texture[i + 3] = .5f
        }
        indices = ShortArray(capacity * 6)
        for (interval in 0 until capacity) {
            val i = interval * 6
            val v = interval * 2
            indices[i] = v.toShort()
            indices[i + 1] = (v + 1).toShort()
            indices[i + 2] = (v + 2).toShort()
            indices[i + 3] = (v + 2).toShort()
            indices[i + 4] = (v + 1).toShort()
            indices[i + 5] = (v + 3).toShort()
        }
    }
}

/** Board space, in a copy's own coordinates, that its outline or shadow can reach, plus two device pixels. */
internal fun outlineClip(translation: RoutePoint, board: BoardSize, cellPx: Double): BoardRect {
    val margin = 2.0 / cellPx
    return BoardRect(-translation.x - margin, -translation.y - margin - Tokens.SHADOW_OFFSET,
        board.columns - translation.x + margin, board.rows - translation.y + margin)
}
