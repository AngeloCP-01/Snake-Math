package com.acp.snakemath.testutil

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The pixels of [node]. The reference renderer can exceed captureToImage's two-second redraw
 * limit (ISS-030), so wait for the hardware frame to commit and copy it from the window.
 */
internal fun <A : ComponentActivity> AndroidComposeTestRule<ActivityScenarioRule<A>, A>.captureWindow(
    node: SemanticsNodeInteraction,
): Bitmap {
    // The commit callback needs API 29.
    if (Build.VERSION.SDK_INT < 29) return node.captureToImage().asAndroidBitmap()
    val bounds = node.fetchSemanticsNode().boundsInWindow
    val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
        bounds.right.roundToInt(), bounds.bottom.roundToInt())
    val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
    val window = activity.window
    val committed = CountDownLatch(1)
    runOnIdle {
        window.decorView.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
        window.decorView.invalidate()
    }
    assertTrue("frame commit", committed.await(15, TimeUnit.SECONDS))
    val copied = CountDownLatch(1)
    var result = -1
    PixelCopy.request(window, region, bitmap, {
        result = it
        copied.countDown()
    }, Handler(Looper.getMainLooper()))
    assertTrue("pixel copy", copied.await(15, TimeUnit.SECONDS))
    assertEquals(PixelCopy.SUCCESS, result)
    return bitmap
}
