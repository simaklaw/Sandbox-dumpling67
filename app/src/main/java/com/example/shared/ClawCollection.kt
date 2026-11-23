package com.example.shared

import android.content.Context

/** Плюшевая коллекция «Хваталки»: игра (WebView) сообщает о каждом выигрыше, «Моё» показывает альбом. */
data class ClawPlush(val id: String, val emoji: String, val name: String)

data class ClawAlbum(val plushes: List<ClawPlush>, val total: Int)

object ClawCollection {
    private const val PREFS = "playground_prefs"
    private const val KEY_SET = "claw_collection"
    private const val KEY_TOTAL = "claw_collection_total"

    /** Значение из JS: «id|emoji|name|total»; null — если сообщение повреждено. */
    internal fun parse(value: String): Pair<ClawPlush, Int>? {
        val p = value.split("|")
        if (p.size < 4 || p[0].isBlank()) return null
        val total = p[3].toIntOrNull() ?: return null
        return ClawPlush(p[0], p[1], p[2]) to total
    }

    internal fun encode(plush: ClawPlush) = "${plush.id}|${plush.emoji}|${plush.name}"

    internal fun decode(s: String): ClawPlush? {
        val p = s.split("|", limit = 3)
        return if (p.size == 3 && p[0].isNotBlank()) ClawPlush(p[0], p[1], p[2]) else null
    }

    /** Записать выигрыш (повторный — ничего не меняет). Сбой хранилища не роняет игру. */
    fun record(context: Context, value: String) {
        val (plush, total) = parse(value) ?: return
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val set = prefs.getStringSet(KEY_SET, emptySet()).orEmpty().toMutableSet()
            set.add(encode(plush))
            prefs.edit().putStringSet(KEY_SET, set).putInt(KEY_TOTAL, total).apply()
        } catch (_: Exception) {
            // best-effort: альбом не важнее игры
        }
    }

    fun load(context: Context): ClawAlbum = try {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = prefs.getStringSet(KEY_SET, emptySet()).orEmpty().mapNotNull { decode(it) }.sortedBy { it.id }
        ClawAlbum(list, prefs.getInt(KEY_TOTAL, 0).coerceAtLeast(list.size))
    } catch (_: Exception) {
        ClawAlbum(emptyList(), 0)
    }
}
