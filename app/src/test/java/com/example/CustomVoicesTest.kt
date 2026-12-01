package com.example

import com.example.screens.INTRO_ASSEMBLY
import com.example.screens.INTRO_BURST
import com.example.screens.INTRO_FINAL
import com.example.screens.INTRO_SWIRL_START
import com.example.screens.INTRO_TOTAL
import com.example.shared.CustomVoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CustomVoicesTest {
    private val rawDir: File = listOf(File("src/main/res/raw"), File("app/src/main/res/raw"))
        .firstOrNull { it.isDirectory } ?: error("res/raw не найден")
    private val assetsDir: File = listOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull { it.isDirectory } ?: error("assets не найден")

    @Test
    fun essentialKeysAreRealPhrasesWithBuiltInSound() {
        val all = CustomVoices.allPhrases.map { it.key }.toSet()
        assertEquals("главных фраз должно быть 8", 8, CustomVoices.essentialKeys.size)
        for (k in CustomVoices.essentialKeys) {
            assertTrue("«$k» нет в списке фраз", k in all)
            assertTrue("нет встроенного звука $k.ogg", File(rawDir, "$k.ogg").isFile)
        }
    }

    @Test
    fun phraseKeysAreUnique() {
        val keys = CustomVoices.allPhrases.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun introTimelineMatchesTheFourStoryboardPhases() {
        assertEquals("магическая фаза начинается на 2,0 с", 2.0f, INTRO_SWIRL_START, 0f)
        assertTrue("всплеск происходит внутри второй фазы", INTRO_BURST > INTRO_SWIRL_START && INTRO_BURST < INTRO_ASSEMBLY)
        assertEquals("прыжок и появление логотипа начинаются на 3,2 с", 3.2f, INTRO_ASSEMBLY, 0f)
        assertEquals("финальная композиция начинается на 4,5 с", 4.5f, INTRO_FINAL, 0f)
        assertEquals("интро длится ровно 6 секунд", 6.0f, INTRO_TOTAL, 0f)
        assertEquals("финальный экран виден 1,5 секунды", 1.5f, INTRO_TOTAL - INTRO_FINAL, 0f)
    }

    @Test
    fun introLoadsEveryRequiredModelAndOnlyLocalThreeJsResources() {
        val intro = File(assetsDir, "intro")
        val expected = listOf(
            "index.html", "scene.js", "GLTFLoader.js", "BufferGeometryUtils.js",
            "models/puzik.glb", "models/teddy.glb", "models/pelmen.glb",
            "models/room.glb", "models/logo.glb", "models/backdrop.glb",
            "vfx/vfx-sheet.png", "ASSET_ROUTING.md"
        )
        expected.forEach { path -> assertTrue("нет локального ресурса intro/$path", File(intro, path).isFile) }
        assertTrue("нет локального Three.js", File(assetsDir, "claw/three.module.min.js").isFile)
        val scene = File(intro, "scene.js").readText()
        listOf("puzik.glb", "teddy.glb", "pelmen.glb", "room.glb", "logo.glb", "backdrop.glb").forEach {
            assertTrue("сцена не загружает $it", scene.contains(it))
        }
        assertFalse("заставка не должна подменять Пузика старым ассетом", scene.contains("alien3d"))
        assertFalse("модули сцены не должны обращаться во внешнюю сеть", scene.contains("https://") || scene.contains("http://"))
    }

    @Test
    fun replacedSoundsStayShort() {
        for (n in listOf("tap", "wall", "flip", "bumper", "spawn", "pickup", "snap_in", "thud", "poke")) {
            val f = File(rawDir, "$n.ogg")
            assertTrue("$n.ogg пропал", f.isFile)
            assertTrue("$n.ogg слишком большой для короткого звука: ${f.length()}", f.length() < 20_000)
        }
    }
}
