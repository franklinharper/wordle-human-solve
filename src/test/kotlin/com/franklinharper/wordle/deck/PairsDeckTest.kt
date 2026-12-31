package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.RepoRoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PairsDeckTest {
    private val repoRoot = RepoRoot.resolve()
    private val notes by lazy { PairsDeck.build(repoRoot) }

    @Test
    fun buildsTheExpectedCards() {
        assertEquals(PairsDeck.EXPECTED_COUNT, notes.size)
        assertEquals(
            PairsDeck.GROUPS.map { it.role }.toSet() + "pairs:full",
            notes.map { it.role }.toSet(),
        )
    }

    @Test
    fun fullCardCarriesEveryWord() {
        // The full-list card's back contains every
        // group's words — the whole memorised list on
        // one card.
        val full = notes.single { it.role == "pairs:full" }
        for (group in PairsDeck.GROUPS) {
            for (word in group.words) {
                assertTrue(
                    full.back.contains(word.uppercase()),
                    "full card is missing $word",
                )
            }
        }
    }

    @Test
    fun groupCardsCarryTheirOwnWords() {
        for (group in PairsDeck.GROUPS) {
            val note = notes.single { it.role == group.role }
            for (word in group.words) {
                assertTrue(
                    note.back.contains(word.uppercase()),
                    "${group.role} is missing $word",
                )
            }
        }
    }
}
