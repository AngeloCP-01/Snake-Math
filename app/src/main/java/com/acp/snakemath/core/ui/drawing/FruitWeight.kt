package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.ui.theme.GrassTokens as Tokens

/**
 * Draws the fruits on the board with their weight: a deeper shadow, and a short fall with a squash when
 * one appears. The fruit's own picture is [AppleDrawing]'s. A fruit can be eaten from the first moment:
 * this is only what it looks like.
 */
internal class FruitWeight(private val fruits: AppleDrawing) {
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fall = FruitFall()

    /** All of [apples] but the one being pulled into the mouth. */
    fun draw(canvas: Canvas, apples: List<RenderApple>, motion: BoardMotion) {
        for (i in apples.indices) {
            if (i == motion.swallowed) continue
            val item = apples[i]
            fall.at(if (i < motion.fruitCount) motion.fruitAge(i) else Float.MAX_VALUE)
            val x = item.cell.x + .5f
            val y = item.cell.y + .5f
            if (motion.fruitWeight) {
                val near = 1 - fall.up / 2.2f
                shadow.color = Tokens.FRUIT_SHADOW
                shadow.alpha = (shadow.alpha * near).toInt()
                val half = .4f * near * fall.wide
                canvas.drawOval(x + .04f - half, y + .41f - .15f * near, x + .04f + half, y + .41f + .15f * near,
                    shadow)
            }
            if (fall.up == 0f && fall.wide == 1f) {
                fruits.draw(canvas, item)
            } else {
                // Stretched and lifted from where it rests.
                canvas.withTranslation(x, y + .45f - fall.up) {
                    scale(fall.wide, fall.tall)
                    translate(-x, -y - .45f)
                    fruits.draw(this, item)
                }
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
        val gap = motion.swallowGap
        val pulled = ((SWALLOW_FROM - gap) / .75f).coerceIn(0f, 1f)
        val ahead = gap * (1 - pulled) + MOUTH_AT * pulled
        val x = headX + motion.direction.dx * ahead
        val y = headY + motion.direction.dy * ahead
        canvas.withTranslation(x, y) {
            scale(1 - .66f * pulled, 1 - .66f * pulled)
            translate(-item.cell.x - .5f, -item.cell.y - .5f)
            fruits.draw(this, item)
        }
    }

    private companion object {
        /** How far ahead of the head the fruit ends up, inside the mouth. */
        const val MOUTH_AT = .33f
    }
}
