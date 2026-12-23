package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

internal class AppleDrawing(typeface: Typeface?) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textAlign = Paint.Align.CENTER }
    private val fruit = Path().apply {
        moveTo(0f, -.26f)
        cubicTo(-.5f, -.5f, -.5f, .4f, -.14f, .4f)
        quadTo(0f, .48f, .14f, .4f)
        cubicTo(.5f, .4f, .5f, -.5f, 0f, -.26f)
        close()
    }
    fun draw(canvas: Canvas, apple: RenderApple) {
        canvas.save()
        canvas.translate(apple.cell.x + .5f, apple.cell.y + .5f)
        if (apple.label != null) canvas.scale(Tokens.LABELLED_APPLE_SCALE, Tokens.LABELLED_APPLE_SCALE)
        paint.color = Tokens.APPLE_SHADOW
        canvas.drawOval(-.32f, .08f, .36f, .40f, paint)
        paint.color = Tokens.APPLE
        canvas.drawPath(fruit, paint)
        paint.color = Tokens.APPLE_HIGHLIGHT
        canvas.save(); canvas.rotate(23f, -.2f, -.08f)
        canvas.drawOval(-.26f, -.2f, -.14f, .04f, paint); canvas.restore()
        paint.color = Tokens.APPLE_LEAF
        canvas.drawRect(-.02f, -.46f, .04f, -.26f, paint)
        canvas.save(); canvas.rotate(-28.65f, .14f, -.46f)
        canvas.drawOval(-.02f, -.54f, .3f, -.38f, paint); canvas.restore()
        apple.label?.let { label ->
            // Android text hinting quantizes subpixel font metrics before the Canvas transform.
            // Lay out at the reference's 50px cell, then scale the whole label back into cell units.
            canvas.save()
            canvas.scale(.02f, .02f)
            paint.textSize = Tokens.APPLE_LABEL_SIZE
            val measured = paint.measureText(label)
            if (measured > Tokens.APPLE_LABEL_MAX_WIDTH) paint.textSize *= Tokens.APPLE_LABEL_MAX_WIDTH / measured
            val baseline = 4f - (paint.ascent() + paint.descent()) / 2
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.color = Tokens.APPLE_LABEL_OUTLINE
            canvas.drawText(label, 0f, baseline, paint)
            paint.style = Paint.Style.FILL
            paint.color = Tokens.APPLE_LABEL
            canvas.drawText(label, 0f, baseline, paint)
            canvas.restore()
        }
        canvas.restore()
    }
}
