package com.acp.snakemath.testutil

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import org.junit.Assert.assertTrue

/** Keeps a picture in the app's files, under t041, to be pulled and looked at. */
internal fun Context.keepScreenshot(bitmap: Bitmap, name: String) {
    val folder = File(filesDir, "t041").apply { mkdirs() }
    File(folder, "$name.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
}
