package com.example.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class FrogPairTest {
    @Test fun pairedCallIsPackagedAndSharedByFrogActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (name in listOf("frog_ribbit", "animal_frog", "animal_frog_1", "animal_frog_2")) {
            assertEquals(R.raw.toy_frog_pair, SoundResourceResolver.getRawResId(context, name))
        }
        val data = context.resources.openRawResource(R.raw.toy_frog_pair).use { it.readBytes() }
        val pcm = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(24000, pcm.getInt(24))
        assertEquals(44 + 520 * 48, data.size)
        fun peak(start: Int, end: Int) = (start * 24 until end * 24).maxOf {
            abs(pcm.getShort(44 + 2 * it).toInt())
        }
        assertTrue(peak(0, 195) in 4000..19000)
        assertEquals(0, peak(195, 290))
        assertTrue(peak(290, 520) in 4000..19000)
        assertEquals(0, pcm.getShort(44).toInt())
        assertEquals(0, pcm.getShort(data.size - 2).toInt())
    }
}
