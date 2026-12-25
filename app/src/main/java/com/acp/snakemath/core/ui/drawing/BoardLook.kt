package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.ui.theme.BoardTokens
import com.acp.snakemath.core.ui.theme.GrassTokens

internal enum class ClassicFood(val label: Int) {
    APPLE(R.string.fruit_apple), ORANGE(R.string.fruit_orange), CARROT(R.string.food_carrot),
    GREEN_APPLE(R.string.food_green_apple), CANDY(R.string.food_candy), DRAGON_FRUIT(R.string.food_dragon_fruit),
}

internal enum class ClassicCritter(val halfWidth: Float, val top: Float, val bottom: Float,
    val scale: Float = 1.2f) {
    CRICKET(.45f, -.21f, .38f, 1.4f),
    IGUANA(.62f, -.33f, .44f),
    FROG(.53f, -.39f, .43f),
    FIREFLY(.73f, -.52f, .62f),
    ANT(.57f, -.42f, .44f),
    SNAIL(.55f, -.36f, .42f);

    val shadowWidth = .36f * scale
    val shadowHeight = .08f * scale
    val shadowOffset = .34f * scale
    val boardHalfWidth = maxOf(halfWidth, shadowWidth)
    val boardBottom = maxOf(bottom, shadowOffset + shadowHeight)
}

/** One ribbon along the route, [width] cells wide, moved by [dx], [dy] cells as if lit from one side. */
internal class TrailLayer(val rgb: Int, val width: Float, val alpha: Float, val dx: Float = 0f,
    val dy: Float = 0f)

/** One oval of the dent under a fruit. [down] is how far its middle is below the top of the fruit's cell. */
internal class DentLayer(val argb: Int, val halfWide: Double, val halfHigh: Double, val down: Float)

/** The growth that bends under the snake: [perCell] blades of [low] to [low] + [range] cells. */
internal class Blades(val perCell: Int, val colors: IntArray, val pressed: Int, val low: Float,
    val range: Float, val wide: Float)

/**
 * What one board looks like and how it answers the snake. [fadeMoves] is how long what the snake did to it
 * lasts. [crumb] is the colour thrown up beside the trail, if any. Colours of the ground's own picture are in
 * the theme's tokens, which `paintGround` reads.
 */
internal class BoardLook private constructor(
    val theme: BoardTheme,
    val food: ClassicFood,
    val critter: ClassicCritter,
    val frame: Int,
    val frameHighlight: Int,
    val ground: Int,
    val fadeMoves: Float,
    val trail: List<TrailLayer>,
    val dent: List<DentLayer>,
    val blades: Blades? = null,
    val crumb: Int? = null,
    val fireflies: Boolean = false,
    val flowers: Boolean = false,
) {
    companion object {
        private val looks by lazy { BoardTheme.entries.map(::make) }

        fun of(theme: BoardTheme): BoardLook = looks[theme.ordinal]

        private fun seconds(value: Float) = value / MOVE_SECONDS

        private fun make(theme: BoardTheme): BoardLook = when (theme) {
            BoardTheme.GRASS -> BoardLook(theme, ClassicFood.APPLE, ClassicCritter.CRICKET,
                GrassTokens.FRAME, GrassTokens.FRAME_HIGHLIGHT, GrassTokens.GROUND,
                GRASS_FADE_MOVES,
                listOf(TrailLayer(GrassTokens.TRAIL, GrassTokens.TRAIL_HALF_WIDTH * 2, GrassTokens.TRAIL_ALPHA)),
                listOf(DentLayer(GrassTokens.HOLLOW, .52, .27, .88f)),
                Blades(BLADES_PER_CELL, GrassTokens.blades, GrassTokens.PRESSED, .26f, .16f, .1f), flowers = true)
            BoardTheme.SNOW -> with(BoardTokens.Snow) {
                BoardLook(theme, ClassicFood.CARROT, ClassicCritter.FROG, FRAME, FRAME_HIGHLIGHT, GROUND, seconds(5f),
                    listOf(TrailLayer(TRAIL_RIM, .98f, .95f, dy = -.02f), TrailLayer(TRAIL_GROOVE, .7f, .9f),
                        TrailLayer(TRAIL_FLOOR, .58f, .95f, dy = .06f), TrailLayer(TRAIL_LINE, .1f, .45f, dy = -.27f)),
                    listOf(DentLayer(DENT_RIM, .64, .33, .87f), DentLayer(DENT, .52, .25, .88f),
                        DentLayer(DENT_FLOOR, .49, .2, .93f)), crumb = CRUMB)
            }
            BoardTheme.DESERT -> with(BoardTokens.Desert) {
                BoardLook(theme, ClassicFood.ORANGE, ClassicCritter.IGUANA, FRAME, FRAME_HIGHLIGHT, GROUND, seconds(5f),
                    listOf(TrailLayer(TRAIL_RIM, .96f, .9f, dy = -.02f), TrailLayer(TRAIL_GROOVE, .7f, .8f),
                        TrailLayer(TRAIL_FLOOR, .58f, .95f, dy = .06f)),
                    listOf(DentLayer(DENT_RIM, .64, .33, .87f), DentLayer(DENT, .52, .25, .88f),
                        DentLayer(DENT_FLOOR, .49, .2, .93f)), crumb = CRUMB)
            }
            BoardTheme.NIGHT -> with(BoardTokens.Night) {
                BoardLook(theme, ClassicFood.GREEN_APPLE, ClassicCritter.FIREFLY, FRAME, FRAME_HIGHLIGHT, GROUND, seconds(2.6f),
                    listOf(TrailLayer(TRAIL_GLOW, .9f, .16f), TrailLayer(TRAIL_LIGHT, .5f, .28f),
                        TrailLayer(TRAIL_LINE, .12f, .55f)),
                    listOf(DentLayer(DENT_GLOW, .62, .34, .9f), DentLayer(DENT, .46, .2, .9f)),
                    Blades(3, blades, PRESSED, .2f, .14f, .082f), fireflies = true)
            }
            BoardTheme.CANDY -> with(BoardTokens.Candy) {
                BoardLook(theme, ClassicFood.CANDY, ClassicCritter.ANT, FRAME, FRAME_HIGHLIGHT, GROUND, seconds(3.5f),
                    listOf(TrailLayer(TRAIL_EDGE, .74f, .95f, dy = .04f), TrailLayer(TRAIL, .64f, 1f),
                        TrailLayer(TRAIL_SHINE, .14f, .8f, dx = -.1f, dy = -.16f)),
                    listOf(DentLayer(DENT_RIM, .6, .3, .88f), DentLayer(DENT, .5, .23, .9f)))
            }
            BoardTheme.STONE -> with(BoardTokens.Stone) {
                BoardLook(theme, ClassicFood.DRAGON_FRUIT, ClassicCritter.SNAIL, FRAME, FRAME_HIGHLIGHT, GROUND, GRASS_FADE_MOVES,
                    listOf(TrailLayer(TRAIL, .66f, .6f), TrailLayer(TRAIL_LINE, .08f, .55f, dx = -.12f, dy = -.16f)),
                    listOf(DentLayer(DENT, .5, .22, .9f)))
            }
        }
    }
}
