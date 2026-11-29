package com.acp.snakemath.debug.renderer

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** Explicit Studio/ADB inspection entry. Entire host and its launch extras are debug-only. */
class RendererInspectionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tablet = resources.configuration.smallestScreenWidthDp >= 600
        requestedOrientation = if (tablet) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.rgb(2, 62, 33)))
        val board = BoardSize(if (tablet) 20 else 12, 16)
        setContent { SnakeMathTheme {
            RendererInspectionScreen(board, intent.getStringExtra("scene"),
                intent.getIntExtra("interval", 0), intent.getFloatExtra("phase", 0f))
        } }
    }
}
