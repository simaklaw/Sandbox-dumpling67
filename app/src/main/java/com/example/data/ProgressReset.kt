package com.example.data

import android.content.Context

/**
 * Полный сброс детского прогресса («Родителям → Сбросить прогресс»).
 *
 * «Прогресс» — это монетки, уровни, коллекции, награды, рекорды и открытые комнаты.
 * «Настройки» (звук, язык, вибрация, защита от выхода, реклама, покупки) и записи
 * голосов родителей сбросом не затрагиваются — иначе одна кнопка ломала бы то,
 * что взрослые настроили под себя.
 *
 * Почему списком, а не «удалить всё»: в playground_prefs лежат и настройки (pref_*),
 * и прогресс. Безопаснее сохранять известные настройки (префикс в [KEEP_PREFIXES]),
 * а весь остальной мусор в этом файле считать прогрессом — новые игры с их ключами
 * (`sg_best_*`, `zr_stars_*`, `sorter_level_*`, `claw_collection`, `claw_collection_total`,
 * `mb_wallet`, `mr_best`, `puzik_costume`, …) тогда попадают в сброс автоматически.
 */
object ProgressReset {

    const val PLAYGROUND_PREFS = "playground_prefs"

    /** Префиксы ключей playground_prefs, которые НЕ являются прогрессом и переживают сброс. */
    private val KEEP_PREFIXES = listOf("pref_", "first_launch_")

    /**
     * Отдельные файлы настроек игр: в них только рекорды, уровни и профили конкретных комнат.
     * Специально НЕТ: playground_prefs (смешанный), pelmeshki_67_prefs (GameState + настройки),
     * monetization_prefs, ads_prefs, i18n (язык), а также filesDir/voices (записи родителей).
     */
    val GAME_PREFS_FILES = listOf(
        "birdfly_prefs",
        "blockpuzzle_prefs",
        "chest_prefs",
        "cook_prefs",
        "cradle_prefs",
        "carwash_prefs",
        "jetbot_prefs",
        "laundry_prefs",
        "petyard_prefs",
        "sandbox_prefs",
        "shop_prefs",
        "weather_prefs",
        "pinball_prefs",
        "kastrulya_prefs"
    )

    /** Ключ playground_prefs относится к настройкам (а не к прогрессу) и должен уцелеть. */
    fun isSettingKey(key: String): Boolean = KEEP_PREFIXES.any { key.startsWith(it) }

    /** Чистит прогресс в SharedPreferences. Room-прогресс чистит [GameRepository.resetProgress]. */
    fun resetGamePrefs(context: Context) {
        val app = context.applicationContext
        for (file in GAME_PREFS_FILES) {
            try {
                app.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().apply()
            } catch (e: Exception) {
                android.util.Log.w("ProgressReset", "Не удалось очистить $file", e)
            }
        }
        try {
            val pg = app.getSharedPreferences(PLAYGROUND_PREFS, Context.MODE_PRIVATE)
            val victims = pg.all.keys.filterNot { isSettingKey(it) }
            if (victims.isNotEmpty()) {
                val editor = pg.edit()
                for (key in victims) editor.remove(key)
                editor.apply()
            }
        } catch (e: Exception) {
            android.util.Log.w("ProgressReset", "Не удалось очистить $PLAYGROUND_PREFS", e)
        }
    }
}
