package com.example

import com.example.screens.INTRO_BUTTON_AT
import com.example.screens.INTRO_ENTER_LOGO
import com.example.screens.INTRO_FADE
import com.example.screens.INTRO_IDLE_END
import com.example.screens.introFade
import com.example.shared.CustomVoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CustomVoicesTest {
    private val rawDir: File = listOf(File("src/main/res/raw"), File("app/src/main/res/raw"))
        .firstOrNull { it.isDirectory } ?: error("res/raw не найден")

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
    fun introTimelineIsOrderedAndShort() {
        assertTrue("логотип падает раньше, чем появляется кнопка", INTRO_ENTER_LOGO < INTRO_BUTTON_AT)
        assertTrue("кнопка «играть» появляется быстро", INTRO_BUTTON_AT <= 3f)
        assertTrue("без касаний заставка гаснет не дольше чем через 12 с", INTRO_IDLE_END <= 12f)
        assertEquals(1f, introFade(0f), 0f)
        assertEquals(0f, introFade(INTRO_FADE), 0f)
    }

    @Test
    fun replacedSoundsStayShort() {
        // Частые звуки (клик, пинбол, чпоки) не длиннее 0,6 с — правило CLAUDE.md
        for (n in listOf("tap", "wall", "flip", "bumper", "spawn", "pickup", "snap_in", "thud", "poke")) {
            val f = File(rawDir, "$n.ogg")
            assertTrue("$n.ogg пропал", f.isFile)
            assertTrue("$n.ogg слишком большой для короткого звука: ${f.length()}", f.length() < 20_000)
        }
    }
}
