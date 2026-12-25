package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/**
 * Draws the fruits and the gold coin on the board with their weight: a deeper shadow, and a short fall with
 * a squash when one appears. Their own pictures are [AppleDrawing]'s and [CoinDrawing]'s. Each can be eaten
 * from the first moment: this is only what it looks like.
 */
internal class FruitWeight(private val fruits: AppleDrawing, private val coins: CoinDrawing) {
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fall = FruitFall()

    /** All of [apples] but the one being pulled into the mouth. */
    fun draw(canvas: Canvas, apples: List<RenderApple>, motion: BoardMotion) {
        for (i in apples.indices) {
            if (i == motion.swallowed) continue
            val item = apples[i]
            fall.at(if (i < motion.fruitCount) motion.fruitAge(i) else Float.MAX_VALUE)
            onGround(canvas, item.cell.x + .5f, item.cell.y + .5f, motion) { fruits.draw(it, item) }
        }
    }

    /** The gold coin and, once it has landed, the ring that shows the time it has left. */
    fun drawCoin(canvas: Canvas, coin: RenderCoin, motion: BoardMotion, fraction: Float) {
        val i = motion.coinIndex
        if (i < 0 || i == motion.swallowed) return
        val age = motion.fruitAge(i)
        fall.at(age)
        val x = coin.cell.x + .5f
        val y = coin.cell.y + .5f
        onGround(canvas, x, y, motion) { it.withTranslation(x, y) { coins.draw(this) } }
        if (age > RING_AFTER_SECONDS) canvas.withTranslation(x, y) { coins.drawRing(this, coin.ringAt(fraction)) }
    }

    /** [picture], centred on [x], [y], with its shadow and whatever is left of its fall. */
    private inline fun onGround(canvas: Canvas, x: Float, y: Float, motion: BoardMotion,
        picture: (Canvas) -> Unit) {
        if (motion.fruitWeight) {
            val near = 1 - fall.up / 2.2f
            shadow.color = Tokens.FRUIT_SHADOW
            shadow.alpha = (shadow.alpha * near).toInt()
            val half = .4f * near * fall.wide
            canvas.drawOval(x + .04f - half, y + .41f - .15f * near, x + .04f + half, y + .41f + .15f * near,
                shadow)
        }
        if (fall.up == 0f && fall.wide == 1f) {
            picture(canvas)
        } else {
            // Stretched and lifted from where it rests.
            canvas.withTranslation(x, y + .45f - fall.up) {
                scale(fall.wide, fall.tall)
                translate(-x, -y - .45f)
                picture(this)
            }
        }
    }

    /**
     * The fruit pulled into the mouth, smaller as it goes in. The head is at [headX], [headY] and travels
     * in the direction of [motion].
     */
    fun drawSwallowed(canvas: Canvas, apples: List<RenderApple>, motion: BoardMotion, headX: Float, headY: Float) {
        val i = motion.swallowed
        if (i < 0 || i >= apples.size) return
        val item = apples[i]
        pulledIn(canvas, item.cell.x + .5f, item.cell.y + .5f, motion, headX, headY) { fruits.draw(it, item) }
    }

    /** The same for the gold coin. */
    fun drawSwallowedCoin(canvas: Canvas, coin: RenderCoin, motion: BoardMotion, headX: Float, headY: Float) {
        if (motion.coinIndex < 0 || motion.swallowed != motion.coinIndex) return
        val x = coin.cell.x + .5f
        val y = coin.cell.y + .5f
        pulledIn(canvas, x, y, motion, headX, headY) { it.withTranslation(x, y) { coins.draw(this) } }
    }

    /** [picture], drawn around [restX], [restY], moved into the mouth and shrunk. */
    private inline fun pulledIn(canvas: Canvas, restX: Float, restY: Float, motion: BoardMotion, headX: Float,
        headY: Float, picture: (Canvas) -> Unit) {
        val gap = motion.swallowGap
        val pulled = ((SWALLOW_FROM - gap) / .75f).coerceIn(0f, 1f)
        val ahead = gap * (1 - pulled) + MOUTH_AT * pulled
        val x = headX + motion.direction.dx * ahead
        val y = headY + motion.direction.dy * ahead
        canvas.withTranslation(x, y) {
            scale(1 - .66f * pulled, 1 - .66f * pulled)
            translate(-restX, -restY)
            picture(this)
        }
    }

    private companion object {
        /** How far ahead of the head the fruit ends up, inside the mouth. */
        const val MOUTH_AT = .33f
        /** The ring waits until the coin has dropped in. */
        const val RING_AFTER_SECONDS = .5f
    }
}
