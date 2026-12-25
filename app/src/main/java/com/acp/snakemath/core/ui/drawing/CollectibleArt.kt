package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import kotlin.math.ceil

/** Artwork is baked in cell coordinates. All frames reuse the same texture and destination. */
internal class CollectibleArt(halfWidth: Float, top: Float, bottom: Float, draw: (Canvas) -> Unit) {
    private val bounds = RectF(-halfWidth, top, halfWidth, bottom)
    private val bitmap = createBitmap(ceil(bounds.width() * 128).toInt(), ceil(bounds.height() * 128).toInt())
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width / bounds.width(), bitmap.height / bounds.height())
        canvas.translate(-bounds.left, -bounds.top)
        draw(canvas)
        bitmap.prepareToDraw()
    }

    fun draw(canvas: Canvas) = canvas.drawBitmap(bitmap, null, bounds, paint)
}

/** The approved cell drawings from food.js, painted once into their textures. */
internal class CollectiblePainter(private val canvas: Canvas) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun food(food: ClassicFood) {
        when (food) {
            ClassicFood.CARROT -> carrot()
            ClassicFood.CANDY -> candy()
            ClassicFood.DRAGON_FRUIT -> dragonFruit()
            else -> error("This food uses the existing fruit drawing")
        }
    }

    fun critter(critter: ClassicCritter) {
        if (critter == ClassicCritter.CRICKET) {
            cricket()
            return
        }
        canvas.save()
        canvas.scale(critter.scale, critter.scale)
        when (critter) {
            ClassicCritter.IGUANA -> iguana()
            ClassicCritter.FROG -> frog()
            ClassicCritter.FIREFLY -> firefly()
            ClassicCritter.ANT -> ant()
            ClassicCritter.SNAIL -> snail()
            ClassicCritter.CRICKET -> Unit
        }
        canvas.restore()
    }

    private fun carrot() {
        fill("M-.2-.14Q0-.3 .2-.14Q.24 0 .06 .4Q0 .48-.06 .4Q-.24 0-.2-.14Z", 0xF5862A)
        stroke("M-.17-.02H-.05M.15 .07H.04M-.11 .19H-.01", 0xC9610F, .03f)
        stroke("M-.09-.08Q-.1 .04-.05 .16", 0xFFB56B, .045f)
        stroke("M0-.2V-.44M-.02-.2Q-.1-.3-.17-.4M.02-.2Q.1-.3 .17-.4", 0x4FA83A, .075f)
        stroke("M0-.22V-.4", 0x7ACB55, .03f)
    }

    private fun candy() {
        canvas.save()
        canvas.rotate(-18f)
        val wrapper = "M-.19 .04L-.47-.14Q-.4 .04-.47 .22ZM.19 .04L.47-.14Q.4 .04 .47 .22Z"
        fill(wrapper, 0x27B4DE)
        stroke(wrapper, 0x27B4DE, .05f)
        oval(0f, .04f, .25f, .25f, 0x3CC8EE)
        stroke("M-.12-.16Q-.02 .04-.12 .24M.03-.2Q.12 .04 .03 .28", 0xFFFFFF, .065f)
        stroke("M-.17-.06Q-.13-.14-.05-.16", 0xE9FBFF, .045f)
        canvas.restore()
    }

    private fun dragonFruit() {
        val angles = intArrayOf(-150, -118, -90, -62, -30, 8, 172, 40, 140)
        val tips = floatArrayOf(.36f, .38f, .4f, .38f, .36f, .35f, .35f, .34f, .34f)
        canvas.withTranslation(0f, .06f) {
            for (i in angles.indices) {
                save()
                rotate(angles[i].toFloat())
                val r = tips[i]
                fill("M${r - .12f} -.1L${r + .08f} 0L${r - .12f} .1Z", 0xE83E8C)
                val leaf = "M$r -.035L${r + .1f} 0L$r .035Z"
                fill(leaf, 0x8ED03C)
                stroke(leaf, 0x8ED03C, .02f)
                restore()
            }
        }
        oval(0f, .07f, .31f, .35f, 0xE83E8C)
        oval(0f, .08f, .235f, .275f, 0xFFFDF7)
        val seeds = floatArrayOf(-.1f, -.02f, .02f, -.1f, .12f, .02f, -.04f, .08f, .08f, .14f, -.13f, .14f,
            0f, .22f, -.02f, 0f, .15f, .12f, -.08f, -.12f, .09f, -.05f)
        for (i in seeds.indices step 2) oval(seeds[i], seeds[i + 1] + .03f, .018f, .022f, 0x26262B)
        stroke("M-.24-.08Q-.19-.2-.09-.24", 0xFF9CC8, .035f)
    }

    private fun cricket() {
        canvas.withTranslation(-.31f * ClassicCritter.CRICKET.scale, -.145f * ClassicCritter.CRICKET.scale) {
            scale(CRICKET_WIDTH_SCALE, CRICKET_HEIGHT_SCALE)
            stroke("M.66 .41L.48 .065M.75 .44L.94 .095", 0xE3BD59, .04f, rounded = false)
            oval(.43f, .59f, .31f, .20f, 0xE3BD59)
            oval(.73f, .47f, .19f, .19f, 0xE3BD59)
            oval(.79f, .42f, .061f, .061f, 0x64402A)
            oval(.375f, .54f, .205f, .10f, 0x64402A)
            stroke("M.47 .69L.24 .33L.075 .9M.61 .69L.79 .905", 0x64402A, .058f, rounded = false)
        }
    }

    private fun iguana() {
        stroke("M-.1 .02C-.26 .06-.4 .12-.44 0C-.47-.1-.37-.16-.33-.09", 0x5DA636, .075f)
        fill("M-.2 .03L-.3 .07L-.18 .15Z", 0x5DA636)
        stroke("M-.08 .14L-.17 .22L-.12 .31H-.04M.15 .14L.11 .23L.17 .31H.25", 0x4B8C2B, .07f)
        val spines = "M-.17-.06L-.14-.17L-.08-.09L-.04-.21L.02-.1L.07-.22L.12-.12L.18-.25L.22-.14Z"
        fill(spines, 0xF7C62B)
        stroke(spines, 0xF7C62B, .02f)
        fill("M-.24 .07C-.2-.1 0-.12 .12-.1C.18-.2 .28-.24 .36-.2C.46-.16 .5-.08 .45-.03" +
            "C.4 .02 .32 .01 .28 .05C.24 .18 .08 .2-.06 .19C-.18 .18-.24 .14-.24 .07Z", 0x74C247)
        oval(.02f, .13f, .17f, .05f, 0xB5E37F)
        fill("M.27 .02Q.36 .02 .38 0Q.36 .13 .28 .12Z", 0xF08A3C)
        oval(-.1f, .02f, .035f, .028f, 0x4B8C2B)
        oval(.02f, -.01f, .04f, .03f, 0x4B8C2B)
        oval(.13f, .03f, .032f, .026f, 0x4B8C2B)
        stroke("M.38-.05Q.43-.05 .46-.08", 0x3D7523, .02f)
        eye(.34f, -.12f, .052f)
    }

    private fun frog() {
        stroke("M-.3 .3H-.08", 0x3F9A34, .075f)
        fill("M-.31 .22C-.34-.02-.1-.16 .08-.2C.26-.24 .42-.14 .41-.01C.4 .12 .24 .14 .2 .25" +
            "C.1 .31-.2 .31-.31 .22Z", 0x5CC24A)
        fill("M.41-.02C.38 .12 .24 .14 .2 .25C.12 .29 .02 .29-.04 .28C.1 .2 .08 .06 .22 .03" +
            "C.32 .02 .38 .01 .41-.02Z", 0xDDF3AE)
        oval(-.17f, .17f, .17f, .12f, 0x4AAE3B, -18f)
        stroke("M.12 .14L.14 .3H.25", 0x4AAE3B, .07f)
        oval(.14f, -.2f, .105f, .1f, 0x5CC24A)
        oval(.31f, -.19f, .07f, .075f, 0x5CC24A)
        eye(.15f, -.22f, .072f)
        eye(.32f, -.21f, .05f)
        stroke("M.2 .0Q.32 .04 .4-.04", 0x2F7A27, .025f)
        oval(.21f, -.05f, .035f, .025f, 0xFF9C9C)
        oval(-.08f, -.04f, .045f, .03f, 0x3F9A34, -25f)
        oval(-.2f, .02f, .032f, .025f, 0x3F9A34, -35f)
    }

    private fun firefly() {
        paint.shader = RadialGradient(-.17f, .08f, .42f,
            intArrayOf(0xF2FFF08A.toInt(), 0x66FFE45C, 0x00FFE45C),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(-.17f, .08f, .42f, paint)
        paint.shader = null
        stroke("M.02 .1L-.02 .22M.1 .1L.1 .22M.17 .08L.21 .19", 0xF2A36B, .03f)
        oval(-.16f, .08f, .19f, .125f, 0xFFE94F, -8f)
        stroke("M-.2-.02Q-.24 .08-.19 .19M-.1-.03Q-.13 .07-.09 .18", 0xF0B928, .028f)
        oval(-.2f, .03f, .06f, .03f, 0xFFFBD0, -10f)
        oval(.07f, .03f, .12f, .1f, 0xC24F3C)
        oval(-.07f, -.19f, .09f, .2f, 0xCCCFEBFF.toInt(), -38f)
        oval(.08f, -.21f, .085f, .19f, 0xDDE9F7FF.toInt(), -8f)
        oval(.24f, 0f, .115f, .105f, 0xE8694A)
        stroke("M.27-.09Q.3-.2 .37-.23M.32-.06Q.39-.14 .46-.13", 0xF2A36B, .028f)
        eye(.27f, -.01f, .055f)
    }

    private fun ant() {
        stroke("M-.02 .1L-.12 .18L-.15 .31M.02 .11L.02 .31M.06 .1L.15 .18L.19 .31", 0xFF9A76, .045f)
        oval(-.24f, .03f, .19f, .15f, 0xE8402F, -10f)
        stroke("M-.24-.11Q-.18 .03-.24 .17M-.33-.08Q-.29 .04-.33 .14", 0xB52A1E, .028f)
        oval(-.27f, -.05f, .06f, .03f, 0xFF9A85, -20f)
        oval(.01f, .07f, .1f, .08f, 0xD93A2A)
        oval(.2f, -.02f, .15f, .135f, 0xF04D3A)
        stroke("M.22-.14Q.22-.26 .31-.3M.29-.11Q.35-.2 .43-.2", 0xFF9A76, .035f)
        oval(.31f, -.3f, .028f, .028f, 0xFF9A76)
        oval(.43f, -.2f, .028f, .028f, 0xFF9A76)
        eye(.24f, -.04f, .058f)
        stroke("M.24 .06Q.29 .08 .33 .04", 0x8F1D13, .022f)
    }

    private fun snail() {
        fill("M-.4 .3C-.3 .18-.1 .2 .1 .2C.2 .2 .2 .05 .24-.04C.28-.12 .42-.1 .42 .02" +
            "C.42 .16 .38 .3 .22 .31Q-.1 .33-.4 .3Z", 0xF3DDA6)
        stroke("M.3-.06L.27-.2M.38-.05L.42-.18", 0xF3DDA6, .035f)
        oval(.27f, -.21f, .032f, .032f, 0x4A3420)
        oval(.42f, -.19f, .032f, .032f, 0x4A3420)
        oval(-.08f, -.02f, .27f, .26f, 0xE8743B)
        stroke("M-.08 .0A.07 .07 0 1 1-.02-.07A.14 .14 0 1 1-.2 .03A.18 .18 0 0 0 .1 .08",
            0xA94518, .045f)
        stroke("M-.27-.12Q-.22-.21-.12-.23", 0xFFC29B, .035f)
        stroke("M.32 .08Q.36 .1 .39 .07", 0xA97B45, .02f)
    }

    private fun eye(x: Float, y: Float, r: Float) {
        oval(x, y, r, r, 0xFFFFFF)
        oval(x + r * .25f, y, r * .6f, r * .6f, 0x1B1B1B)
        oval(x + r * .45f, y - r * .3f, r * .2f, r * .2f, 0xFFFFFF)
    }

    private fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int, rotation: Float = 0f) {
        paint.color = if (color ushr 24 == 0) color or OPAQUE else color
        canvas.save()
        if (rotation != 0f) canvas.rotate(rotation, x, y)
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, paint)
        canvas.restore()
    }

    private fun fill(data: String, color: Int) {
        paint.color = color or OPAQUE
        canvas.drawPath(PathParser().parsePathString(data).toPath().asAndroidPath(), paint)
    }

    private fun stroke(data: String, color: Int, width: Float, rounded: Boolean = true) {
        paint.color = color or OPAQUE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeCap = if (rounded) Paint.Cap.ROUND else Paint.Cap.BUTT
        paint.strokeJoin = if (rounded) Paint.Join.ROUND else Paint.Join.MITER
        canvas.drawPath(PathParser().parsePathString(data).toPath().asAndroidPath(), paint)
        paint.style = Paint.Style.FILL
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
    }
}
