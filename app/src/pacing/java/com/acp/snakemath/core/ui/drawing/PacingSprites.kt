package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.model.BoardSize
import kotlin.math.ceil

internal val LocalPacingTimeOverride = staticCompositionLocalOf<Long?> { null }

@Composable
internal fun rememberPacingSprites(scene: Char, board: BoardSize, session: Long, running: Boolean): PacingSprites? {
    if (scene != 'D' && scene != 'E') return null
    val fixed = LocalPacingTimeOverride.current
    val time = remember(session) { mutableLongStateOf(0L) }
    val clock = remember(session) { VisualClock() }
    LaunchedEffect(clock, running, fixed) {
        if (running && fixed == null) {
            try {
                while (true) withFrameNanos { time.longValue = clock.frame(it) }
            } finally {
                clock.pause()
            }
        }
    }
    return remember(scene, board, time, fixed) {
        PacingSprites(objectsFor(scene, board)) { fixed ?: time.longValue }
    }
}

internal class PacingSprites(private val objects: List<PacingObject>, private val time: () -> Long) {
    val count = objects.size
    val movingCount = objects.count { it.moving }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private var size = 0
    private lateinit var grass: Bitmap
    private lateinit var cricket: Bitmap
    private lateinit var shadow: Bitmap

    fun prepare(cellPx: Double) {
        val pixels = ceil(cellPx * .62).toInt().coerceAtLeast(1)
        if (pixels == size) return
        size = pixels
        grass = tile { drawGrass() }
        cricket = tile { drawCricket() }
        shadow = tile {
            paint.color = 0x66071611
            drawOval(.04f, .08f, .96f, .92f, paint)
        }
        paint.color = android.graphics.Color.WHITE
    }

    // Images have transparent margins. The board transform already uses cell coordinates.
    private fun tile(render: Canvas.() -> Unit): Bitmap {
        val bitmap = createBitmap(size, size)
        Canvas(bitmap).apply {
            scale(size.toFloat(), size.toFloat())
            render()
        }
        return bitmap
    }

    fun draw(canvas: Canvas): Long {
        val active = time()
        for (item in objects) {
            val wave = item.wave(active)
            val x = item.cell.x.toFloat()
            val y = item.cell.y.toFloat()
            rect.set(x + .19f, y + item.shadowTop, x + .81f, y + item.shadowTop + item.shadowHeight)
            canvas.drawBitmap(shadow, null, rect, paint)
            val top = y + item.top(wave)
            val left = x + item.left(0f)
            rect.set(left, top, left + item.width, top + item.height)
            if (item.kind == SpriteKind.SWAY) {
                // Anchor the roots while displacing the tips.
                canvas.withTranslation(0f, rect.bottom) {
                    skew((item.left(0f) - item.left(wave)) / item.height, 0f)
                    translate(0f, -rect.bottom)
                    drawBitmap(grass, null, rect, paint)
                }
            } else {
                canvas.drawBitmap(if (item.kind == SpriteKind.CRICKET) cricket else grass, null, rect, paint)
            }
        }
        return active
    }

    private fun Canvas.drawGrass() {
        val blades = Path()
        for (i in 0..4) {
            val base = .32f + i * .09f
            val tip = .035f + i * .23f
            val height = when (i) { 2 -> .05f; 0, 4 -> .48f; else -> .23f }
            blades.rewind()
            blades.moveTo(base - .08f, .94f)
            blades.quadTo(base - .065f, .58f, tip, height)
            blades.quadTo(base + .13f, .54f, base + .08f, .94f)
            blades.close()
            paint.color = if (i % 2 == 0) 0xff59b84a.toInt() else 0xffa6d44a.toInt()
            drawPath(blades, paint)
        }
    }

    private fun Canvas.drawCricket() {
        paint.color = 0xffe3bd59.toInt()
        paint.strokeWidth = .04f
        drawLine(.66f, .41f, .48f, .065f, paint)
        drawLine(.75f, .44f, .94f, .095f, paint)
        drawOval(.12f, .39f, .74f, .79f, paint)
        drawCircle(.73f, .47f, .19f, paint)
        paint.color = 0xff64402a.toInt()
        drawCircle(.79f, .42f, .061f, paint)
        drawOval(.17f, .44f, .58f, .64f, paint)
        paint.strokeWidth = .058f
        drawLine(.47f, .69f, .24f, .33f, paint)
        drawLine(.24f, .33f, .075f, .9f, paint)
        drawLine(.61f, .69f, .79f, .905f, paint)
    }
}
