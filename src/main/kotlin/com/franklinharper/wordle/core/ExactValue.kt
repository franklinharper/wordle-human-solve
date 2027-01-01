package com.franklinharper.wordle.core

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Candidate sets up to this size are priced exactly —
 * the true optimal expected cost, computed by
 * [ExactValuer]. Larger sets take the fitted price
 * (FittedValues). The hybrid's seam: exactness is
 * cheapest exactly where the win credit matters most
 * (grill Q1, 2026-12-28).
 */
const val EXACT_CELL_LIMIT = 12

/**
 * The exact price of a candidate set: the expected
 * number of guesses optimal play needs to solve it,
 * the winning guess included. State-free — any word
 * in the guess list may follow, so the value is a
 * property of the set and the game, not of the board
 * that produced it (grill Q3, 2026-12-28). Values are
 * memoized in [store] — in production the sharded
 * on-disk store, so a value computed once is priced
 * once, across every run.
 */
class ExactValuer(
    private val guesses: List<Word>,
    private val store: ExactValueStore = InMemoryExactValueStore(),
) {
    /** Expected guesses to solve [set] under optimal play. */
    fun value(set: List<Word>): Double {
        val key = set.sortedBy { it.value }
        return store.get(key) ?: computeValue(key)
    }

    private fun computeValue(key: List<Word>): Double {
        // A known word still costs the guess that plays it.
        val value = if (key.size == 1) 1.0 else searchValue(key)
        store.put(key, value)
        return value
    }

    private fun searchValue(set: List<Word>): Double {
        val setLetters = setLetterMask(set)
        val members = set.toSet()
        // Members first: a word that can itself win sets
        // a strong bound early, and the partial-sum abort
        // in partitionCost then discards most probes
        // without valuing their cells.
        val ordered =
            guesses.filter { it in members } +
                guesses.filter { it !in members }
        var best = Double.POSITIVE_INFINITY
        val seenPartitions = HashSet<List<Feedback>>()
        for (guess in ordered) {
            val cost = guessCost(guess, set, setLetters, members, seenPartitions, best)
            if (cost < best) best = cost
        }
        check(best.isFinite()) {
            "no guess splits the candidate set ${set.map { it.value }}"
        }
        return best
    }

    /**
     * The cost of one [guess] against [set], or
     * infinity when the guess cannot help: it shares
     * no letter with the set (every member answers
     * all-gray — one cell, no information, never
     * optimal, and not worth paying a partition for),
     * or it merges the whole set into one cell without
     * winning, or another guess already induced the
     * same partition and priced it.
     */
    private fun guessCost(
        guess: Word,
        set: List<Word>,
        setLetters: Int,
        members: Set<Word>,
        seenPartitions: MutableSet<List<Feedback>>,
        bound: Double,
    ): Double = when {
        wordLetterMask(guess) and setLetters == 0 -> Double.POSITIVE_INFINITY
        else -> splitCost(guess, set, members, seenPartitions, bound)
    }

    private fun splitCost(
        guess: Word,
        set: List<Word>,
        members: Set<Word>,
        seenPartitions: MutableSet<List<Feedback>>,
        bound: Double,
    ): Double {
        val patterns = set.map { computeFeedback(guess, it) }
        // A guess every member answers identically,
        // without winning, teaches nothing and prices
        // at the whole set again — skip it, or the
        // recursion never bottoms out.
        val mergesAll = guess !in members && patterns.all { it == patterns[0] }
        return if (mergesAll || !seenPartitions.add(patterns)) {
            Double.POSITIVE_INFINITY
        } else {
            partitionCost(guess, set, patterns, bound)
        }
    }

    /**
     * The expected total cost of playing [guess] against
     * [set], given its per-member [patterns]: one guess,
     * plus each non-winning cell's price weighted by its
     * share. Aborts once the running total reaches
     * [bound] — the caller only keeps a cost below its
     * current best, and every remaining term is
     * positive, so the partial sum already settles it.
     */
    private fun partitionCost(
        guess: Word,
        set: List<Word>,
        patterns: List<Feedback>,
        bound: Double,
    ): Double {
        val cells = LinkedHashMap<Feedback, MutableList<Word>>()
        for ((index, pattern) in patterns.withIndex()) {
            cells.getOrPut(pattern) { mutableListOf() }.add(set[index])
        }
        var total = 1.0
        // Largest cells first: the abort bites soonest.
        for (cell in cells.values.sortedByDescending { it.size }) {
            val isWinCell = cell.size == 1 && cell[0] == guess
            if (!isWinCell) {
                total += cell.size.toDouble() / set.size * value(cell)
                if (total >= bound) break
            }
        }
        return total
    }
}

private fun wordLetterMask(word: Word): Int {
    var mask = 0
    for (ch in word.value) mask = mask or (1 shl (ch - 'a'))
    return mask
}

private fun setLetterMask(set: List<Word>): Int = set.fold(0) { acc, word -> acc or wordLetterMask(word) }

/**
 * The on-disk exact-value cache: one store per
 * candidate pool under build/ (gitignored, wipeable).
 * The pool's hash names the store's directory, so a
 * pool change starts a fresh cache instead of reading
 * stale values (grill Q5, 2026-12-28). The store is
 * sharded — see [ShardedExactValueStore] for why the
 * single file it replaces had to go.
 */
object ExactValueCache {
    // Enough of the SHA-256 digest to name the pool.
    private const val HASH_HEX_LENGTH = 16

    // The digest renders in hexadecimal.
    private const val HEX_RADIX = 16

    /** The production store for a repo, migrated on open. */
    fun open(repoRoot: Path): ExactValueStore = ShardedExactValueStore(dirFor(repoRoot), legacyFileFor(repoRoot))

    fun dirFor(repoRoot: Path): Path {
        val name = "exact-values-" + poolHash(repoRoot)
        return repoRoot.resolve("build").resolve(name)
    }

    /** The pre-sharding single file, folded in on first open. */
    fun legacyFileFor(repoRoot: Path): Path {
        val name = "exact-values-" + poolHash(repoRoot) + ".tsv"
        return repoRoot.resolve("build").resolve(name)
    }

    private fun poolHash(repoRoot: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        for (name in listOf("answers.txt", "extra-candidates.txt")) {
            digest.update(Files.readAllBytes(repoRoot.resolve(name)))
        }
        return digest
            .digest()
            .joinToString("") { it.toUByte().toString(HEX_RADIX).padStart(2, '0') }
            .take(HASH_HEX_LENGTH)
    }
}
