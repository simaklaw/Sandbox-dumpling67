package com.example

import com.example.shared.ClawCollection
import com.example.shared.ClawPlush
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClawCollectionTest {
    @Test
    fun parseAndRoundTrip() {
        val (plush, total) = ClawCollection.parse("pig|🐷|Поросёнок Хрюша|18")!!
        assertEquals(ClawPlush("pig", "🐷", "Поросёнок Хрюша"), plush)
        assertEquals(18, total)
        assertEquals(plush, ClawCollection.decode(ClawCollection.encode(plush)))
    }

    @Test
    fun brokenMessagesAreIgnored() {
        assertNull(ClawCollection.parse("pig|🐷"))
        assertNull(ClawCollection.parse("|🐷|x|18"))
        assertNull(ClawCollection.parse("pig|🐷|x|много"))
    }
}
