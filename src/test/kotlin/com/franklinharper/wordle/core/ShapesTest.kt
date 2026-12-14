package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// house-allow: literal-assertions (a word's shape string is a
// data format — the shape alphabet itself — asserted exactly)
class ShapesTest {
    private fun shape(word: String): String = shapeOf(Word(word))

    @Test
    fun `RENAL is CVCVC`() {
        assertEquals("CVCVC", shape("renal"))
    }

    @Test
    fun `a final Y is its own class`() {
        assertEquals("CVCCY", shape("rally"))
    }

    @Test
    fun `a non-final Y counts as a consonant`() {
        assertEquals("CVCVV", shape("yahoo"))
    }

    @Test
    fun `READY is CVVCY`() {
        assertEquals("CVVCY", shape("ready"))
    }

    @Test
    fun `census orders by count then shape`() {
        val words =
            listOf("renal", "recap", "ready", "reeaf", "repay")
                .map { Word(it) }
        assertEquals(
            listOf(
                "CVCVC" to 2,
                "CVCVY" to 1,
                "CVVCY" to 1,
                "CVVVC" to 1,
            ),
            shapeCensus(words),
        )
    }
}
