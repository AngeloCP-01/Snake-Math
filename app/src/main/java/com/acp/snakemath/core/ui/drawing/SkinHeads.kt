package com.acp.snakemath.core.ui.drawing

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.annotation.WorkerThread
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalResources
import androidx.core.graphics.withTranslation
import com.acp.snakemath.R
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import com.acp.snakemath.core.ui.theme.SkinTokens
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The approved head picture in each skin's colours, with marks on its neck; no new art. The changes are the
 * shop design's `head()`, whose coordinates are those of the atlas at half size. Eyes, snout and tongue keep
 * their own colours. Each is made once and kept.
 */
internal object SkinHeads {
    private val heads = ConcurrentHashMap<SnakeSkin, Bitmap>()
    private var art: PreparedHead? = null

    fun cached(skin: SnakeSkin): Bitmap? = heads[skin]

    /** Takes a while the first time, so call it off the main thread. */
    @Synchronized
    @WorkerThread
    fun of(resources: Resources, skin: SnakeSkin): Bitmap = heads[skin] ?: run {
        val prepared = art ?: load(resources).also { art = it }
        val head = if (skin == SnakeSkin.LEAFY) prepared.bitmap else recolour(prepared, SkinLook.of(skin))
        head.also { heads[skin] = it }
    }

    private fun load(resources: Resources): PreparedHead {
        val source = BitmapFactory.decodeResource(resources, R.drawable.snake_path_parts_v1,
            BitmapFactory.Options().apply { inScaled = false })
        return prepareHead(source).also { source.recycle() }
    }

    private val eyes = arrayOf(floatArrayOf(194f, 131f), floatArrayOf(194f, 247f))
    private const val EYE_X = 35f
    private const val EYE_Y = 30f

    private fun recolour(art: PreparedHead, look: SkinLook): Bitmap {
        val head = art.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(head)
        canvas.translate(-art.left.toFloat(), -art.top.toFloat())
        canvas.scale(2f, 2f)
        val atop = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
        atop.color = SkinTokens.HEAD_SPOT_COVER
        cover(canvas, atop, 114f, 101f, 30f, 17f, 0f)
        cover(canvas, atop, 66f, 163f, 37f, 29f, -.7f)
        cover(canvas, atop, 107f, 226f, 31f, 24f, -.3f)
        turnGreen(head, art, look.ribbons[Tokens.RIBBONS / 2])
        // The marks on the neck go around the eyes.
        val around = Path()
        for (eye in eyes) around.addOval(eye[0] - EYE_X, eye[1] - EYE_Y, eye[0] + EYE_X, eye[1] + EYE_Y,
            Path.Direction.CW)
        canvas.clipOut(around)
        neck(canvas, atop, look.skin)
        return head
    }

    private fun cover(canvas: Canvas, paint: Paint, x: Float, y: Float, radiusX: Float, radiusY: Float, turn: Float) {
        canvas.withTranslation(x, y) {
            rotate(Math.toDegrees(turn.toDouble()).toFloat())
            drawOval(RectF(-radiusX, -radiusY, radiusX, radiusY), paint)
        }
    }

