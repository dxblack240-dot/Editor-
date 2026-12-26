package com.contoh.editor.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiAiServiceTest {

    @Test
    fun generateLocalScript_returnsFourLinesForEveryTone() {
        AiTone.entries.forEach { tone ->
            val lines = GeminiAiService.generateLocalScript("Kopi Susu", tone)
            assertEquals(4, lines.size)
            assertTrue(lines.all { it.isNotBlank() })
        }
    }

    @Test
    fun buildTimedCaptions_spreadsAcrossDurationWithoutOverlap() {
        val lines = listOf("Satu", "Dua", "Tiga", "Empat")
        val items = GeminiAiService.buildTimedCaptions(lines, totalDurationMs = 12_000L)
        assertEquals(4, items.size)
        assertEquals(0L, items[0].startMs)
        assertTrue(items[1].startMs >= items[0].startMs + items[0].durationMs)
    }

    @Test
    fun enhanceToViralHook_addsStopPrefixToFirstLine() {
        val enhanced = GeminiAiService.enhanceToViralHook("Coba cara ini", index = 0)
        assertTrue(enhanced.startsWith("STOP!"))
        assertTrue(enhanced.endsWith("!"))
    }
}
