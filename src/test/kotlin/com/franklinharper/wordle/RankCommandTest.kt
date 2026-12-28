package com.franklinharper.wordle

import com.franklinharper.wordle.core.ExactValuer
import com.franklinharper.wordle.core.Word
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// house-allow: literal-assertions (the played-word line
// is a data format — rank, expected guesses, bits,
// remainder — asserted exactly)
class RankCommandTest {
    private val pool = listOf("shift", "smith", "swift").map { Word(it) }
    private val allGuesses = listOf("swith", "suits", "smith", "shift", "swift").map { Word(it) }
    private val valuer = ExactValuer(allGuesses)

    @Test
    fun `the opening report names the candidate count and the top split`() {
        val lines = rankLines(emptyList(), top = 5, played = null, pool, allGuesses, valuer::value)
        assertTrue(lines[0].startsWith("Opening position: 3 candidates remain"))
        // SHIFT, SMITH and SWIFT all split the three
        // candidates at the same price; the tie order
        // is total, and the alphabetical candidate
        // leads it.
        assertTrue(lines[2].contains("SHIFT"))
    }

    @Test
    fun `the played word is reported with its rank even outside the printed top`() {
        val lines = rankLines(emptyList(), top = 2, played = "suits", pool, allGuesses, valuer::value)
        assertEquals(
            "Played SUITS: rank 5 of 5 — 2.33 guesses expected, 0.92 bits, E[remaining] 1.67, worst case 2.",
            lines.last(),
        )
    }

    @Test
    fun `a legal probe that cannot be the answer still ranks`() {
        // After SMITH:20210 the board bars T from slot 4
        // and kills H, so SWITH could never be the answer
        // — but it replays both greens and the floater T,
        // so it is a legal guess and ranks. SWISS drops
        // the floater T entirely: not a legal guess.
        val probe =
            rankLines(listOf("SMITH:20210"), top = 5, played = "swith", pool, allGuesses, valuer::value)
        assertTrue(probe.last().startsWith("Played SWITH: rank"))
        val illegal =
            rankLines(listOf("SMITH:20210"), top = 5, played = "swiss", pool, allGuesses, valuer::value)
        assertTrue(illegal.last().contains("SWISS"))
        assertTrue(illegal.last().contains("not a legal guess"))
    }

    @Test
    fun `with two candidates standing the candidates lead on price and the probe still ranks`() {
        // SUITS:20210 leaves SHIFT and SWIFT. The score
        // prices the win, so both candidates (1.5
        // guesses each) lead the field on price alone —
        // no field restriction — and a probe given via
        // --played reports its rank like any other word.
        val lines =
            rankLines(listOf("SUITS:20210"), top = 5, played = "swith", pool, allGuesses, valuer::value)
        assertTrue(lines[0].contains("2 candidates remain"))
        assertTrue(lines[2].contains("SHIFT"))
        assertTrue(lines[3].contains("SWIFT"))
        assertTrue(lines.last().startsWith("Played SWITH: rank"))
        assertFalse(lines.last().contains("not ranked"))
    }

    @Test
    fun `a prefix cuts the candidate set before ranking`() {
        // SMITH's row in game #2015 (S and I green, T
        // yellow, M and H gray) leaves SWIFT alone.
        val lines =
            rankLines(listOf("SMITH:20210"), top = 5, played = null, pool, allGuesses, valuer::value)
        assertTrue(lines[0].contains("1 candidates remain"))
    }
}
