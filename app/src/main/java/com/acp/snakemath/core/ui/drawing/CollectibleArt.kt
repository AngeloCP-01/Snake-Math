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
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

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

    fun critter(critter: ClassicCritter, pose: Int) {
        if (critter == ClassicCritter.CRICKET) {
            cricket(pose)
            return
        }
        canvas.save()
        canvas.scale(critter.scale, critter.scale)
        when (critter) {
            ClassicCritter.IGUANA -> iguana(pose)
            ClassicCritter.FROG -> frog(pose)
            ClassicCritter.FIREFLY -> firefly(pose)
            ClassicCritter.ANT -> ant(pose)
            ClassicCritter.SNAIL -> snail(pose)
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

    private fun cricket(pose: Int) {
        canvas.withTranslation(-.31f * ClassicCritter.CRICKET.scale, -.145f * ClassicCritter.CRICKET.scale) {
            scale(CRICKET_WIDTH_SCALE, CRICKET_HEIGHT_SCALE)
            val feel = CRICKET_FEEL[pose]
            if (pose == 0) stroke("M.66 .41L.48 .065M.75 .44L.94 .095", 0xE3BD59, .04f, rounded = false)
            else stroke("M.66 .41Q.55 .21 ${.48f + feel} ${.065f - feel * .35f}" +
                "M.75 .44Q.84 .24 ${.94f + feel} ${.095f + feel * .35f}", 0xE3BD59, .04f)
            oval(.43f, .59f, .31f, .20f, 0xE3BD59)
            oval(.73f, .47f, .19f, .19f, 0xE3BD59)
            oval(.79f, .42f, .061f, .061f, 0x64402A)
            oval(.375f, .54f, .205f, .10f, 0x64402A)
            val leg = CRICKET_LEGS.getOrElse(pose) { CRICKET_LEGS[0] }
            stroke("M.47 .69L${leg[0]} ${leg[1]}L${leg[2]} ${leg[3]} M.61 .69L${leg[4]} ${leg[5]}",
                0x64402A, .058f, rounded = pose != 0)
        }
    }

    private fun iguana(pose: Int) {
        val beat = if (pose < 8) sin(pose / 8.0 * 2 * PI).toFloat() else 0f
        val sway = .012f * beat
        canvas.save()
        canvas.rotate(IGUANA_TAIL[pose], -.20f, .08f)
        stroke("M-.1 .02C-.26 .06-.4 .12-.44 0C-.47-.1-.37-.16-.33-.09", 0x5DA636, .075f)
        fill("M-.2 .03L-.3 .07L-.18 .15Z", 0x5DA636)
        canvas.restore()
        iguanaLeg(pose, sway, -.08f, .13f, -.17f, -.14f, .5f, far = true)
        iguanaLeg(pose, sway, .15f, .13f, .11f, .14f, 0f, far = true)
        canvas.save()
        canvas.translate(0f, sway)
        canvas.rotate(beat * 1.7f, 0f, .08f)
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
        canvas.restore()
        iguanaLeg(pose, sway, -.11f, .145f, -.21f, -.16f, 0f, far = false)
        iguanaLeg(pose, sway, .12f, .145f, .065f, .13f, .5f, far = false)
    }

    private fun iguanaLeg(pose: Int, sway: Float, x: Float, y: Float, knee: Float, tip: Float,
        offset: Float, far: Boolean) {
        val (dx, fy) = foot(pose, offset, .082f, if (far) .27f else .31f)
        stroke("M$x ${y + sway}L${knee + dx * .55f} ${mix(.17f, fy, .53f)}L${tip + dx} ${fy}h.074",
            0x4B8C2B, if (far) .055f else .07f)
    }

    private fun frog(pose: Int) {
        val leg = FROG_LEGS.getOrElse(pose) { FROG_LEGS[0] }
        val resting = pose == 0 || pose >= 9
        val (hx, hy, tx, ty) = leg
        val hind = if (resting) "M-.3 .3H-.08" else "M-.16 .16Q${hx + .11f} ${hy + .03f} $hx $hy L$tx ${ty}l.075 .006"
        stroke(hind, 0x3F9A34, .075f)
        fill("M-.31 .22C-.34-.02-.1-.16 .08-.2C.26-.24 .42-.14 .41-.01C.4 .12 .24 .14 .2 .25" +
            "C.1 .31-.2 .31-.31 .22Z", 0x5CC24A)
        val throat = when (pose) {
            9 -> ".08 .19 .062 .052"
            10 -> ".055 .185 .04 .046"
            else -> ".1 .2 .08 .06"
        }
        fill("M.41-.02C.38 .12 .24 .14 .2 .25C.12 .29 .02 .29-.04 .28C$throat .22 .03" +
            "C.32 .02 .38 .01 .41-.02Z", 0xDDF3AE)
        if (pose in 2..6) oval(mix(-.17f, hx, .32f), mix(.16f, hy, .25f), .17f, .105f, 0x4AAE3B, -9f)
        else oval(-.17f, .17f, .17f, .12f, 0x4AAE3B, -18f)
        val fore = if (resting) "M.12 .14L.14 .3H.25" else "M.12 .14L${leg[4]} ${leg[5]}H${leg[6]}"
        stroke(fore, 0x4AAE3B, .07f)
        oval(.14f, -.2f, .105f, .1f, 0x5CC24A)
        oval(.31f, -.19f, .07f, .075f, 0x5CC24A)
        if (pose == 11) stroke("M.086-.218q.06 .034 .129 0M.278-.209q.044 .025 .085 0", 0x2F7A27, .021f)
        else {
            eye(.15f, -.22f, .072f)
            eye(.32f, -.21f, .05f)
        }
        stroke("M.2 .0Q.32 .04 .4-.04", 0x2F7A27, .025f)
        oval(.21f, -.05f, .035f, .025f, 0xFF9C9C)
        oval(-.08f, -.04f, .045f, .03f, 0x3F9A34, -25f)
        oval(-.2f, .02f, .032f, .025f, 0x3F9A34, -35f)
    }

    private fun firefly(pose: Int) {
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
        val (far, near) = FIREFLY_ANGLES[pose]
        wing(.012f, -.035f, far, .20f, .087f, 0xCCCFEBFF.toInt())
        wing(.103f, -.046f, near, .19f, .077f, 0xDDE9F7FF.toInt())
        oval(.24f, 0f, .115f, .105f, 0xE8694A)
        stroke("M.27-.09Q.3-.2 .37-.23M.32-.06Q.39-.14 .46-.13", 0xF2A36B, .028f)
        eye(.27f, -.01f, .055f)
    }

    private fun wing(rootX: Float, rootY: Float, angle: Float, span: Float, width: Float, color: Int) {
        val radians = angle * PI / 180
        oval(rootX + cos(radians).toFloat() * span * .72f, rootY + sin(radians).toFloat() * span * .72f,
            width, span, color, angle - 90f)
    }

    private fun ant(pose: Int) {
        val layer = canvas.saveLayerAlpha(RectF(-.4f, .06f, .4f, .35f), 199)
        antLeg(pose, -.01f, -.10f, -.12f, .5f, far = true)
        antLeg(pose, .025f, .042f, .06f, 0f, far = true)
        antLeg(pose, .066f, .14f, .16f, .5f, far = true)
        canvas.restoreToCount(layer)
        antLeg(pose, -.02f, -.12f, -.15f, 0f, far = false)
        antLeg(pose, .02f, .023f, .02f, .5f, far = false)
        antLeg(pose, .06f, .15f, .19f, 0f, far = false)
        oval(-.24f, .03f, .19f, .15f, 0xE8402F, -10f)
        stroke("M-.24-.11Q-.18 .03-.24 .17M-.33-.08Q-.29 .04-.33 .14", 0xB52A1E, .028f)
        oval(-.27f, -.05f, .06f, .03f, 0xFF9A85, -20f)
        oval(.01f, .07f, .1f, .08f, 0xD93A2A)
        oval(.2f, -.02f, .15f, .135f, 0xF04D3A)
        val reach = ANT_REACH[pose]
        val x1 = .31f + reach
        val y1 = -.30f + reach * .55f
        val x2 = .43f + reach
        val y2 = -.20f - reach * .40f
        stroke("M.22-.14Q.22-.26 $x1 $y1 M.29-.11Q.35-.2 $x2 $y2", 0xFF9A76, .035f)
        oval(x1, y1, .028f, .028f, 0xFF9A76)
        oval(x2, y2, .028f, .028f, 0xFF9A76)
        eye(.24f, -.04f, .058f)
        stroke("M.24 .06Q.29 .08 .33 .04", 0x8F1D13, .022f)
    }

    private fun antLeg(pose: Int, x: Float, knee: Float, tip: Float, offset: Float, far: Boolean) {
        val (dx, fy) = foot(pose, offset, .105f, if (far) .263f else .31f)
        stroke("M$x .104L${knee + dx * .53f} ${mix(.096f, fy, .48f)}L${tip + dx} $fy",
            0xFF9A76, if (far) .032f else .045f)
    }

    private fun foot(pose: Int, offset: Float, lift: Float, stance: Float): Pair<Float, Float> {
        if (pose >= 8) return 0f to stance
        val q = (pose / 8f + offset) % 1f
        if (q < .5f) return .21f * (.5f - 2f * q) to stance
        val swing = (q - .5f) * 2f
        return .21f * (critterEase(swing) - .5f) to stance - sin(PI * swing).toFloat() * lift
    }

    private fun snail(pose: Int) {
        val stretch = SNAIL_STRETCH[pose]
        val retract = SNAIL_RETRACT[pose]
        val sway = SNAIL_SWAY[pose]
        val heel = -.4f + retract
        val front = .42f + stretch
        fill("M$heel .3C${-.3f + retract} .18-.1 .2 .1 .2C.2 .2 ${.2f + stretch} .05 ${.24f + stretch}-.04" +
            "C${.28f + stretch}-.12 $front-.1 $front .02 C$front .16 ${.38f + stretch} .3 .22 .31Q-.1 .33$heel .3Z",
            0xF3DDA6)
        canvas.withTranslation(stretch, 0f) {
            val stalks = "M.3-.06Q.282-.14 ${.27f + sway}-.2M.38-.05Q.402-.12 ${.42f + sway * .8f}-.18"
            stroke(stalks, 0xF3DDA6, .035f)
            oval(.27f + sway, -.21f, .032f, .032f, 0x4A3420)
            oval(.42f + sway * .8f, -.19f, .032f, .032f, 0x4A3420)
            stroke("M.32 .08Q.36 .1 .39 .07", 0xA97B45, .02f)
        }
        canvas.save()
        canvas.translate(SNAIL_LAG[pose], 0f)
        canvas.rotate(SNAIL_ROCK[pose], -.08f, .19f)
        oval(-.08f, -.02f, .27f, .26f, 0xE8743B)
        stroke("M-.08 .0A.07 .07 0 1 1-.02-.07A.14 .14 0 1 1-.2 .03A.18 .18 0 0 0 .1 .08",
            0xA94518, .045f)
        stroke("M-.27-.12Q-.22-.21-.12-.23", 0xFFC29B, .035f)
        canvas.restore()
    }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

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

        val CRICKET_LEGS = arrayOf(
            floatArrayOf(.24f, .33f, .075f, .90f, .79f, .905f),
            floatArrayOf(.26f, .37f, .13f, .90f, .75f, .905f),
            floatArrayOf(.17f, .59f, .01f, .84f, .81f, .86f),
            floatArrayOf(.12f, .74f, -.10f, .90f, .85f, .77f),
            floatArrayOf(.13f, .76f, -.13f, .89f, .85f, .71f),
            floatArrayOf(.22f, .62f, -.02f, .85f, .89f, .76f),
            floatArrayOf(.24f, .42f, .06f, .86f, .89f, .88f),
            floatArrayOf(.28f, .37f, .11f, .90f, .81f, .905f),
            floatArrayOf(.25f, .34f, .085f, .90f, .79f, .905f),
        )
        val CRICKET_FEEL = floatArrayOf(0f, 0f, .02f, .04f, .05f, .04f, -.02f, -.035f, -.01f, -.04f, .025f, .055f)
        val FROG_LEGS = arrayOf(
            floatArrayOf(-.31f, .21f, -.30f, .30f, .14f, .30f, .25f),
            floatArrayOf(-.28f, .24f, -.33f, .30f, .15f, .30f, .27f),
            floatArrayOf(-.35f, .22f, -.49f, .32f, .22f, .25f, .32f),
            floatArrayOf(-.41f, .17f, -.56f, .24f, .24f, .19f, .35f),
            floatArrayOf(-.45f, .17f, -.63f, .19f, .23f, .18f, .34f),
            floatArrayOf(-.40f, .21f, -.55f, .23f, .26f, .23f, .38f),
            floatArrayOf(-.34f, .24f, -.43f, .27f, .26f, .29f, .41f),
            floatArrayOf(-.28f, .26f, -.33f, .30f, .21f, .30f, .33f),
            floatArrayOf(-.30f, .22f, -.31f, .30f, .16f, .30f, .27f),
        )
        val FIREFLY_ANGLES = arrayOf(floatArrayOf(-143f, -103f), floatArrayOf(-158f, -123f),
            floatArrayOf(-179f, -150f), floatArrayOf(-194f, -169f), floatArrayOf(-165f, -136f),
            floatArrayOf(-149f, -110f))
        val IGUANA_TAIL = floatArrayOf(-3f, -7f, -9f, -5f, 2f, 8f, 10f, 5f, 1f, 4f, 1f)
        val ANT_REACH = floatArrayOf(0f, .019f, .038f, .048f, .055f, .039f, .029f, .013f, -.032f, .045f, .068f)
        val SNAIL_STRETCH = floatArrayOf(0f, .03f, .085f, .11f, .078f, .04f, .012f, 0f, 0f, 0f)
        val SNAIL_RETRACT = floatArrayOf(0f, -.028f, -.012f, .028f, .091f, .127f, .075f, 0f, 0f, 0f)
        val SNAIL_ROCK = floatArrayOf(0f, -3f, -5f, -4f, 0f, 4f, 2f, -1f, 1f, 0f)
        val SNAIL_LAG = floatArrayOf(0f, -.022f, -.046f, -.054f, -.023f, .035f, .031f, 0f, 0f, 0f)
        val SNAIL_SWAY = floatArrayOf(0f, .02f, .04f, .028f, -.02f, -.04f, -.022f, -.045f, .028f, .054f)
    }
}
