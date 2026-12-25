package com.franklinharper.wordle

import com.franklinharper.wordle.core.Word
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// house-allow: literal-assertions (the played-word line
// is a data format — rank, bits, remainder — asserted
// exactly)
class RankCommandTest {
    private val pool = listOf("shift", "smith", "swift").map { Word(it) }
    private val allGuesses = listOf("swith", "suits", "smith", "shift", "swift").map { Word(it) }

    @Test
    fun `the opening report names the candidate count and the top split`() {
        val lines = rankLines(emptyList(), top = 5, played = null, pool, allGuesses)
        assertTrue(lines[0].startsWith("Opening position: 3 words can still be the answer"))
        // SHIFT, SMITH, SWIFT and SWITH all split the
        // three candidates; the tie order is total, and
        // the alphabetical candidate leads it.
        assertTrue(lines[2].contains("SHIFT"))
    }

    @Test
    fun `the played word is reported with its rank even outside the printed top`() {
        val lines = rankLines(emptyList(), top = 2, played = "suits", pool, allGuesses)
        assertEquals(
            "Played SUITS: rank 5 of 5 — 0.92 bits, E[remaining] 1.67, worst case 2.",
            lines.last(),
        )
    }

    @Test
    fun `a prefix cuts the candidate set before ranking`() {
        // SMITH's row in game #2015 (S and I green, T
        // yellow, M and H gray) leaves SWIFT alone.
        val lines =
            rankLines(listOf("SMITH:20210"), top = 5, played = null, pool, allGuesses)
        assertTrue(lines[0].contains("1 words can still be the answer"))
    }
}
