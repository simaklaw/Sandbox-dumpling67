package com.example

import com.example.audio.SoundCatalog
import com.example.audio.SoundPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Сторожа каталога звуков: каждый файл, на который ссылается [SoundCatalog], должен лежать в res/raw,
 * а имена «номерных» семейств — идти без дырок.
 *
 * Зачем: SoundManager на отсутствующий файл не падает, он просто молчит. Для детской игры это худший
 * вид поломки — кнопка нажимается, вибрация есть, а звука нет, и заметить это можно только вручную
 * на устройстве. Тест ловит такое на сборке: опечатка в имени файла, удалённый ресурс, дырка
 * в нумерации (код собирает имена как "prefix" + индекс, см. pi_in_/bw_pop_/xyl_ и т.п.).
 */
class SoundCatalogIntegrityTest {

    private val rawDir: File = listOf(File("src/main/res/raw"), File("app/src/main/res/raw"))
        .firstOrNull { it.isDirectory }
        ?: error("res/raw не найден (рабочая папка теста: ${File(".").absolutePath})")

    private val available: Set<String> by lazy {
        rawDir.listFiles().orEmpty().filter { it.extension == "ogg" }.map { it.nameWithoutExtension }.toSet()
    }

    @Test
    fun catalogIsNotEmptyAndNamesAreUnique() {
        assertTrue("Каталог звуков пуст: сломалась загрузка entries", SoundCatalog.entries.size >= 50)
        val names = SoundCatalog.entries.map { it.name.lowercase() }
        val dupes = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertEquals("Дубли имён в каталоге: $dupes", emptySet<String>(), dupes)
    }

    @Test
    fun everyCatalogEntryHasFiles() {
        val empty = SoundCatalog.entries.filter { it.files.isEmpty() }.map { it.name }
        assertEquals("Записи без файлов: $empty", emptyList<String>(), empty)
    }

    @Test
    fun everyCatalogFileExistsInResRaw() {
        val missing = SoundCatalog.entries.flatMap { entry ->
            entry.files.filter { it.lowercase() !in available }.map { "${entry.name} -> $it" }
        }
        assertEquals("В каталоге есть файлы, которых нет в res/raw: $missing", emptyList<String>(), missing)
    }

    @Test
    fun allAliasesResolveToRealEntries() {
        // Старые имена шагов 1–8: код игр всё ещё зовёт их, SoundCatalog.find() переводит на новые записи.
        val aliases = listOf(
            "click", "transition", "boing", "squeak", "clunk", "bell",
            "splash", "success", "sparkle", "magic", "refuse", "balloon"
        )
        for (alias in aliases) {
            val entry = SoundCatalog.find(alias)
            assertNotNull("Алиас «$alias» никуда не ведёт — игра будет молчать", entry)
            assertTrue("Алиас «$alias» ведёт в запись без файлов", entry!!.files.isNotEmpty())
            val missing = entry.files.filter { it.lowercase() !in available }
            assertEquals("Алиас «$alias» ведёт на отсутствующие файлы: $missing", emptyList<String>(), missing)
        }
    }

    @Test
    fun criticalSoundsArePresent() {
        val critical = SoundCatalog.entries.filter { it.priority == SoundPriority.P1_CRITICAL }
        assertTrue("Критичных (P1) записей подозрительно мало: ${critical.size}", critical.size >= 10)
        val broken = critical.filter { e -> e.files.any { it.lowercase() !in available } }.map { it.name }
        assertEquals("Критичные звуки без файлов: $broken", emptyList<String>(), broken)
    }

    @Test
    fun numberedFamiliesHaveNoHoles() {
        // Код собирает имена как "prefix" + (1..N), поэтому пропуск в нумерации = тишина в игре.
        val families = listOf(
            "pi_in_", "pi_out_", "pet_crunch_", "pet_munch_", "pet_mouse_",
            "sand_press_", "sand_scrape_", "bw_pop_", "pin_candy", "pin_whack",
            "rain_drop", "sm3_pet", "xyl_", "harp_", "bead_", "fx_it_drp_", "fx_it_dst_"
        )
        for (family in families) {
            val numbers = available.mapNotNull { name ->
                if (!name.startsWith(family)) null else name.removePrefix(family).toIntOrNull()
            }.sorted()
            assertTrue("Семейство «$family» не нашлось в res/raw", numbers.isNotEmpty())
            assertEquals(
                "Дырка в нумерации «$family»: $numbers",
                (1..numbers.max()).toList(),
                numbers
            )
        }
    }

    @Test
    fun everyEnglishTwinOfCatalogVoiceExists() {
        // Озвучка переключается суффиксом _en — для записей каталога копия обязана быть на месте.
        val voiceLike = SoundCatalog.entries.filter { entry ->
            entry.files.any { f ->
                val n = f.lowercase()
                Regex("""(voice_|praise_|peekaboo_|yum_voice|phone_hi_).+""").matches(n)
            }
        }
        assertTrue("Не нашли озвученных записей в каталоге: изменился шаблон имени?", voiceLike.isNotEmpty())
        val missing = voiceLike.flatMap { entry ->
            entry.files.filter { f -> !f.lowercase().endsWith("_en") && "${f.lowercase()}_en" !in available }
                .map { "${entry.name} -> $it" }
        }
        assertEquals("Нет _en-копии для: $missing", emptyList<String>(), missing)
    }
}
