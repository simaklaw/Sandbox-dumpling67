package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProgressReset
import com.example.data.local.AppDatabase
import com.example.data.local.RunnerHighScoreEntity
import com.example.data.local.UnlockedSkinEntity
import com.example.model.GameState
import com.example.data.GameRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * «Родителям → Сбросить прогресс» должен возвращать игру к первому запуску целиком,
 * а не только сбрасывать монетки: раньше рекорды, коллекции, домик монстриков и альбом
 * плюшей оставались, и кнопка выглядела сломанной.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProgressResetTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearAll() {
        for (name in ProgressReset.GAME_PREFS_FILES + listOf(ProgressReset.PLAYGROUND_PREFS, "pelmeshki_67_prefs", "monetization_prefs", "ads_prefs")) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun prefsProgressIsClearedButSettingsSurvive() {
        val pg = context.getSharedPreferences(ProgressReset.PLAYGROUND_PREFS, Context.MODE_PRIVATE)
        pg.edit()
            // прогресс
            .putInt("mr_best", 999)
            .putInt("mb_wallet", 777)
            .putString("claw_collection", "cat|🐱|Котик|24")
            .putString("puzik_costume", "CROWN")
            .putInt("zr_stars_0", 3)
            .putString("sg_best_1", "123")
            .putInt("sorter_level_2", 9)
            // настройки
            .putBoolean("pref_music_enabled", false)
            .putBoolean("pref_vibration", false)
            .putString("pref_lang", "en")
            .putBoolean("first_launch_step1", false)
            .commit()
        context.getSharedPreferences("birdfly_prefs", Context.MODE_PRIVATE)
            .edit().putInt("bf_best", 42).commit()
        context.getSharedPreferences("monetization_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("full_access", true).commit()

        ProgressReset.resetGamePrefs(context)

        // Прогресс ушёл
        for (key in listOf("mr_best", "mb_wallet", "claw_collection", "puzik_costume", "zr_stars_0", "sg_best_1", "sorter_level_2")) {
            assertFalse("Прогресс-ключ $key должен быть очищен", pg.contains(key))
        }
        assertTrue("Файл комнаты birdfly_prefs должен очищаться", context.getSharedPreferences("birdfly_prefs", Context.MODE_PRIVATE).all.isEmpty())

        // Настройки и чужие хранилища на месте
        assertFalse("Настройка звука должна уцелеть", pg.getBoolean("pref_music_enabled", true))
        assertFalse("Настройка вибрации должна уцелеть", pg.getBoolean("pref_vibration", true))
        assertEquals("Язык должен уцелеть", "en", pg.getString("pref_lang", "ru"))
        assertFalse("Первый запуск — не прогресс", pg.getBoolean("first_launch_step1", true))
        assertTrue("Покупки не сбрасываются", context.getSharedPreferences("monetization_prefs", Context.MODE_PRIVATE).getBoolean("full_access", false))
    }

    @Test
    fun repositoryResetClearsRoomProgressAndKeepsStarter() = runBlocking {
        val repo = GameRepository(context)
        val db = AppDatabase.getInstance(context)

        // Накапливаем прогресс
        db.runnerHighScoreDao().insertScore(RunnerHighScoreEntity(distance = 500, coins = 300, dumplings = 1, enemiesSmashed = 1, locationName = "Кухня"))
        db.unlockedSkinDao().insertOrUpdate(
            UnlockedSkinEntity(skinId = "extra_skin", skinName = "Тест", variantNumber = 7, rarity = "Редкий")
        )
        db.stickerDao().unlockSticker("stk_first_step", 1L)
        db.playerInventoryDao().insertOrUpdate(
            com.example.data.local.PlayerInventoryEntity(itemId = "item_1", category = "RELIC", name = "Предмет")
        )

        repo.resetProgress()

        // Room-очистка идёт в ioScope — ждём, пока всё очистится и заново посеются стартовые записи
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            val scores = db.runnerHighScoreDao().getTopScores().firstSync()
            val stickers = db.stickerDao().getAllStickersList()
            val extraSkin = db.unlockedSkinDao().getSkinById("extra_skin")
            val starterSkin = db.unlockedSkinDao().getSkinById("pelmen_skin_01")
            val starterVariant = db.pelmenVariantDao().getVariantSync("pelmen_six")
            val item = db.playerInventoryDao().getItemById("item_1")
            if (scores.isEmpty() && stickers.none { it.isUnlocked } && extraSkin == null &&
                starterSkin != null && starterVariant != null && item == null
            ) break
            Thread.sleep(50)
        }

        assertTrue("Рекорды должны очиститься", db.runnerHighScoreDao().getTopScores().firstSync().isEmpty())
        assertNull("Лишний скин должен исчезнуть", db.unlockedSkinDao().getSkinById("extra_skin"))
        assertNotNull("Стартовый скин должен остаться", db.unlockedSkinDao().getSkinById("pelmen_skin_01"))
        assertNotNull("Стартовый пельмень должен остаться", db.pelmenVariantDao().getVariantSync("pelmen_six"))
        assertTrue("Наклейки должны снова быть закрыты", db.stickerDao().getAllStickersList().none { it.isUnlocked })
        assertTrue("Инвентарь должен очиститься", db.playerInventoryDao().getItemById("item_1") == null)

        val state = repo.gameState.value
        assertEquals("Монетки — к старту", 150, state.coins)
        assertEquals("Очки пельменей — к старту", 20, state.pelmenPoints)
        assertEquals("Рекорд забега сброшен", 0, state.runnerHighScore)
    }
}

/** Первое значение Flow синхронно (для проверок в тесте). */
private fun <T> kotlinx.coroutines.flow.Flow<T>.firstSync(): T =
    kotlinx.coroutines.runBlocking { first() }
