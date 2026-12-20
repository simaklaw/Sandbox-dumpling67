package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SoundCategory
import com.example.audio.SoundEffectPlayer
import com.example.shared.SoundManager
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Родительская настройка «звуки животных» должна распространяться и на процедурные запасные звуки.
 *
 * Было: `SoundManager.play("animal_frog")` при выключенной категории ANIMAL возвращал false,
 * а `soundEffectPlayer.playAnimalSound("frog")` всё равно синтезировал «ква» — настройка обходилась.
 * Теперь флаг категории копируется в плеер (`animalEnabled`) и запасной синтез молчит.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnimalCategoryFallbackTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val player = SoundEffectPlayer(context)
    private val manager = SoundManager.getInstance(context, player)

    @After
    fun restore() {
        manager.setCategoryEnabled(SoundCategory.ANIMAL, true)
    }

    @Test
    fun disablingAnimalSoundsDisablesProceduralFallback() {
        assertTrue("По умолчанию животные включены", player.animalEnabled)
        manager.setCategoryEnabled(SoundCategory.ANIMAL, false)
        assertFalse("Выключенная категория ANIMAL должна выключать и запасной синтез", player.animalEnabled)
        manager.setCategoryEnabled(SoundCategory.ANIMAL, true)
        assertTrue("Обратное включение возвращает запасной синтез", player.animalEnabled)
    }

    @Test
    fun sfxToggleKeepsAnimalFallbackIndependent() {
        manager.setCategoryEnabled(SoundCategory.ANIMAL, true)
        manager.setCategoryEnabled(SoundCategory.SFX, false)
        assertTrue("Выключение SFX не должно запрещать звуки животных", player.animalEnabled)
        manager.setCategoryEnabled(SoundCategory.SFX, true)
    }
}
