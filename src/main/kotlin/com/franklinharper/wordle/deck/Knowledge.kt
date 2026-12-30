package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.computeFeedback

/** Feedback digits (0 gray, 1 yellow, 2 green) for a guess against an answer. */
fun feedbackDigits(
    guess: String,
    answer: String,
): List<Int> = computeFeedback(Word(guess), Word(answer)).tiles.map { it.digit }

/** Feedback as a digit string, e.g. "01000". */
fun feedbackString(
    guess: String,
    answer: String,
): String = feedbackDigits(guess, answer).joinToString("")

/**
 * The hard-mode knowledge state after playing guesses at the
 * answer: what the board has established, in one named bundle.
 */
data class KnowledgeState(
    /** position -> letter pinned green there */
    val greens: Map<Int, Char>,
    /** letter -> at least this many copies */
    val minCounts: Map<Char, Int>,
    /** letter -> exactly this many copies */
    val caps: Map<Char, Int>,
    /** letters known not to be in the word */
    val absent: Set<Char>,
    /** letter -> positions it cannot occupy */
    val yellowForbidden: Map<Char, Set<Int>>,
)

fun knowledge(
    answer: String,
    guesses: List<String>,
): KnowledgeState {
    val greens = mutableMapOf<Int, Char>()
    val minCounts = mutableMapOf<Char, Int>()
    val caps = mutableMapOf<Char, Int>()
    val yellowForbidden = mutableMapOf<Char, MutableSet<Int>>()
    for (guess in guesses) {
        val result = feedbackDigits(guess, answer)
        val guessCounts = guess.groupingBy { it }.eachCount()
        val coloredCounts = mutableMapOf<Char, Int>()
        for (i in 0..LAST_SLOT) {
            val ch = guess[i]
            when (result[i]) {
                2 -> {
                    greens[i] = ch
                    coloredCounts[ch] = (coloredCounts[ch] ?: 0) + 1
                }

                1 -> {
                    coloredCounts[ch] = (coloredCounts[ch] ?: 0) + 1
                    yellowForbidden.getOrPut(ch) { mutableSetOf() }.add(i)
                }
            }
        }
        for (ch in guessCounts.keys) {
            minCounts[ch] = maxOf(minCounts[ch] ?: 0, coloredCounts[ch] ?: 0)
            if ((coloredCounts[ch] ?: 0) < guessCounts.getValue(ch)) {
                caps[ch] = coloredCounts[ch] ?: 0
            }
        }
    }
    val absent = caps.filterValues { it == 0 }.keys
    for (ch in caps.keys) {
        minCounts[ch] = caps.getValue(ch)
    }
    // minCounts means "known present, at least this
    // many" — a zero entry (a tested letter that never
    // colored) is not knowledge of presence, and key
    // iteration over the map must not see it. Absence
    // lives in `absent` and `caps`.
    minCounts.entries.removeIf { it.value <= 0 }
    return KnowledgeState(
        greens,
        minCounts,
        caps,
        absent,
        yellowForbidden.mapValues { it.value.toSet() },
    )
}

/**
 * Is [word] a legal hard-mode guess given the knowledge state?
 * Greens pinned, known-present letters included (and never where
 * they showed yellow), absent letters never replayed, exact
 * counts respected.
 */
fun legal(
    word: String,
    state: KnowledgeState,
): Boolean {
    val wordCounts = word.groupingBy { it }.eachCount()
    return state.greens.all { (pos, ch) -> word[pos] == ch } &&
        state.absent.all { ch -> (wordCounts[ch] ?: 0) == 0 } &&
        state.minCounts.all { (ch, minimum) -> (wordCounts[ch] ?: 0) >= minimum } &&
        state.caps.all { (ch, cap) -> (wordCounts[ch] ?: 0) <= cap } &&
        state.yellowForbidden.all { (ch, positions) ->
            positions.all { pos -> word[pos] != ch || state.greens[pos] == ch }
        }
}
