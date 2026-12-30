package com.franklinharper.wordle.core

import com.franklinharper.wordle.sim.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TripleScanTest {
    private val chantRank =
        "earotilsnucyhdpmgbfkwvzxqj"
            .withIndex()
            .associate { (index, ch) -> ch to index }

    @Test
    fun `a complete miss keeps the tried triples of both windows`() {
        // The MUMMY line's Step 3 state (after RAISE,
        // CLOTH, both all-gray): every triple in both
        // inventories carries a dead letter, so the
        // scan misses — and the outcome still reports
        // what was tried (2026-12-05 review F1).
        val result =
            step3TripleScan(
                candidates = listOf("mummy"),
                seating = emptyMap(),
                openSlots = listOf(0, 1, 2, 3, 4),
                absent =
                setOf(
                    'r',
                    'a',
                    'i',
                    's',
                    'e',
                    'c',
                    'l',
                    'o',
                    't',
                    'h',
                ),
                chantRank = chantRank,
                openings = Player.TRIPLES_OPENINGS,
                endings = Player.TRIPLES_ENDINGS,
            )
        assertNull(result.hit)
        assertEquals(
            listOf(listOf(0, 1, 2), listOf(2, 3, 4)),
            result.tried.map { it.window },
        )
        assertEquals(
            Player.TRIPLES_OPENINGS.size,
            result.tried[0].tried.size,
        )
        assertEquals(
            Player.TRIPLES_ENDINGS.size,
            result.tried[1].tried.size,
        )
        assertTrue(
            result.tried.all { windowTried ->
                windowTried.tried.all { it.dead }
            },
        )
    }

    @Test
    fun `a hit reports the windows tried before it`() {
        // Game #1993's Step 3 state: R, A seated at
        // slots 1–2, the endings window open. TCH is
        // tried and fails before NCH fires on RANCH;
        // the openings window is never entered.
        val candidates = listOf("ranch", "ratty")
        val result =
            step3TripleScan(
                candidates = candidates,
                seating = mapOf(0 to 'r', 1 to 'a'),
                openSlots = listOf(2, 3, 4),
                absent = setOf('i', 's', 'e'),
                chantRank = chantRank,
                openings = Player.TRIPLES_OPENINGS,
                endings = Player.TRIPLES_ENDINGS,
            )
        val hit = requireNotNull(result.hit)
        // The hit is the first ending in inventory order
        // that a candidate carries at the window (TCH is
        // carried by neither), and the word is that
        // ending's only carrier.
        assertEquals(
            Player.TRIPLES_ENDINGS.first { ending ->
                candidates.any { it.endsWith(ending) }
            },
            hit.triple,
        )
        assertEquals(
            candidates.single { it.endsWith(hit.triple) },
            hit.word,
        )
        assertEquals(
            listOf(
                WindowTried(
                    listOf(2, 3, 4),
                    listOf(TriedTriple("tch", dead = false)),
                ),
            ),
            result.tried,
        )
    }
}
