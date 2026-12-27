package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.log2

/**
 * The entropy ranking behind the rank command: the
 * "best words that could have been played" list an
 * analysis quotes. The worked set is the three answers
 * left by game #2015's second row — SHIFT, SMITH,
 * SWIFT — where a guess that splits all three carries
 * the maximum log2(3) bits.
 */
// house-allow: literal-assertions (the entropy of a
// named split is a computed constant, asserted exactly)
class RankGuessesTest {
    private val candidates = listOf("shift", "smith", "swift").map { Word(it) }

    @Test
    fun `a guess splitting every candidate carries log2 of the set size`() {
        val ranked =
            rankGuesses(
                candidates,
                listOf(Word("suits"), Word("smith")),
                topN = 2,
            )
        assertEquals(Word("smith"), ranked[0].word)
        assertEquals(log2(3.0), ranked[0].info, 1e-9)
        assertTrue(ranked[0].isCandidate)
    }

    @Test
    fun `a guess merging two candidates scores below the split`() {
        val ranked =
            rankGuesses(
                candidates,
                listOf(Word("suits"), Word("smith")),
                topN = 2,
            )
        // SUITS gives SHIFT and SWIFT the same row, so
        // its split is {SHIFT, SWIFT} + {SMITH}.
        assertEquals(Word("suits"), ranked[1].word)
        assertEquals(0.9182958340544896, ranked[1].info, 1e-9)
        assertFalse(ranked[1].isCandidate)
    }

    @Test
    fun `on an information tie a possible answer outranks a probe`() {
        val two = listOf(Word("smith"), Word("swift"))
        val ranked =
            rankGuesses(
                two,
                listOf(Word("swith"), Word("smith")),
                topN = 2,
            )
        // SWITH splits the pair just as SMITH does; the
        // tie breaks toward the word that can win.
        assertEquals(1.0, ranked[0].info, 1e-9)
        assertEquals(Word("smith"), ranked[0].word)
        assertEquals(Word("swith"), ranked[1].word)
    }

    @Test
    fun `progress fires at the interval with the running total`() {
        // 600 guesses cross the 500 progress interval
        // once: the callback must report (500, 600).
        val calls = mutableListOf<Pair<Int, Int>>()
        rankGuesses(
            candidates,
            List(600) { Word("crane") },
            topN = 1,
        ) { done, total -> calls += done to total }
        assertEquals(listOf(500 to 600), calls)
    }

    @Test
    fun `the ranking is deterministic`() {
        val pool = listOf("swith", "suits", "smith", "shift", "swift").map { Word(it) }
        assertEquals(
            rankGuesses(candidates, pool, topN = 5),
            rankGuesses(candidates, pool, topN = 5),
        )
    }
}
