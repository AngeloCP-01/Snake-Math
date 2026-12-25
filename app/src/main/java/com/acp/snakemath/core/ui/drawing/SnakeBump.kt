package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val SECTIONS = 17
private const val STEP = .1

/**
 * The swelling that travels down the body after a fruit is eaten: a short piece of body, wider in the
 * middle, laid over the snake along its own route with the body's shading. It needs triangles, so it is
 * not drawn by a hardware canvas before API 29.
 */
internal class SnakeBump(bumps: Int, ribbons: IntArray = Tokens.ribbonColors) : Swell {
    private val vertices = FloatArray(bumps * SECTIONS * 4)
    private val shades = FloatArray(bumps * SECTIONS * 4)
    private val dark = FloatArray(bumps * SECTIONS * 4) { .5f }
    private val triangles = ShortArray(bumps * (SECTIONS - 1) * 6).also { index ->
        var at = 0
        for (bump in 0 until bumps) for (step in 0 until SECTIONS - 1) {
            val first = bump * SECTIONS * 2 + step * 2
            for (corner in CORNERS) index[at++] = (first + corner).toShort()
        }
    }
    private val bodyPaint = Paint().apply { shader = row(ribbons) }
    // Opaque: the shadows' layer gives them their strength.
    private val shadowPaint = Paint().apply { shader = row(intArrayOf(Tokens.SNAKE_SHADOW or OPAQUE)) }
    private var count = 0
    /** Each drawn bump's distance behind the head and along the body. */
    private val behinds = FloatArray(bumps)
    private val centres = FloatArray(bumps)
    private var head = 0.0
    private var length = 0.0

    fun prepare(geometry: SnakeGeometry, motion: BoardMotion) {
        count = 0
        head = geometry.headDistance
        length = geometry.headDistance - geometry.tailDistance
        for (bump in 0 until motion.bumps) {
            val behind = motion.bump(bump).toDouble()
            if (behind < 0 || behind > length) continue
            var at = count * SECTIONS * 4
            for (k in 0 until SECTIONS) {
                val v = (behind + (k - SECTIONS / 2) * STEP).coerceIn(0.0, length)
                val distance = geometry.headDistance - v
                val sample = sampleRoute(geometry, distance)
                val progress = ((distance - geometry.tailDistance + Tokens.BODY_WIDTH * .5) /
                    (Tokens.BODY_WIDTH * Tokens.TAPER_LENGTH)).coerceIn(0.0, 1.0)
                val body = Tokens.BODY_WIDTH * .5 * sqrt(1 - (1 - progress) * (1 - progress))
                val away = (v - behind) / .36
                val radius = body * swell(v, away)
                val nx = -sin(sample.tangentRadians) * radius
                val ny = cos(sample.tangentRadians) * radius
                vertices[at] = (sample.point.x - nx).toFloat()
                vertices[at + 1] = (sample.point.y - ny).toFloat()
                vertices[at + 2] = (sample.point.x + nx).toFloat()
                vertices[at + 3] = (sample.point.y + ny).toFloat()
                shades[at] = 0f
                shades[at + 1] = .5f
                shades[at + 2] = Tokens.RIBBONS.toFloat()
                shades[at + 3] = .5f
                at += 4
            }
            behinds[count] = behind.toFloat()
            centres[count] = (geometry.headDistance - behind).toFloat()
            count++
        }
    }

    /** How much wider the body is at [distance] along it than without a bump. */
    override fun at(distance: Float): Float {
        var most = 1f
        for (bump in 0 until count) {
            val v = head - distance
            val away = (v - behinds[bump]) / .36
            if (away * away < 9) most = maxOf(most, swell(v, away).toFloat())
        }
        return most
    }

    /** It eases in at the head and out before the tail. */
    private fun swell(behindHead: Double, away: Double) = 1 + .34 *
        min(1.0, (length - behindHead).coerceAtLeast(0.0) / 2) * min(1.0, (behindHead / .5).coerceAtLeast(0.0)) *
        exp(-away * away)

    /** The bumps centred in [from] until [until] along the body. */
    fun draw(canvas: Canvas, from: Float = Float.NEGATIVE_INFINITY, until: Float = Float.POSITIVE_INFINITY) {
        if (from == Float.NEGATIVE_INFINITY && until == Float.POSITIVE_INFINITY) {
            draw(canvas, shades, bodyPaint, 0, count)
        } else {
            for (bump in 0 until count) {
                if (centres[bump] >= from && centres[bump] < until) draw(canvas, shades, bodyPaint, bump, bump + 1)
            }
        }
    }

    fun shadow(canvas: Canvas) = draw(canvas, dark, shadowPaint, 0, count)

    private fun draw(canvas: Canvas, texture: FloatArray, paint: Paint, first: Int, last: Int) {
        if (first >= last || canvas.isHardwareAccelerated && Build.VERSION.SDK_INT < 29) return
        val offset = first * SECTIONS * 4
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, (last - first) * SECTIONS * 4, vertices, offset, texture,
            offset, null, 0, triangles, 0, (last - first) * (SECTIONS - 1) * 6, paint)
    }

    private fun row(colors: IntArray) = BitmapShader(
        Bitmap.createBitmap(colors, colors.size, 1, Bitmap.Config.ARGB_8888),
        Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
        val CORNERS = intArrayOf(0, 1, 2, 1, 3, 2)
    }
}
