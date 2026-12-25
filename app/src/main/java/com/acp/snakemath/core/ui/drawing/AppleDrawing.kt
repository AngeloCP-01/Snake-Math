package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Draws the fruits, in cell units. The paths are made once, so drawing allocates nothing. */
internal class AppleDrawing(private val classicFood: ClassicFood? = null) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val classicHalfWidth = when (classicFood) {
        ClassicFood.CANDY -> CANDY_HALF_WIDTH
        ClassicFood.DRAGON_FRUIT -> .5f
        else -> 0f
    }
    private val classicTop = when (classicFood) {
        ClassicFood.APPLE, ClassicFood.GREEN_APPLE -> .58f
        null -> 0f
        else -> .5f
    }
    private val classicArt = when (val food = classicFood) {
        ClassicFood.CANDY -> CollectibleArt(CANDY_HALF_WIDTH, -.5f, .44f) { CollectiblePainter(it).food(food) }
        ClassicFood.CARROT, ClassicFood.DRAGON_FRUIT ->
            CollectibleArt(.5f, -.5f, .44f) { CollectiblePainter(it).food(food) }
        else -> null
    }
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
    fun draw(canvas: Canvas, item: RenderApple, x: Float = item.cell.x + .5f, y: Float = item.cell.y + .5f) {
        canvas.save()
        canvas.translate(x, y)
        if (item.scale != 1f) canvas.scale(item.scale, item.scale)
        if (item.fruit == Fruit.APPLE && classicFood != null) {
            when (classicFood) {
                ClassicFood.APPLE -> apple(canvas)
                ClassicFood.ORANGE -> orange(canvas)
                ClassicFood.GREEN_APPLE -> apple(canvas, green = true)
                else -> checkNotNull(classicArt).draw(canvas)
            }
        } else draw(canvas, item.fruit)
        canvas.restore()
    }

    fun centerX(item: RenderApple, board: BoardSize, width: Float = 1f): Float {
        val cellCenter = item.cell.x + .5f
        if (classicHalfWidth == 0f || item.fruit != Fruit.APPLE) return cellCenter
        val half = classicHalfWidth * width * item.scale
        return cellCenter.coerceIn(half, board.columns - half)
    }

    /** Minimum centre height from the top edge after stretching around the landing point. */
    fun topReach(item: RenderApple, height: Float): Float {
        if (classicTop == 0f || item.fruit != Fruit.APPLE) return 0f
        return (classicTop * item.scale + FRUIT_LANDING_OFFSET) * height - FRUIT_LANDING_OFFSET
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

    private fun apple(canvas: Canvas, green: Boolean = false) {
        if (!green) {
            paint.color = Tokens.APPLE_SHADOW
            canvas.drawOval(-.32f, .08f, .36f, .40f, paint)
        }
        paint.color = if (green) 0xFF86CC33.toInt() else Tokens.APPLE
        canvas.drawPath(apple, paint)
        paint.color = if (green) 0xFFDDF59A.toInt() else Tokens.APPLE_HIGHLIGHT
        canvas.save(); canvas.rotate(23f, -.2f, -.08f)
        canvas.drawOval(-.26f, -.2f, -.14f, .04f, paint); canvas.restore()
        paint.color = if (green) 0xFF4F8F2C.toInt() else Tokens.APPLE_LEAF
        canvas.drawRect(-.02f, -.46f, .04f, -.26f, paint)
        canvas.save(); canvas.rotate(if (green) -28f else -28.65f, .14f, -.46f)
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
        const val CANDY_HALF_WIDTH = .55f
        // An icon shows the box from 0.56 above the centre of the cell to 0.50 below it.
        const val ICON_HEIGHT = 1.06f
        const val ICON_MIDDLE = -.03f
    }
}
