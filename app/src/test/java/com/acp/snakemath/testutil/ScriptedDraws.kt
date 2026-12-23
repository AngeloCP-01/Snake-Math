package com.acp.snakemath.testutil

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** A chooser that returns its values in order. */
class ScriptedDraws(vararg values: Int) : (Int) -> Int {
    private val values = values.copyOf()
    private var used = 0

    override fun invoke(bound: Int): Int {
        assertTrue("Script ran out after $used draws", used < values.size)
        val value = values[used++]
        assertTrue("Draw $used is $value, outside bound $bound", value in 0 until bound)
        return value
    }

    fun assertSpent() = assertEquals("Unused draws", values.size, used)
}