    /** Turns the picture's greens into [middle], keeping their light and shade. */
    private fun turnGreen(head: Bitmap, art: PreparedHead, middle: Int) {
        val width = head.width
        val pixels = IntArray(width * head.height)
        head.getPixels(pixels, 0, width, 0, 0, width, head.height)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            if (Color.alpha(pixel) == 0) continue
            val red = Color.red(pixel)
            val green = Color.green(pixel)
            val blue = Color.blue(pixel)
            val high = maxOf(red, green, blue)
            val low = minOf(red, green, blue)
            if (high == low) continue
            val span = (high - low).toFloat()
            val hue = 60 * if (high == red) ((green - blue) / span) % 6
                else if (high == green) (blue - red) / span + 2 else (red - green) / span + 4
            if (hue < 61 || hue > 150 || span / high < .3f) continue
            val x = (art.left + index % width) / 2f
            val y = (art.top + index / width) / 2f
            if (eyes.any { val dx = (x - it[0]) / EYE_X; val dy = (y - it[1]) / EYE_Y; dx * dx + dy * dy <= 1 }) continue
            val share = minOf(1f, (hue - 61) / 9)
            val light = high / 218f
            fun channel(own: Int, to: Int) = (own * (1 - share) + minOf(255f, to * light) * share).toInt()
            pixels[index] = Color.argb(Color.alpha(pixel), channel(red, Color.red(middle)),
                channel(green, Color.green(middle)), channel(blue, Color.blue(middle)))
        }
        head.setPixels(pixels, 0, width, 0, 0, width, head.height)
    }

    private fun neck(canvas: Canvas, paint: Paint, skin: SnakeSkin) {
        paint.strokeCap = Paint.Cap.ROUND
        fun line(color: Int, width: Float, x0: Float, y0: Float, x1: Float, y1: Float) {
            paint.style = Paint.Style.STROKE
            paint.color = color
            paint.strokeWidth = width
            canvas.drawLine(x0, y0, x1, y1, paint)
        }
        fun fill(color: Int, vararg points: Float) {
            paint.style = Paint.Style.FILL
            paint.color = color
            val path = Path()
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
            canvas.drawPath(path, paint)
        }
        when (skin) {
            SnakeSkin.LEAFY -> {}
            SnakeSkin.BERRY -> {
                fill(SkinTokens.BERRY_LIGHT, 60f, 189f, 100f, 150f, 140f, 189f, 100f, 228f)
                fill(SkinTokens.BERRY_DARK, 80f, 189f, 100f, 169f, 120f, 189f, 100f, 209f)
            }
            SnakeSkin.TIGER -> {
                for (x in floatArrayOf(62f, 100f, 138f)) {
                    line(SkinTokens.TIGER_STRIPE, 13f, x, 78f, x + 8, 128f)
                    line(SkinTokens.TIGER_STRIPE, 13f, x, 300f, x + 8, 250f)
                }
                line(SkinTokens.TIGER_STRIPE, 10f, 128f, 189f, 150f, 189f)
            }
            SnakeSkin.LOLLY -> for (x in floatArrayOf(30f, 80f, 130f)) {
                line(SkinTokens.LOLLY_STRIPE, 20f, x, 310f, x + 62, 68f)
            }
            SnakeSkin.CORAL -> {
                paint.strokeCap = Paint.Cap.BUTT
                line(SkinTokens.CORAL_GOLD, 58f, 104f, 70f, 104f, 310f)
                line(SkinTokens.CORAL_DARK, 32f, 104f, 70f, 104f, 310f)
            }
            SnakeSkin.GALAXY -> for ((x, y, size) in listOf(Triple(70f, 130f, 7f), Triple(110f, 180f, 11f),
                Triple(80f, 235f, 8f), Triple(140f, 115f, 6f), Triple(136f, 255f, 6f), Triple(50f, 180f, 5f))) {
                val star = FloatArray(16)
                for (i in 0 until 8) {
                    val turn = i * PI / 4
                    val reach = size * if (i % 2 == 0) 1f else .36f
                    star[i * 2] = x + (sin(turn) * reach).toFloat()
                    star[i * 2 + 1] = y - (cos(turn) * reach).toFloat()
                }
                fill(SkinTokens.HEAD_STAR, *star)
            }
        }
    }
}

/**
 * The head for [skin]. LEAFY's is ready at once. Another skin's is made off the main thread the first time,
 * and LEAFY's stands in until it is.
 */
@Composable
internal fun rememberSkinHead(skin: SnakeSkin): Bitmap {
    val leafy: ImageBitmap = rememberPreparedSnakeHead()
    if (skin == SnakeSkin.LEAFY) return leafy.asAndroidBitmap()
    val resources = LocalResources.current
    val head by produceState(SkinHeads.cached(skin), skin, resources) {
        value = SkinHeads.cached(skin) ?: withContext(Dispatchers.Default) { SkinHeads.of(resources, skin) }
    }
    // Straight from the cache where it is, so that a change of skin never shows the last one's head.
    return SkinHeads.cached(skin) ?: head ?: leafy.asAndroidBitmap()
}
