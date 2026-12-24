package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ui.screens.LaundryFinale
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Кадры финала «Стиралки»: сцена рисуется в любой момент без падений; уменьшенные снимки CI печатает в лог. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi", sdk = [36])
class LaundryFinaleShotTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun finaleFramesRender() {
        System.setProperty("roborazzi.test.record", "true")
        var time by mutableFloatStateOf(2.0f)
        rule.setContent {
            key(time) {
                LaundryFinale(kinds = listOf(0, 1, 2, 3, 4, 5), washed = 3, onSound = { _, _ -> }, onDone = {}, fixedTime = time)
            }
        }
        val dir = File("build/shots").apply { mkdirs() }
        for ((i, t) in listOf(2.4f, 3.9f, 9.0f).withIndex()) {
            rule.runOnIdle { time = t }
            val png = File(dir, "finale_$i.png")
            rule.onRoot().captureRoboImage(filePath = png.path)
            val bmp = BitmapFactory.decodeFile(png.path)
            assertTrue(bmp != null)
            val small = Bitmap.createScaledBitmap(bmp, 360, 360 * bmp.height / bmp.width, true)
            File(dir, "finale_$i.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        }
    }
}
