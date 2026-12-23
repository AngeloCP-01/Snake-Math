package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.*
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

    @Test fun straightRunsKeepOneSectionPerCellAndTheSameShape() {
        val board = BoardSize(12, 16)
        // Five cells right, then five down, over and over: straight runs and bends in both directions.
        val cells = (0 until 96).map { index ->
            val turns = index / 5
            val along = index % 5
            GridPoint((turns / 2 * 5 + if (turns % 2 == 0) along else 5) % board.columns,
                ((turns + 1) / 2 * 5 - if (turns % 2 == 0) 0 else 5 - along).mod(board.rows))
        }.distinct().take(24).asReversed()
        val heading = Direction.entries.single { board.neighbor(cells[1], it) == cells[0] }
        val pose = SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), heading,
            PlannedMove(heading, board.neighbor(cells.first(), heading), false, false), false)
        val sections = SnakeBodySections(pose)
        val frame = sections.at(buildSnakeGeometry(pose, .5f))
        for (all in listOf(frame.tail, frame.middle, frame.head)) {
            val kept = mutableListOf<BodySection>()
            all.withoutStraightRepeats(kept)
            assertEquals(all.first(), kept.first())
            assertEquals(all.last(), kept.last())
            for (section in all) {
                val after = kept.indexOfFirst { it.distance >= section.distance }
                if (kept[after] == section) continue
                val a = kept[after - 1]
                val b = kept[after]
                assertTrue(b.distance - a.distance <= 1.0 + 1e-9)
                val t = (section.distance - a.distance) / (b.distance - a.distance)
                assertEquals(a.radius + (b.radius - a.radius) * t, section.radius, 1e-6)
                for (side in listOf(-1, 1)) {
                    fun x(s: BodySection) = s.point.x + side * s.radius * s.normal.x
                    fun y(s: BodySection) = s.point.y + side * s.radius * s.normal.y
                    assertEquals(x(a) + (x(b) - x(a)) * t, x(section), 1e-5)
                    assertEquals(y(a) + (y(b) - y(a)) * t, y(section), 1e-5)
                }
            }
        }
        val kept = mutableListOf<BodySection>()
        frame.middle.withoutStraightRepeats(kept)
        assertTrue("${kept.size} of ${frame.middle.size}", kept.size < frame.middle.size / 2)
        // The list is reused from frame to frame.
        frame.tail.withoutStraightRepeats(kept)
        assertEquals(frame.tail.first(), kept.first())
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

    @Test fun wrappingCopiesSubmitOnlyTheVisibleBodyAndLoseNothing() {
        val board = BoardSize(12, 16)
        // Right eleven cells and down one, so 96 cells cross both side edges and the top/bottom edge.
        val cells = (0 until 96).map { index ->
            GridPoint(((board.columns - index / board.columns % board.columns) + index) % board.columns,
                (13 + index / board.columns) % board.rows)
        }.asReversed()
        val pose = SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.RIGHT,
            PlannedMove(Direction.RIGHT, board.neighbor(cells.first(), Direction.RIGHT), false, false), false)
        val sections = SnakeBodySections(pose).middle
        val buffer = ClassicMeshBuffer().apply { prepare(sections) }
        assertTrue("runs must join across chunks", buffer.chunks.size > 1)
        val bounds = BoardRect(sections.minOf { it.point.x }, sections.minOf { it.point.y },
            sections.maxOf { it.point.x }, sections.maxOf { it.point.y }).expanded(1.5)
        val copies = wrapTranslations(bounds, board)
        assertTrue("copies ${copies.size}", copies.size >= 16)
        val whole = contour(sections, 0, sections.lastIndex)
        var submitted = 0
        var inked = 0
        for (copy in copies) {
            val runs = mutableListOf<Pair<Int, Int>>()
            buffer.forEachVisibleRun(outlineClip(copy, board, 100.0)) { first, last -> runs.add(first to last) }
            submitted += runs.sumOf { it.second - it.first }
            val pieces = runs.map { contour(sections, it.first, it.second) }
            // Every board point, and the shadow's offset source, must keep the whole outline's winding.
            for (column in 0..24) for (row in 0..32) for (shadow in listOf(0.0, GameDrawingTokens.SHADOW_OFFSET)) {
                val x = (column * .5).coerceIn(.003, 11.997) - copy.x
                val y = (row * .5).coerceIn(.003, 15.997) - copy.y - shadow
                val expected = winding(whole, x, y)
                if (expected != 0) inked++
                assertEquals("copy $copy at $x,$y", expected, pieces.sumOf { winding(it, x, y) })
            }
        }
        assertTrue("the body was never sampled", inked > 100)
        assertTrue("${copies.size} copies submit $submitted of ${sections.lastIndex} intervals each",
            submitted < sections.lastIndex * 2)
    }

    /** The closed outline of sections first..last: one side forward, the other back, as drawn. */
    private fun contour(sections: List<BodySection>, first: Int, last: Int): List<RoutePoint> {
        fun side(index: Int, sign: Int) = sections[index].let {
            RoutePoint(it.point.x + it.normal.x * it.radius * sign, it.point.y + it.normal.y * it.radius * sign)
        }
        return (first..last).map { side(it, -1) } + (last downTo first).map { side(it, 1) }
    }

    private fun winding(contour: List<RoutePoint>, x: Double, y: Double): Int {
        var total = 0
        var a = contour.last()
        for (b in contour) {
            if ((a.y <= y) != (b.y <= y) && x < a.x + (b.x - a.x) * (y - a.y) / (b.y - a.y)) {
                total += if (b.y > a.y) 1 else -1
            }
            a = b
        }
        return total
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

    @Test fun softEdgeReachesHalfAPixelToEachSide() {
        val buffer = ClassicMeshBuffer(soft = true)
        buffer.prepare(listOf(section(0.0, 0.0), section(1.0, 0.0)), edge = .01f)
        val chunk = buffer.chunks.single()
        assertEquals(4, chunk.verticesPerSection)
        assertArrayEquals(floatArrayOf(0f, -.36f, 0f, -.34f, 0f, .34f, 0f, .36f), chunk.vertices.copyOf(8), 1e-6f)
        val inside = 28 * .01f / .7f
        assertArrayEquals(floatArrayOf(0f, .5f, 32.084f + inside, .5f, 32.084f + 28 - inside, .5f, 92f, .5f),
            chunk.texture.copyOf(8), 1e-3f)
    }

    @Test fun softEdgeClosesAtTheTailTip() {
        val buffer = ClassicMeshBuffer(soft = true)
        buffer.prepare(listOf(section(0.0, 0.0, radius = 0.0), section(1.0, 0.0, radius = .005)), edge = .01f)
        val chunk = buffer.chunks.single()
        for (point in 0..3) assertArrayEquals(floatArrayOf(0f, 0f), chunk.vertices.copyOfRange(point * 2, point * 2 + 2), 0f)
        assertArrayEquals(floatArrayOf(1f, -.01f, 1f, 0f, 1f, 0f, 1f, .01f), chunk.vertices.copyOfRange(8, 16), 1e-6f)
        assertTrue(chunk.vertices.all(Float::isFinite))
        assertTrue(chunk.texture.all(Float::isFinite))
    }

    @Test fun softQuadsUseTheirOwnFourPoints() {
        val buffer = ClassicMeshBuffer(soft = true)
        buffer.prepare(List(2600) { section(it * .04, 0.0) }, edge = .01f)
        assertArrayEquals(shortArrayOf(0, 1, 4, 4, 1, 5, 1, 2, 5, 5, 2, 6, 2, 3, 6, 6, 3, 7),
            buffer.chunks.first().indices.copyOf(18))
        for (chunk in buffer.chunks) {
            val used = chunk.indices.copyOf(chunk.intervalCount * 18)
            assertTrue(used.all { it >= 0 && it < (chunk.intervalCount + 1) * 4 })
            assertEquals((chunk.intervalCount + 1) * 4 - 1, used.maxOf { it.toInt() })
        }
    }

    @Test fun aRunSplitsAtChunkBordersWithoutLoss() {
        val sections = List(2600) { section(it * .04, 0.0) }
        for (soft in listOf(false, true)) {
            val buffer = ClassicMeshBuffer(soft).apply { prepare(sections, edge = .01f) }
            val offsets = buffer.chunks.runningFold(0) { offset, chunk -> offset + chunk.intervalCount }
            val intervals = mutableListOf<Int>()
            val used = mutableListOf<Int>()
            buffer.forEachPart(1000, 2100) { chunk, first, count ->
                val index = buffer.chunks.indexOfFirst { it === chunk }
                assertTrue(first >= 0 && count > 0 && first + count <= chunk.intervalCount)
                used.add(index)
                repeat(count) { intervals.add(offsets[index] + first + it) }
            }
            assertEquals("soft=$soft", (1000 until 2100).toList(), intervals)
            assertEquals("soft=$soft", listOf(0, 1, 2), used)
        }
    }

    private fun section(x: Double, y: Double, normal: RoutePoint = RoutePoint(0.0, 1.0), radius: Double = .35) =
        BodySection(RoutePoint(x, y), normal, radius, x)
}
