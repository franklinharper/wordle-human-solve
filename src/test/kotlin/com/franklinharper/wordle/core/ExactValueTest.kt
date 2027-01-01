package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The exact cell prices behind the rank command's
 * expected-guesses score. The worked sets are small
 * enough to price by hand: a pair costs 1.5 (play one,
 * the other if it misses), and the SHIFT/SMITH/SWIFT
 * triple costs 5/3 (a member splits all three, so a
 * third of the time it wins at once and otherwise one
 * more guess settles it).
 */
// house-allow: literal-assertions (an expected-guess
// value of a named set is a computed constant,
// asserted exactly)
class ExactValueTest {
    private val guesses =
        listOf("shift", "smith", "swift", "suits", "swith").map { Word(it) }

    @Test
    fun `a known word costs exactly its guess`() {
        val valuer = ExactValuer(guesses)
        assertEquals(1.0, valuer.value(listOf(Word("swift"))), 1e-9)
    }

    @Test
    fun `a pair costs one and a half guesses`() {
        val valuer = ExactValuer(guesses)
        assertEquals(
            1.5,
            valuer.value(listOf(Word("smith"), Word("swift"))),
            1e-9,
        )
    }

    @Test
    fun `the triple costs five thirds`() {
        val valuer = ExactValuer(guesses)
        assertEquals(
            5.0 / 3.0,
            valuer.value(
                listOf(Word("shift"), Word("smith"), Word("swift")),
            ),
            1e-9,
        )
    }

    @Test
    fun `a probe that merges the whole set is never priced`() {
        // SUITS answers SHIFT and SWIFT identically, so
        // pricing it would recurse into the pair itself;
        // the pair still prices at 1.5 via its members.
        val valuer = ExactValuer(guesses)
        assertEquals(
            1.5,
            valuer.value(listOf(Word("shift"), Word("swift"))),
            1e-9,
        )
    }

    @Test
    fun `computed values land in the store and are reused`() {
        val store = RecordingStore()
        val valuer = ExactValuer(guesses, store)
        val triple = listOf(Word("shift"), Word("smith"), Word("swift"))
        val first = valuer.value(triple)
        assertTrue(store.get(triple.sortedBy { it.value }) != null)
        assertTrue(store.puts.isNotEmpty())
        val putCount = store.puts.size
        val second = ExactValuer(guesses, store).value(triple)
        assertEquals(first, second, 1e-9)
        assertEquals(putCount, store.puts.size)
    }

    /** An in-memory store that records what was put to it. */
    private class RecordingStore : ExactValueStore {
        private val delegate = InMemoryExactValueStore()
        val puts = mutableListOf<List<Word>>()

        override fun get(key: List<Word>): Double? = delegate.get(key)

        override fun put(
            key: List<Word>,
            value: Double,
        ) {
            puts += key
            delegate.put(key, value)
        }
    }
}
