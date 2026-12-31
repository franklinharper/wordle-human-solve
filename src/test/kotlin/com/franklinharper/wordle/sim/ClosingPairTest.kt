package com.franklinharper.wordle.sim

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.deck.DeckBuild
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClosingPairTest {
    private val repoRoot = RepoRoot.resolve()

    @Test
    fun closingPairsMatchThePoolCensus() {
        // The inventory is a census of the candidate
        // pool, not a hand list: every pair at slots
        // 4–5 with both letters consonants (a final Y
        // counts as a consonant there) that at least
        // CLOSING_PAIR_MIN_COUNT candidates carry, and
        // no others. If the pool changes, this test
        // fails until the inventory is re-derived —
        // the same discipline as the fitted-values
        // table.
        val pool = loadCandidates(repoRoot)
        val counts = mutableMapOf<String, Int>()
        for (word in pool) {
            val head = word.value[3]
            val second = word.value[4]
            if (head !in VOWELS && second !in VOWELS) {
                val pair = "${head}$second"
                counts[pair] = (counts[pair] ?: 0) + 1
            }
        }
        val expected =
            counts
                .filterValues { it >= Player.CLOSING_PAIR_MIN_COUNT }
                .keys
        assertEquals(expected, Player.CLOSING_PAIRS.toSet())
        assertEquals(expected.size, Player.CLOSING_PAIRS.size)
    }

    @Test
    fun closingPairsAreInReadOrder() {
        // Read order (strategy.md): the Y-final pairs,
        // the doubles, the digraphs, then the plain
        // blends — alphabetical by pair inside each
        // family, so the order is regenerated, not
        // recalled.
        fun family(pair: String): Int = when {
            pair[1] == 'y' -> 0
            pair[0] == pair[1] -> 1
            pair in DIGRAPHS -> 2
            else -> 3
        }
        val expected =
            Player.CLOSING_PAIRS.sortedWith(
                compareBy({ family(it) }, { it }),
            )
        assertEquals(expected, Player.CLOSING_PAIRS)
        assertTrue(Player.CLOSING_PAIRS.all { it.length == 2 })
    }

    @Test
    fun shinyLineRunsTheEntryClosingPairRead() {
        // Game #2021's board (2026-12-31): RAISE →
        // 00210 leaves I green at slot 3 and S floating;
        // S seats at slot 1 and the entry closing-pair
        // read runs over the S_I__ completions before
        // the phase pick: BY, DY and GY complete
        // nothing, KY completes SPIKY. The pre-scan
        // book line took five (STILT, SNIFF, SUING by
        // the pooled pair table); the read solves the
        // frame in four.
        val lists = loadWordLists(repoRoot)
        val build = DeckBuild(repoRoot)
        val player =
            Player(
                pool = (lists.answers + listOf(Word("dreck"), Word("parch"))).distinct(),
                guesses = lists.guesses,
                table = build.table,
                chant = build.chant,
            )
        val result = player.play(Word("shiny"))
        assertTrue(result.won)
        assertEquals(
            listOf("raise", "spiky", "slimy", "shiny"),
            result.line.map { it.value },
        )
    }

    private companion object {
        val VOWELS = setOf('a', 'e', 'i', 'o', 'u')
        val DIGRAPHS = setOf("ch", "ck", "ng", "sh", "th")
    }
}
