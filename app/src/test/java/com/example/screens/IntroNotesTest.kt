package com.example.screens

import org.junit.Assert.*
import org.junit.Test

class IntroNotesTest {
    @Test fun tapsShareCooldownWithoutExtendingIt() {
        val notes = IntroNotes()
        assertEquals("rb_red", notes.tap(0, 0))
        assertNull(notes.tap(null, 80))
        assertNull(notes.tap(2, 159))
        assertEquals("rb_blue", notes.tap(2, 160))
        assertEquals("pop", notes.tap(null, 320))
    }

    @Test fun fourDifferentNotesAndFreshStateOnReentry() {
        val notes = IntroNotes()
        assertEquals(4, (0..3).mapNotNull { notes.tap(it, it * 200L) }.distinct().size)
        assertNotNull(IntroNotes().tap(0, 601))
    }
}
