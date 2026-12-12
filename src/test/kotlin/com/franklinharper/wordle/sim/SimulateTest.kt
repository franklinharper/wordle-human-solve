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

    private fun player() =
        Player(
            pool = pool,
            guesses = lists.guesses,
            table = build.table,
            chant = build.chant,
        )

    @Test
    fun sauceLineIsThePinnedAcceptanceLine() {
        // The acceptance line for game #1991's board under
        // the unknown-count Step 2 with pool scans
        // (2026-12-02): after RAISE, three letters are
        // known (A, E, S) and two unknown, so the phase is
        // Step 4 — S seats at its first available position
        // and the pair scan walks its heads in chant
        // order: at head L, LL's only skeleton (SALLE) is
        // not a pool word, so the scan continues to LV →
        // SALVE. Two unknown remain, the scan then
        // reaches UT → SAUTE, and with one unknown left
        // SAUCE is pictured.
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
    fun step3ScansAWholeOpenWindowFirst() {
        // Game #1993's prefix (2026-12-03): RAISE ->
        // 22000 is untabled, 3 unknown -> Step 3, and
        // slots 3-5 are a whole open window, so the
        // endings scan runs before the fill: TCH makes
        // no word after RA, NCH completes RANCH.
        // (Frank's call the same day: with the endings
        // memorised the scan produces a valid guess in
        // seconds where the fill took minutes. RADAR,
        // the actual answer, carries no listed triple
        // and still comes by the fill — see the corpus
        // floor test.)
        val result = player().play(Word("ranch"))
        assertTrue(result.won)
        assertEquals(
            listOf("raise", "ranch"),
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
        val sample =
            lists.answers.filterIndexed { i, _ -> i % 37 == 0 } +
                listOf("sauce", "worth", "spicy", "dreck").map { Word(it) }
        val p = player()
        for (answer in sample) {
            val result = p.play(answer)
            assertTrue(
                result.line.size <= 6,
                "line for $answer runs past 6 guesses",
            )
            for ((i, guess) in result.line.withIndex()) {
                val state =
                    knowledge(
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
