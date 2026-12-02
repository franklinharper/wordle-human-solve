package com.franklinharper.wordle.sim

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.deck.DeckBuild
import com.franklinharper.wordle.deck.knowledge
import com.franklinharper.wordle.deck.legal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SimulateTest {
    private val repoRoot = RepoRoot.resolve()
    private val lists = loadWordLists(repoRoot)
    private val build = DeckBuild(repoRoot)
    private val pool =
        (lists.answers + listOf(Word("dreck"), Word("parch"))).distinct()

    private fun player() = Player(
        pool = pool,
        guesses = lists.guesses,
        table = build.table,
        chant = build.chant,
    )

    @Test
    fun sauceLineIsThePinnedAcceptanceLine() {
        // The acceptance line for game #1991's board, as
        // settled on 2026-12-01: S seats at its first
        // available position, SALVE completes the
        // position-by-position fill, and the pair scan then
        // reaches SAUTE (UT ahead of UC in U's seconds).
        // SASSE is NOT in this line: Frank's ruling is that
        // SASSE was his mistake in the real game — it
        // re-sites S in two yellow slots — not the
        // strategy's output, and the simulator must never
        // produce it.
        val result = player().play(Word("sauce"))
        assertTrue(result.won)
        assertEquals(
            listOf("raise", "salve", "saute", "sauce"),
            result.line.map { it.value },
        )
    }

    @Test
    fun tabledPatternsPlayTheTableWord() {
        // RAISE pattern 00000 → CLOTH; 01000 → FLOAT.
        assertEquals(
            listOf("raise", "cloth"),
            player().play(Word("cloth")).line.map { it.value },
        )
        assertEquals(
            listOf("raise", "float"),
            player().play(Word("float")).line.map { it.value },
        )
    }

    @Test
    fun raiseItselfSolvesInOne() {
        val result = player().play(Word("raise"))
        assertTrue(result.won)
        assertEquals(1, result.line.size)
    }

    @Test
    fun everySimGuessIsHardModeLegal() {
        // A spread of answers: every 37th answer in the
        // list, plus named boards from real games.
        val sample = lists.answers.filterIndexed { i, _ -> i % 37 == 0 } +
            listOf("sauce", "worth", "spicy", "dreck").map { Word(it) }
        val p = player()
        for (answer in sample) {
            val result = p.play(answer)
            assertTrue(
                result.line.size <= 6,
                "line for $answer runs past 6 guesses",
            )
            for ((i, guess) in result.line.withIndex()) {
                val state = knowledge(
                    answer.value,
                    result.line.take(i).map { it.value },
                )
                // One legality for every guess, the deck's:
                // greens pinned, present letters included and
                // never re-sited where they showed yellow,
                // caps respected, dead letters never replayed.
                // (SASSE fails this — by Frank's ruling it was
                // his mistake, not the strategy's output.)
                assertTrue(
                    legal(guess.value, state),
                    "guess ${i + 1} ($guess) for $answer is not hard-mode legal",
                )
            }
        }
    }

    @Test
    fun corpusSolveRateStaysHigh() {
        val p = player()
        var solved = 0
        for (answer in lists.answers) {
            if (p.play(answer).won) solved++
        }
        assertTrue(
            solved.toDouble() / lists.answers.size >= 0.90,
            "solve rate $solved/${lists.answers.size} fell below 90%",
        )
    }
}
