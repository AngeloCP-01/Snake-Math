package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GridPoint

internal object ClassicAppleSpawner {
    fun spawn(board: BoardSize, snake: List<GridPoint>, chooseIndex: (Int) -> Int): GridPoint? {
        val occupied = snake.toSet()
        val candidates = buildList {
            for (y in 0 until board.rows) for (x in 0 until board.columns) {
                val point = GridPoint(x, y)
                if (point !in occupied) add(point)
            }
        }
        if (candidates.isEmpty()) return null
        val index = chooseIndex(candidates.size)
        require(index in candidates.indices) { "Apple choice must be a valid candidate index" }
        return candidates[index]
    }
}
