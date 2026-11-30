package com.acp.snakemath.feature.game

import com.acp.snakemath.core.model.Direction
import org.junit.Assert.*
import org.junit.Test

class SwipeGestureTrackerTest {
    @Test fun continuousPathRebasesAtEveryThreshold() {
        val tracker = SwipeGestureTracker(16f)
        tracker.start(0f, 0f)
        assertNull(tracker.move(15f, 0f))
        assertEquals(Direction.RIGHT, tracker.move(16f, 0f))
        assertNull(tracker.move(16f, 0f))
        assertEquals(Direction.UP, tracker.move(16f, -16f))
        assertEquals(Direction.LEFT, tracker.move(0f, -16f))
    }
    @Test fun tiesAreVerticalAndEachEventEmitsOnce() {
        val tracker = SwipeGestureTracker(16f); tracker.start(0f, 0f)
        assertEquals(Direction.DOWN, tracker.move(16f, 16f))
        assertEquals(Direction.UP, tracker.move(16f, -160f))
        assertNull(tracker.move(16f, -160f))
    }
    @Test fun cancelledContactCannotSteerUntilFreshDown() {
        val tracker = SwipeGestureTracker(16f)
        assertNull(tracker.move(100f, 100f))
        tracker.start(0f, 0f); tracker.cancel()
        assertNull(tracker.move(100f, 100f))
        tracker.start(10f, 10f)
        assertEquals(Direction.LEFT, tracker.move(-6f, 10f))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsZeroThreshold() { SwipeGestureTracker(0f) }
    @Test(expected = IllegalArgumentException::class) fun rejectsNegativeThreshold() { SwipeGestureTracker(-1f) }
}
