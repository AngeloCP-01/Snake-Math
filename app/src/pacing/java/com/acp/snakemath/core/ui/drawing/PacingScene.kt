package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GridPoint
import kotlin.math.PI
import kotlin.math.sin

internal enum class SpriteKind { STATIC, SWAY, CRICKET }

internal data class PacingObject(val cell: GridPoint, val kind: SpriteKind, val phase: Int) {
    val moving = kind != SpriteKind.STATIC
    val periodNs = if (kind == SpriteKind.CRICKET) 920_000_000L else 1_680_000_000L
    val width = .62f
    val height = if (kind == SpriteKind.CRICKET) .42f else .56f
    val shadowTop = .746f
    val shadowHeight = .104f

    fun wave(time: Long) = if (moving) {
        sin(2 * PI * ((time % periodNs).toDouble() / periodNs + phase / 360.0)).toFloat()
    } else 0f
    fun left(wave: Float) = .19f + if (kind == SpriteKind.SWAY) .09f * wave else 0f
    fun top(wave: Float) = if (kind == SpriteKind.CRICKET) .355f - .29f * (1f + wave) / 2f else .24f
}

internal fun objectsFor(scene: Char, board: BoardSize): List<PacingObject> {
    val count = when (scene) {
        'A', 'B', 'C' -> return emptyList()
        'D' -> 14
        'E' -> 28
        else -> error("Unknown pacing scene")
    }
    val columns = board.columns
    require(board.rows == 16 && columns in listOf(12, 20))
    // The wrap_xy course fills an 8 x 12 rectangle at (columns - 4, 10).
    // Expand its two axes and the apple by one cell before wrapping.
    val free = buildList {
        for (y in 0 until 16) for (x in 0 until columns) {
            if ((x + 5) % columns < 10 && (y + 7) % 16 < 14) continue
            if (x in columns - 7..columns - 5 && y in 7..9) continue
            add(GridPoint(x, y))
        }
    }
    // A fixed permutation spreads both loads across the free cells on either profile.
    return free.sortedBy { ((it.y * columns + it.x) * 73 + 19) % (columns * 16) }
        .take(count).mapIndexed { index, cell ->
            val kind = when (index % 14) {
                in 0..7 -> SpriteKind.STATIC
                in 8..11 -> SpriteKind.SWAY
                else -> SpriteKind.CRICKET
            }
            PacingObject(cell, kind, (index * 137) % 360)
        }
}

internal class VisualClock {
    private var previous: Long? = null
    private var active = 0L

    fun frame(now: Long): Long {
        previous?.let { active += now - it }
        previous = now
        return active
    }

    fun pause() { previous = null }
}
