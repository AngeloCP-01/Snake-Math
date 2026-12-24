package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.drawing.AppleDrawing
import com.acp.snakemath.core.ui.drawing.Fruit

/** The same fruit as on the board, in a square of [size]. It has no semantics: the text beside it speaks. */
@Composable
internal fun FruitIcon(fruit: Fruit, size: Dp, modifier: Modifier = Modifier) {
    val drawing = remember { AppleDrawing() }
    Spacer(modifier.size(size).drawBehind {
        drawIntoCanvas { drawing.drawIcon(it.nativeCanvas, fruit, this.size.minDimension) }
    })
}

internal fun Fruit.nameResource(): Int = when (this) {
    Fruit.ORANGE -> R.string.fruit_orange
    Fruit.GUAVA -> R.string.fruit_guava
    Fruit.APPLE -> R.string.fruit_apple
}
