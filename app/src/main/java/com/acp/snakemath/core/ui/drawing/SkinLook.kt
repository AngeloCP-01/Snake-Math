package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import com.acp.snakemath.core.ui.theme.GrassTokens
import com.acp.snakemath.core.ui.theme.SkinTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A filled outline of a mark, as x and y pairs in cells: x along the body towards the head, y to its right. */
internal class SkinShape(val color: Int, val points: FloatArray)

/** One mark's picture, drawn for a body of full width. */
internal class SkinSprite(val shapes: List<SkinShape>)

/** A full-width body's half width, in cells. */
internal const val SKIN_RADIUS = (Tokens.BODY_WIDTH * .5).toFloat()

/**
 * How far to each side a mark reaches that crosses the body: just past its soft edge and no further, since
 * where the snake crosses itself there is body beyond the edge as well.
 */
private const val ACROSS = SKIN_RADIUS * 1.02f

/** A star's points reach this far before its own size is applied. */
internal const val STAR_SIZE = .12f

/**
 * What a snake looks like, taken from `scene.js` of the shop design. [spacing] is the cells between its
 * marks. LEAFY is the app's own snake and keeps its own spots, so it has none here.
 */
internal class SkinLook private constructor(
    val skin: SnakeSkin,
    /** Across the body, as [Tokens.ribbonColors] is. */
    val ribbons: IntArray,
    val base: Int,
    /** The mouth's outline. */
    val line: Int,
    val spacing: Float,
    val sprites: List<SkinSprite>,
) {
    companion object {
        private val looks by lazy { SnakeSkin.entries.map(::make) }

        fun of(skin: SnakeSkin): SkinLook = looks[skin.ordinal]

        private fun make(skin: SnakeSkin): SkinLook = when (skin) {
            SnakeSkin.LEAFY -> SkinLook(skin, Tokens.ribbonColors, Tokens.SNAKE_BASE, GrassTokens.jaw[0], 0f,
                emptyList())
            SnakeSkin.BERRY -> patterned(skin, SkinTokens.berry, .85f, listOf(berry()))
            SnakeSkin.TIGER -> patterned(skin, SkinTokens.tiger, .44f, listOf(stripes(1), stripes(-1)))
            SnakeSkin.LOLLY -> patterned(skin, SkinTokens.lolly, .5f, listOf(swirl()))
            SnakeSkin.CORAL -> patterned(skin, SkinTokens.coral, 1.25f, listOf(band()))
            SnakeSkin.GALAXY -> patterned(skin, SkinTokens.galaxy, .34f, listOf(
                star(SkinTokens.STAR_WHITE), star(SkinTokens.STAR_GOLD),
                cloud(SkinTokens.CLOUD_PINK), cloud(SkinTokens.CLOUD_BLUE)))
        }

        private fun patterned(skin: SnakeSkin, colors: SkinTokens.Body, spacing: Float, sprites: List<SkinSprite>) =
            SkinLook(skin, ribbons(colors), colors.base, colors.line, spacing, sprites)

        /** The design's four bands from the edge to the middle, run into each other. */
        private fun ribbons(colors: SkinTokens.Body) = IntArray(Tokens.RIBBONS) { k ->
            val from = abs(-1 + (k + .5f) * 2 / Tokens.RIBBONS)
            val stops = SkinTokens.stops
            var high = 1
            while (high < stops.lastIndex && from < stops[high]) high++
            val t = ((stops[high - 1] - from) / (stops[high - 1] - stops[high])).coerceIn(0f, 1f)
            blend(colors.shades[high - 1], colors.shades[high], t)
        }

        private fun blend(a: Int, b: Int, t: Float): Int {
            fun channel(shift: Int) =
                ((a shr shift and 255) + ((b shr shift and 255) - (a shr shift and 255)) * t).roundToInt() shl shift
            return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
        }

        private fun shape(color: Int, vararg points: Float) = SkinShape(color, points)

        private fun diamond(color: Int, size: Float) = shape(color,
            -.32f * size, 0f, 0f, -SKIN_RADIUS * .78f * size, .32f * size, 0f, 0f, SKIN_RADIUS * .78f * size)

        private fun berry() = SkinSprite(listOf(
            diamond(SkinTokens.BERRY_LIGHT, 1f), diamond(SkinTokens.BERRY_DARK, .55f)))

        /** Two stripes from the sides; on the [long] side (1 right, -1 left) the stripe nearly reaches over. */
        private fun stripes(long: Int) = SkinSprite(listOf(-1, 1).map { side ->
            val f = side * SKIN_RADIUS
            val points = mutableListOf<Float>()
            fun curve(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
                for (step in 0..6) {
                    val t = step / 6f
                    val u = 1 - t
                    points.add(u * u * x0 + 2 * u * t * cx + t * t * x1)
                    points.add(u * u * y0 + 2 * u * t * cy + t * t * y1)
                }
            }
            val tipX = .06f - .04f * long
            val tipY = f * if (side == long) .02f else .35f
            // The outer end runs a little past the body's side, which trims it.
            curve(-.1f, f * 1.1f, -.03f, f * .5f, tipX, tipY)
            curve(tipX, tipY, .07f, f * .5f, .09f, f * 1.1f)
            SkinShape(SkinTokens.TIGER_STRIPE, points.toFloatArray())
        })

        /** A slanted line, .17 cells wide, cut off along the body's sides. */
        private fun swirl(): SkinSprite {
            val y = ACROSS
            // The design's slant: .2 cells along for 1.2 half widths across.
            val x = y * .2f / (SKIN_RADIUS * 1.2f)
            val half = .085f * kotlin.math.hypot(x, y) / y
            return SkinSprite(listOf(shape(SkinTokens.LOLLY_STRIPE,
                -x - half, y, -x + half, y, x + half, -y, x - half, -y)))
        }

        private fun band() = SkinSprite(listOf(
            shape(SkinTokens.CORAL_GOLD, -.26f, -ACROSS, .26f, -ACROSS, .26f, ACROSS, -.26f, ACROSS),
            shape(SkinTokens.CORAL_DARK, -.14f, -ACROSS, .14f, -ACROSS, .14f, ACROSS, -.14f, ACROSS)))

        private fun star(color: Int) = SkinSprite(listOf(SkinShape(color, FloatArray(16).also { points ->
            for (i in 0 until 8) {
                val q = i * PI / 4
                val radius = STAR_SIZE * if (i % 2 == 0) 1f else .36f
                points[i * 2] = (sin(q) * radius).toFloat()
                points[i * 2 + 1] = (-cos(q) * radius).toFloat()
            }
        })))

        private fun cloud(color: Int) = SkinSprite(listOf(SkinShape(color, FloatArray(32).also { points ->
            for (i in 0 until 16) {
                val q = i * PI / 8
                points[i * 2] = (cos(q) * .22).toFloat()
                points[i * 2 + 1] = (sin(q) * .12).toFloat()
            }
        })))
    }
}
