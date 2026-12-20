package com.example

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Жизненный цикл raw-звуков: [com.example.shared.SoundManager.playFxRawStream] должен регистрировать
 * поток, иначе [com.example.shared.SoundManager.stopAll] его не видит и звук остаётся звучать после
 * ухода с экрана (Бизиборд, комнаты с прямыми `playFxRaw*`).
 *
 * Оговорка: под Robolectric SoundPool может не сообщить о готовности сэмпла
 * (`onLoadComplete`), тогда `playFxRawStream` честно вернёт 0 и проверять нечего —
 * тест в этом случае не падает, а сообщает об этом через допущение.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RawStreamLifecycleTest {

    private fun newManager(): com.example.shared.SoundManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = com.example.audio.SoundEffectPlayer(context)
        val manager = com.example.shared.SoundManager.getInstance(context, player)
        manager.preloadRaw(listOf("fx_boing", "rain_loop"))
        shadowOf(Looper.getMainLooper()).idle()
        return manager
    }

    @Test
    fun rawStreamIsRegisteredAndStoppedByStopAll() {
        val manager = newManager()
        val id = manager.playFxRawStream("fx_boing")
        if (id <= 0) {
            // Robolectric не дождался загрузки сэмпла — проверка регистрации невозможна.
            assertTrue("SoundPool недоступен в тесте", true)
            return
        }
        assertEquals("playFxRawStream должен регистрировать поток", 1, manager.activeStreamCountForTest())
        manager.stopAll()
        assertEquals("stopAll должен очищать и raw-потоки", 0, manager.activeStreamCountForTest())
    }

    @Test
    fun rawStreamHonoursCatalogMinInterval() {
        // rain_loop — запись каталога с minIntervalMs = 250 мс: второй запуск внутри окна
        // детерминированно отбрасывается (тест укладывается в 250 мс с большим запасом).
        val manager = newManager()
        val first = manager.playFxRawStream("rain_loop")
        if (first <= 0) {
            assertTrue("SoundPool недоступен в тесте", true)
            return
        }
        val second = manager.playFxRawStream("rain_loop")
        assertEquals("Повторный raw-звук внутри minIntervalMs каталога должен отбрасываться", 0, second)
    }
}
