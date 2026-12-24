package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Draws the fruits, in cell units. The paths are made once, so drawing allocates nothing. */
internal class AppleDrawing {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val apple = Path().apply {
        moveTo(0f, -.26f)
        cubicTo(-.5f, -.5f, -.5f, .4f, -.14f, .4f)
        quadTo(0f, .48f, .14f, .4f)
        cubicTo(.5f, .4f, .5f, -.5f, 0f, -.26f)
        close()
    }
    private val guavaSkin = Path().apply {
        moveTo(0f, -.4f)
        cubicTo(.2f, -.4f, .2f, -.2f, .3f, -.06f)
        cubicTo(.5f, .22f, .28f, .44f, 0f, .44f)
        cubicTo(-.28f, .44f, -.5f, .22f, -.3f, -.06f)
        cubicTo(-.2f, -.2f, -.2f, -.4f, 0f, -.4f)
        close()
    }
    private val guavaFlesh = Path().apply {
        moveTo(0f, -.3f)
        cubicTo(.13f, -.3f, .13f, -.13f, .22f, 0f)
        cubicTo(.38f, .2f, .21f, .36f, 0f, .36f)
        cubicTo(-.21f, .36f, -.38f, .2f, -.22f, 0f)
        cubicTo(-.13f, -.13f, -.13f, -.3f, 0f, -.3f)
        close()
    }

    /** The fruit in its board cell. */
    fun draw(canvas: Canvas, item: RenderApple) {
        canvas.save()
        canvas.translate(item.cell.x + .5f, item.cell.y + .5f)
        if (item.scale != 1f) canvas.scale(item.scale, item.scale)
        draw(canvas, item.fruit)
        canvas.restore()
    }

    /** The fruit fitted into a square of [size] pixels at the origin, leaves and shadow included. */
    fun drawIcon(canvas: Canvas, fruit: Fruit, size: Float) {
        val scale = size / ICON_HEIGHT
        canvas.save()
        canvas.translate(size / 2, size / 2 - ICON_MIDDLE * scale)
        canvas.scale(scale, scale)
        draw(canvas, fruit)
        canvas.restore()
    }

    /** One cell centred on the origin. */
    private fun draw(canvas: Canvas, fruit: Fruit) = when (fruit) {
        Fruit.ORANGE -> orange(canvas)
        Fruit.GUAVA -> guava(canvas)
        Fruit.APPLE -> apple(canvas)
    }

    private fun apple(canvas: Canvas) {
        paint.color = Tokens.APPLE_SHADOW
        canvas.drawOval(-.32f, .08f, .36f, .40f, paint)
        paint.color = Tokens.APPLE
        canvas.drawPath(apple, paint)
        paint.color = Tokens.APPLE_HIGHLIGHT
        canvas.save(); canvas.rotate(23f, -.2f, -.08f)
        canvas.drawOval(-.26f, -.2f, -.14f, .04f, paint); canvas.restore()
        paint.color = Tokens.APPLE_LEAF
        canvas.drawRect(-.02f, -.46f, .04f, -.26f, paint)
        canvas.save(); canvas.rotate(-28.65f, .14f, -.46f)
        canvas.drawOval(-.02f, -.54f, .3f, -.38f, paint); canvas.restore()
    }

    private fun orange(canvas: Canvas) {
        shadow(canvas)
        paint.color = Tokens.ORANGE
        canvas.drawCircle(0f, .05f, .37f, paint)
        paint.color = Tokens.ORANGE_HIGHLIGHT
        canvas.save(); canvas.rotate(40f, -.17f, -.1f)
        canvas.drawOval(-.24f, -.22f, -.1f, .02f, paint); canvas.restore()
        paint.color = Tokens.ORANGE_DOT
        canvas.drawCircle(.1f, .1f, .025f, paint)
        canvas.drawCircle(.21f, -.03f, .025f, paint)
        canvas.drawCircle(-.04f, .24f, .025f, paint)
        canvas.drawCircle(.17f, .25f, .025f, paint)
        canvas.drawCircle(-.2f, .16f, .025f, paint)
        paint.color = Tokens.APPLE_LEAF
        canvas.save(); canvas.rotate(18f, -.15f, -.33f)
        canvas.drawOval(-.32f, -.41f, .02f, -.25f, paint); canvas.restore()
        canvas.save(); canvas.rotate(-18f, .15f, -.33f)
        canvas.drawOval(-.02f, -.41f, .32f, -.25f, paint); canvas.restore()
    }

    /** Cut in half: a whole green guava would disappear on the green board. */
    private fun guava(canvas: Canvas) {
        shadow(canvas)
        paint.color = Tokens.GUAVA_SKIN
        canvas.drawPath(guavaSkin, paint)
        paint.color = Tokens.GUAVA_FLESH
        canvas.drawPath(guavaFlesh, paint)
        paint.color = Tokens.GUAVA_CORE
        canvas.drawCircle(0f, .13f, .13f, paint)
        paint.color = Tokens.GUAVA_SEED
        canvas.drawCircle(-.16f, .08f, .032f, paint)
        canvas.drawCircle(.16f, .08f, .032f, paint)
        canvas.drawCircle(-.13f, .24f, .032f, paint)
        canvas.drawCircle(.13f, .24f, .032f, paint)
        canvas.drawCircle(0f, -.07f, .032f, paint)
        canvas.drawCircle(0f, .29f, .032f, paint)
    }

    private fun shadow(canvas: Canvas) {
        paint.color = Tokens.APPLE_SHADOW
        canvas.drawOval(-.32f, .09f, .36f, .41f, paint)
    }

    private companion object {
        // An icon shows the box from 0.56 above the centre of the cell to 0.50 below it.
        const val ICON_HEIGHT = 1.06f
        const val ICON_MIDDLE = -.03f
    }
}
