package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.RepoRoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Guess2DeckTest {
    private val repoRoot = RepoRoot.resolve()
    private val notes by lazy { Guess2Deck.build(repoRoot) }

    @Test
    fun buildsTheExpectedCards() {
        assertEquals(Guess2Deck.EXPECTED_COUNT, notes.size)
        val ladderRoles =
            Guess2Deck.GROUPS.flatMap { group ->
                group.chunks.indices.map { k ->
                    "guess2:ladder:${group.role.removePrefix("guess2:")}:${k + 1}"
                }
            }
        val drillRoles = Guess2Deck.ENTRIES.map { "guess2:drill:${it.pattern}" }
        assertEquals(
            ladderRoles.toSet() +
                Guess2Deck.GROUPS.map { it.role } +
                Guess2Deck.FULL_ROLE +
                drillRoles,
            notes.map { it.role }.toSet(),
        )
    }

    @Test
    fun laddersRunImmediatelyBeforeTheirListCard() {
        // Deck order, as in the pairs deck: each
        // sentence's ladder cards come first, then its
        // list card; the full card closes the list
        // family and the drills follow.
        val roles = notes.map { it.role }
        var cursor = 0
        for (group in Guess2Deck.GROUPS) {
            val short = group.role.removePrefix("guess2:")
            repeat(group.chunks.size) { k ->
                assertEquals("guess2:ladder:$short:${k + 1}", roles[cursor])
                cursor++
            }
            assertEquals(group.role, roles[cursor])
            cursor++
        }
        assertEquals(Guess2Deck.FULL_ROLE, roles[cursor])
        cursor++
        for (entry in Guess2Deck.ENTRIES) {
            assertEquals("guess2:drill:${entry.pattern}", roles[cursor])
            cursor++
        }
        assertEquals(roles.size, cursor)
    }

    @Test
    fun ladderBacksCarryTheChunkWords() {
        for (group in Guess2Deck.GROUPS) {
            val short = group.role.removePrefix("guess2:")
            group.chunks.forEachIndexed { k, chunk ->
                val note = notes.single { it.role == "guess2:ladder:$short:${k + 1}" }
                for (word in group.words) {
                    if (chunk.lowercase().contains(word)) {
                        assertTrue(
                            note.back.contains(word.uppercase()),
                            "${note.role} is missing $word",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun drillsCarryEveryTableEntry() {
        for (entry in Guess2Deck.ENTRIES) {
            val note = notes.single { it.role == "guess2:drill:${entry.pattern}" }
            assertTrue(
                note.back.contains("<b>${entry.word.uppercase()}</b>"),
                "${note.role} is missing ${entry.word}",
            )
        }
    }

    @Test
    fun tableMatchesTheBookTable() {
        // The deck's table is the book's table
        // (DeckBuild.tableRows): the original twelve
        // plus the thirty-pattern extension, adopted
        // 2026-12-31 — same patterns, same words.
        assertEquals(42, Guess2Deck.ENTRIES.size)
        assertEquals(42, Guess2Deck.ENTRIES.map { it.pattern }.toSet().size)
        val deckTable = Guess2Deck.ENTRIES.associate { it.pattern to it.word }
        val build = DeckBuild(repoRoot)
        assertEquals(build.tableRows.size, Guess2Deck.ENTRIES.size)
        for ((pattern, word, _) in build.tableRows) {
            assertEquals(word, deckTable[pattern], "table word for $pattern")
        }
    }

    @Test
    fun fullCardCarriesEveryWord() {
        val full = notes.single { it.role == Guess2Deck.FULL_ROLE }
        for (group in Guess2Deck.GROUPS) {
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
        for (group in Guess2Deck.GROUPS) {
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
