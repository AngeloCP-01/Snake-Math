package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import org.junit.Assert.*
import org.junit.Test

class ClassicMeshBufferTest {
    @Test fun formsOrderedQuadsAndCollapsesTheTaper() {
        val buffer = ClassicMeshBuffer()
        buffer.prepare(listOf(section(0.0, 0.0, radius = 0.0), section(1.0, 0.0)))
        val chunk = buffer.chunks.single()
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 0f, 1f, -.35f, 1f, .35f),
            chunk.vertices.copyOf(8), 1e-6f)
        assertTrue(chunk.texture[0] < chunk.texture[2])
        assertEquals(GameDrawingTokens.RIBBONS.toFloat(), chunk.texture[2] - chunk.texture[0], 1e-5f)
        assertArrayEquals(shortArrayOf(0, 1, 2, 2, 1, 3), chunk.indices.copyOf(6))
        buffer.prepare(emptyList())
        assertTrue(chunk.visibleRanges(BoardRect(-1.0, -1.0, 2.0, 2.0)).isEmpty())
        buffer.prepare(listOf(section(0.0, 0.0)))
        assertTrue(chunk.visibleRanges(BoardRect(-1.0, -1.0, 2.0, 2.0)).isEmpty())
    }

    @Test fun boundsRetainEveryCrossingIncludingGrazingCorners() {
        val sections = listOf(section(-1.0, -.35), section(0.0, -.35),
            section(.1, .1, RoutePoint(-1.0, 0.0)), section(1.0, 2.0), section(3.0, 2.0))
        val chunk = ClassicMeshBuffer().apply { prepare(sections) }.chunks.single()
        for (clips in listOf(
            listOf(BoardRect(0.0, 0.0, 4.0, 4.0)),
            listOf(BoardRect(0.0, 0.0, 4.0, 4.0), BoardRect(-4.0, 0.0, 0.0, 4.0)),
            listOf(BoardRect(0.0, 0.0, 4.0, 4.0), BoardRect(-4.0, 0.0, 0.0, 4.0),
                BoardRect(0.0, -4.0, 4.0, 0.0), BoardRect(-4.0, -4.0, 0.0, 0.0)),
        )) for (clip in clips) {
            val expected = (0 until sections.lastIndex).filter { interval ->
                val four = (0..3).map { index ->
                    val section = sections[interval + index / 2]
                    val radius = if (index % 2 == 0) -section.radius else section.radius
                    RoutePoint(section.point.x + section.normal.x * radius, section.point.y + section.normal.y * radius)
                }
                four.maxOf { it.x } >= clip.left && four.minOf { it.x } <= clip.right &&
                    four.maxOf { it.y } >= clip.top && four.minOf { it.y } <= clip.bottom
            }
            val visible = chunk.visibleRanges(clip)
            assertTrue(expected.all { it in visible })
            if (expected.isEmpty()) assertTrue(visible.isEmpty())
        }
        assertTrue(chunk.vertices.all(Float::isFinite))
    }

    @Test fun longSpanSharesBoundaryAndRetainsWarmCapacity() {
        val sections = List(2600) { section(it * .04, 0.0) }
        val buffer = ClassicMeshBuffer()
        buffer.prepare(sections)
        assertTrue(buffer.chunks.size > 1)
        val arrays = buffer.chunks.map { it.vertices }
        for ((left, right) in buffer.chunks.zipWithNext()) {
            val boundary = left.intervalCount * 4
            assertArrayEquals(left.vertices.copyOfRange(boundary, boundary + 4), right.vertices.copyOf(4), 0f)
            assertTrue(left.indices.all { it >= 0 && it < (left.intervalCount + 1) * 2 })
        }
        buffer.prepare(sections.take(8))
        buffer.prepare(sections)
        buffer.chunks.forEachIndexed { index, chunk -> assertSame(arrays[index], chunk.vertices) }
    }

    private fun section(x: Double, y: Double, normal: RoutePoint = RoutePoint(0.0, 1.0), radius: Double = .35) =
        BodySection(RoutePoint(x, y), normal, radius, x)
}
