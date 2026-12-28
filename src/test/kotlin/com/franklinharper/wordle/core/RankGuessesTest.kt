package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.log2

/**
 * The expected-guesses ranking behind the rank
 * command: the "best words that could have been
 * played" list an analysis quotes. The worked set is
 * the three answers left by game #2015's second row —
 * SHIFT, SMITH, SWIFT — priced by hand: a member that
 * splits all three costs 5/3 guesses in expectation
 * (it wins a third of the time and otherwise leaves a
 * single word), while SUITS, which merges SHIFT and
 * SWIFT, costs 7/3.
 */
// house-allow: literal-assertions (the entropy and the
// expected guesses of a named split are computed
// constants, asserted exactly)
class RankGuessesTest {
    private val candidates = listOf("shift", "smith", "swift").map { Word(it) }
    private val valuer =
        ExactValuer(
            listOf("shift", "smith", "swift", "suits", "swith").map { Word(it) },
        )

    @Test
    fun `a guess splitting every candidate carries log2 of the set size`() {
        val ranked =
            rankGuesses(
                candidates,
                listOf(Word("suits"), Word("smith")),
                topN = 2,
                cellCost = valuer::value,
            )
        assertEquals(Word("smith"), ranked[0].word)
        assertEquals(log2(3.0), ranked[0].info, 1e-9)
        assertEquals(5.0 / 3.0, ranked[0].expectedGuesses, 1e-9)
        assertTrue(ranked[0].isCandidate)
    }

    @Test
    fun `a guess merging two candidates scores below the split`() {
        val ranked =
            rankGuesses(
                candidates,
                listOf(Word("suits"), Word("smith")),
                topN = 2,
                cellCost = valuer::value,
            )
        // SUITS gives SHIFT and SWIFT the same row, so
        // its split is {SHIFT, SWIFT} + {SMITH}.
        assertEquals(Word("suits"), ranked[1].word)
        assertEquals(0.9182958340544896, ranked[1].info, 1e-9)
        assertEquals(7.0 / 3.0, ranked[1].expectedGuesses, 1e-9)
        assertFalse(ranked[1].isCandidate)
    }

    @Test
    fun `with equal information a possible answer beats a probe on price`() {
        val two = listOf(Word("smith"), Word("swift"))
        val ranked =
            rankGuesses(
                two,
                listOf(Word("swith"), Word("smith")),
                topN = 2,
                cellCost = valuer::value,
            )
        // SWITH splits the pair just as SMITH does —
        // the same one bit — but SMITH can win on the
        // spot and SWITH cannot, so SMITH prices at
        // 1.5 guesses against SWITH's 2.0.
        assertEquals(1.0, ranked[0].info, 1e-9)
        assertEquals(Word("smith"), ranked[0].word)
        assertEquals(1.5, ranked[0].expectedGuesses, 1e-9)
        assertEquals(Word("swith"), ranked[1].word)
        assertEquals(2.0, ranked[1].expectedGuesses, 1e-9)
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
            cellCost = { 1.0 },
        ) { done, total -> calls += done to total }
        assertEquals(listOf(500 to 600), calls)
    }

    @Test
    fun `the ranking is deterministic`() {
        val pool = listOf("swith", "suits", "smith", "shift", "swift").map { Word(it) }
        assertEquals(
            rankGuesses(candidates, pool, topN = 5, cellCost = valuer::value),
            rankGuesses(candidates, pool, topN = 5, cellCost = valuer::value),
        )
    }
}
