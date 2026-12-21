package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

/**
 * Сторож: в видимых строках (Kotlin UI и HTML/JS WebView-ассетов) не должно быть
 * системных эмодзи.
 *
 * Зачем: эмодзи рисуются разными emoji-шрифтами на Samsung/Xiaomi/Huawei/AOSP, поэтому
 * выглядят по-разному и «не как задумано». В коде и интерфейсе они заменены на рисованные
 * значки (Canvas/Tabler/SVG). Данные (каталоги наград, сиды, формат сохранения) могут
 * хранить эмодзи как строку — их разрешает список [ALLOWED] ниже.
 *
 * Тест ловит случайное возвращение эмодзи в UI-строку: новый экран, копипаста из старого
 * кода, строка в WebView-ассете.
 */
class NoRenderedEmojiTest {

    /** Файлы, где эмодзи — это данные (совместимость сохранений/каталога), а не отрисовка. */
    private val ALLOWED = setOf(
        "app/src/main/java/com/example/data/BlindBox67Catalog.kt",
        "app/src/main/java/com/example/data/GameRepository.kt",
        "app/src/main/java/com/example/data/StickerCatalog.kt",
        "app/src/main/java/com/example/data/local/UnlockedSkinEntity.kt",
        "app/src/main/assets/claw/plush.js"
    )

    private val roots = listOf(File("src/main"), File("app/src/main")).filter { it.isDirectory }
        .ifEmpty { error("Не найдены исходники (рабочая папка теста: ${File(".").absolutePath})") }

    // Эмодзи-диапазоны и конкретные пиктограммы, которые у нас были в UI (⚡☀❄☁✨⭐❤).
    // Типографские символы (★ ✓ ♥ ▲ ◀ ▶ ⇆) намеренно не баним — они остаются как разметка.
    private val emoji = Pattern.compile("[\\x{1F300}-\\x{1FAFF}\\x{2600}\\x{2601}\\x{2602}\\x{26A1}\\x{2728}\\x{2B50}\\x{2764}\\x{1FA99}]")

    /** Путь вида "app/src/main/...": тест может запускаться и из корня, и из папки app. */
    private fun repoPath(file: File): String {
        val p = file.invariantSeparatorsPath
        val marker = "src/main/"
        val i = p.indexOf(marker)
        return if (i >= 0) "app/" + p.substring(i) else p
    }

    private fun scan(file: File, relPath: String): List<String> {
        val hits = ArrayList<String>()
        file.readLines().forEachIndexed { idx, line ->
            val st = line.trim()
            if (st.startsWith("//") || st.startsWith("*") || st.startsWith("/*")) return@forEachIndexed
            if (relPath.endsWith(".kt") && st.contains("import ")) return@forEachIndexed
            if (emoji.matcher(line).find()) hits.add("$relPath:${idx + 1}: ${st.take(110)}")
        }
        return hits
    }

    @Test
    fun noEmojiOutsideDataFiles() {
        val violations = ArrayList<String>()
        var scanned = 0
        for (root in roots) {
            val kt = File(root, "java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            val web = File(root, "assets").walkTopDown().filter { it.isFile && it.extension in setOf("html", "js") }.toList()
            for (f in kt + web) {
                val rel = repoPath(f)
                if (rel in ALLOWED) continue
                scanned++
                violations.addAll(scan(f, rel))
            }
        }
        assertTrue("Не нашли ни одного исходника для проверки", scanned >= 50)
        assertEquals(
            "В UI-строках снова появились системные эмодзи (замените на рисованные значки " +
                "или добавьте файл в ALLOWED, если это данные):\n" + violations.joinToString("\n"),
            emptyList<String>(),
            violations
        )
    }

    @Test
    fun noPictographicInI18nDictionary() {
        val dict = File("app/src/main/res/raw/i18n_en.json").takeIf { it.isFile }
            ?: File("src/main/res/raw/i18n_en.json").takeIf { it.isFile }
            ?: error("i18n_en.json не найден")
        val text = dict.readText(Charsets.UTF_8)
        val m = emoji.matcher(text)
        val found = ArrayList<String>()
        while (m.find()) found.add("U+%04X %s".format(m.group().first().code, m.group()))
        assertTrue("В i18n_en.json снова есть эмодзи: ${found.take(5)}", found.isEmpty())
    }
}
