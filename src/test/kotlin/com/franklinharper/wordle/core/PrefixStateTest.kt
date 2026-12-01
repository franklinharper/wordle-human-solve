package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PrefixStateTest {

    // The 2026-12-01 SAUCE board, rows as sampled.
    private val guesses = listOf(
        Word("raise"), Word("haste"),
        Word("sable"), Word("sasse"),
    )
    private val rows = listOf(
        listOf(
            Tile.GRAY, Tile.GREEN, Tile.GRAY,
            Tile.YELLOW, Tile.GREEN,
        ),
        listOf(
            Tile.GRAY, Tile.GREEN, Tile.YELLOW,
            Tile.GRAY, Tile.GREEN,
        ),
        listOf(
            Tile.GREEN, Tile.GREEN, Tile.GRAY,
            Tile.GRAY, Tile.GREEN,
        ),
        listOf(
            Tile.GREEN, Tile.GREEN, Tile.GRAY,
            Tile.GRAY, Tile.GREEN,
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
            mapOf('s' to listOf(0, 2)), state.floating()
        )
    }

    @Test
    fun `after HASTE the S is cornered to slot 1`() {
        val state = prefixState(guesses, rows, 2)
        assertEquals(setOf('r', 'i', 'h', 't'), state.dead)
        assertEquals(
            mapOf('s' to listOf(0)), state.floating()
        )
    }

    @Test
    fun `after SASSE the S count is capped at exactly one`() {
        val state = prefixState(guesses, rows, 4)
        assertEquals(1, state.caps['s'])
        assertTrue(state.floating().isEmpty())
        assertEquals(
            mapOf(0 to 's', 1 to 'a', 4 to 'e'), state.greens
        )
    }
}
