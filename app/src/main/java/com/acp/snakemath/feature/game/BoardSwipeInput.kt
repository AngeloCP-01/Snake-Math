package com.acp.snakemath.feature.game

import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import com.acp.snakemath.core.model.Direction

fun Modifier.boardSwipeInput(sessionId: Long, enabled: Boolean, thresholdDp: Dp,
    onTurn: (Direction) -> Unit): Modifier = composed {
    val latestTurn by rememberUpdatedState(onTurn)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { coordinates = it }.pointerInput(sessionId, enabled, thresholdDp) {
        if (!enabled) return@pointerInput
        val tracker = SwipeGestureTracker(thresholdDp.toPx())
        awaitEachGesture {
            val down = awaitFirstDown()
            val origin = coordinates?.takeIf { it.isAttached }?.localToRoot(down.position)
                ?: return@awaitEachGesture
            tracker.start(origin.x, origin.y)
            down.consume()
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val primary = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!primary.pressed || primary.isConsumed) break
                    // A resize/recenter changes local coordinates without moving the finger.
                    val position = coordinates?.takeIf { it.isAttached }?.localToRoot(primary.position) ?: break
                    tracker.move(position.x, position.y)?.let { latestTurn(it) }
                    primary.consume()
                }
            } finally { tracker.cancel() }
        }
    }
}
