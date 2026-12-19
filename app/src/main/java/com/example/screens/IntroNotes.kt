package com.example.screens

/** One shared gate for all decorative sounds; never delays or queues a tap. */
internal class IntroNotes {
    private var lastMs: Long? = null
    private val notes = listOf("rb_red", "rb_yellow", "rb_blue", "rb_purple")

    fun tap(actor: Int?, nowMs: Long): String? {
        val previous = lastMs
        if (previous != null && nowMs - previous < 160L) return null
        val note = if (actor == null) "pop" else notes.getOrNull(actor) ?: return null
        lastMs = nowMs
        return note
    }
}
