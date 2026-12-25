package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ui.screens.FireWorld
import com.example.ui.screens.drawFireCrew
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Зелик с пожарной машиной и шлангом; уменьшенный снимок CI печатает в лог. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h700dp-xhdpi", sdk = [36])
class FireCrewShotTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun crewAndEngineRender() {
        System.setProperty("roborazzi.test.record", "true")
        rule.setContent {
            val zelik = ImageBitmap.imageResource(R.drawable.fz_zelik)
            Canvas(Modifier.fillMaxSize()) {
                val world = FireWorld()
                world.init(width = size.width, height = size.height, density = density)
                drawRect(Color(0xFFBFE3F2))
                drawRect(Color(0xFF86C48A), Offset(0f, size.height * 0.89f), Size(size.width, size.height * 0.11f))
                drawRect(Color(0xFFE0855C), Offset(world.houseX(), size.height * 0.075f), Size(world.houseW(), size.height * 0.805f))
                drawFireCrew(world, zelik)
            }
        }
        val dir = File("build/shots").apply { mkdirs() }
        val png = File(dir, "firecrew.png")
        rule.onRoot().captureRoboImage(filePath = png.path)
        val bmp = BitmapFactory.decodeFile(png.path)
        assertTrue(bmp != null)
        val small = Bitmap.createScaledBitmap(bmp, 360, 360 * bmp.height / bmp.width, true)
        File(dir, "firecrew.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }
}
