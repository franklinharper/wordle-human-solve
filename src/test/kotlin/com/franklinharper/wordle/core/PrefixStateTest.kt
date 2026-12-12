package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PrefixStateTest {
    // The 2026-12-01 SAUCE board, rows as sampled.
    private val guesses =
        listOf(
            Word("raise"),
            Word("haste"),
            Word("sable"),
            Word("sasse"),
        )
    private val rows =
        listOf(
            listOf(
                Tile.GRAY,
                Tile.GREEN,
                Tile.GRAY,
                Tile.YELLOW,
                Tile.GREEN,
            ),
            listOf(
                Tile.GRAY,
                Tile.GREEN,
                Tile.YELLOW,
                Tile.GRAY,
                Tile.GREEN,
            ),
            listOf(
                Tile.GREEN,
                Tile.GREEN,
                Tile.GRAY,
                Tile.GRAY,
                Tile.GREEN,
            ),
            listOf(
                Tile.GREEN,
                Tile.GREEN,
                Tile.GRAY,
                Tile.GRAY,
                Tile.GREEN,
            ),
        )

    @Test
    fun `state before any guess is empty`() {
        assertTrue(prefixState(guesses, rows, 0).isEmpty)
    }

    @Test
    fun `after RAISE the S floats between slots 1 and 3`() {
        val state = prefixState(guesses, rows, 1)
        assertEquals(mapOf(1 to 'a', 4 to 'e'), state.greens)
        assertEquals(setOf('r', 'i'), state.dead)
        assertEquals(
            mapOf('s' to listOf(0, 2)),
            state.floating(),
        )
    }

    @Test
    fun `after HASTE the S is cornered to slot 1`() {
        val state = prefixState(guesses, rows, 2)
        assertEquals(setOf('r', 'i', 'h', 't'), state.dead)
        assertEquals(
            mapOf('s' to listOf(0)),
            state.floating(),
        )
    }

    @Test
    fun `after SASSE the S count is capped at exactly one`() {
        val state = prefixState(guesses, rows, 4)
        assertEquals(1, state.caps['s'])
        assertTrue(state.floating().isEmpty())
        assertEquals(
            mapOf(0 to 's', 1 to 'a', 4 to 'e'),
            state.greens,
        )
    }

    // The 2026-12-04 #1994 FIGHT board — the acceptance
    // case for slot fates (Frank's grill, 2026-12-04).
    private val fightGuesses =
        listOf(
            Word("raise"),
            Word("pilot"),
            Word("digit"),
        )
    private val fightRows =
        listOf(
            listOf(
                Tile.GRAY,
                Tile.GRAY,
                Tile.YELLOW,
                Tile.GRAY,
                Tile.GRAY,
            ),
            listOf(
                Tile.GRAY,
                Tile.GREEN,
                Tile.GRAY,
                Tile.GRAY,
                Tile.GREEN,
            ),
            listOf(
                Tile.GRAY,
                Tile.GREEN,
                Tile.GREEN,
                Tile.GRAY,
                Tile.GREEN,
            ),
        )

    @Test
    fun `before DIGIT both unpinned slots are open`() {
        // The mistake this pins (2026-12-04): slot 4 was
        // called "supplied by the IGHT family" — in
        // fact no floater existed and nothing forced it;
        // it and slot 1 both took a search.
        val state = prefixState(fightGuesses, fightRows, 2)
        assertEquals(
            listOf(
                SlotFate.Open,
                SlotFate.Green('i'),
                SlotFate.Open,
                SlotFate.Open,
                SlotFate.Green('t'),
            ),
            state.slotFates(),
        )
    }

    @Test
    fun `after DIGIT slot 4 is still open`() {
        val state = prefixState(fightGuesses, fightRows, 3)
        assertEquals(
            listOf(
                SlotFate.Open,
                SlotFate.Green('i'),
                SlotFate.Green('g'),
                SlotFate.Open,
                SlotFate.Green('t'),
            ),
            state.slotFates(),
        )
    }

    @Test
    fun `a floater cornered to one slot forces it`() {
        // SAUCE board after HASTE: S floats, slot 1 its
        // only legal slot.
        val state = prefixState(guesses, rows, 2)
        assertEquals(
            listOf(
                SlotFate.Forced('s'),
                SlotFate.Green('a'),
                SlotFate.Open,
                SlotFate.Open,
                SlotFate.Green('e'),
            ),
            state.slotFates(),
        )
    }

    @Test
    fun `a chain of floaters forces both slots`() {
        // Y can only sit at slot 3 (index 2); X at 3 or
        // 4 (indices 2, 3). Every seating puts Y at 3,
        // which corners X into 4: both determined,
        // though X alone had two legal slots.
        val state =
            PrefixState(
                greens = mapOf(0 to 'a', 4 to 't'),
                minCounts = mapOf('x' to 1, 'y' to 1),
                caps = emptyMap(),
                yellowForbidden =
                    mapOf(
                        'x' to setOf(1),
                        'y' to setOf(1, 3),
                    ),
            )
        assertEquals(
            listOf(
                SlotFate.Green('a'),
                SlotFate.Open,
                SlotFate.Forced('y'),
                SlotFate.Forced('x'),
                SlotFate.Green('t'),
            ),
            state.slotFates(),
        )
    }

    @Test
    fun `an unseatable floater forces nothing`() {
        val state =
            PrefixState(
                greens = mapOf(1 to 'a'),
                minCounts = mapOf('s' to 1),
                caps = emptyMap(),
                yellowForbidden = mapOf('s' to setOf(0, 2, 3, 4)),
            )
        assertEquals(
            listOf(
                SlotFate.Open,
                SlotFate.Green('a'),
                SlotFate.Open,
                SlotFate.Open,
                SlotFate.Open,
            ),
            state.slotFates(),
        )
    }
}
