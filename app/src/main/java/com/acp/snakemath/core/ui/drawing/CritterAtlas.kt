package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.core.graphics.createBitmap
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One row of poses with a transparent border around each source rectangle. */
internal class CritterAtlas(private val critter: ClassicCritter) {
    private val box = critter.motion.box
    private val bounds = RectF(box.left, box.top, box.right, box.bottom)
    private val width = ceil(bounds.width() * PIXELS_PER_CELL).toInt()
    private val height = ceil(bounds.height() * PIXELS_PER_CELL).toInt()
    private val stride = width + 2
    private val sources = Array(critter.motion.poseCount) { index ->
        val left = index * stride + 1
        Rect(left, 1, left + width, height + 1)
    }
    private val bitmap = createBitmap(stride * sources.size, height + 2)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        val canvas = Canvas(bitmap)
        val painter = CollectiblePainter(canvas)
        for (index in sources.indices) {
            val source = sources[index]
            canvas.save()
            canvas.translate(source.left.toFloat(), source.top.toFloat())
            canvas.scale(width / bounds.width(), height / bounds.height())
            canvas.translate(-bounds.left, -bounds.top)
            painter.critter(critter, index)
            canvas.restore()
        }
        bitmap.prepareToDraw()
    }

    fun draw(canvas: Canvas, pose: Int) = canvas.drawBitmap(bitmap, sources[pose], bounds, paint)

    companion object {
        // Twelve columns on a 1440 px phone fit at most 120 px per cell.
        private const val PIXELS_PER_CELL = 120

        @Volatile private var recent: CritterAtlas? = null
        fun cached(critter: ClassicCritter) = recent?.takeIf { it.critter == critter }

        @Synchronized
        fun prepare(critter: ClassicCritter): CritterAtlas =
            cached(critter) ?: CritterAtlas(critter).also { recent = it }
    }
}

@Composable
internal fun rememberCritterAtlas(critter: ClassicCritter): CritterAtlas? = key(critter) {
    val atlas by produceState(CritterAtlas.cached(critter)) {
        if (value == null) value = withContext(Dispatchers.Default) { CritterAtlas.prepare(critter) }
    }
    atlas
}
