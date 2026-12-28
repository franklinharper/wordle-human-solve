package com.franklinharper.wordle.core

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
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
 * memoized in [cache]; [onNewValue] hears about each
 * value as it is first computed (the disk cache's
 * appender, in production).
 */
class ExactValuer(
    private val guesses: List<Word>,
    private val cache: MutableMap<List<Word>, Double> = mutableMapOf(),
    private val onNewValue: ((set: List<Word>, value: Double) -> Unit)? = null,
) {
    /** Expected guesses to solve [set] under optimal play. */
    fun value(set: List<Word>): Double {
        val key = set.sortedBy { it.value }
        return cache[key] ?: computeValue(key)
    }

    private fun computeValue(key: List<Word>): Double {
        // A known word still costs the guess that plays it.
        val value = if (key.size == 1) 1.0 else searchValue(key)
        cache[key] = value
        onNewValue?.invoke(key, value)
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
 * The on-disk exact-value cache: one file per
 * candidate pool under build/ (gitignored, wipeable).
 * The pool's hash names the file, so a pool change
 * starts a fresh cache instead of reading stale
 * values (grill Q5, 2026-12-28).
 */
object ExactValueCache {
    // Enough of the SHA-256 digest to name the pool.
    private const val HASH_HEX_LENGTH = 16

    // The digest renders in hexadecimal.
    private const val HEX_RADIX = 16

    fun fileFor(repoRoot: Path): Path {
        val digest = MessageDigest.getInstance("SHA-256")
        for (name in listOf("answers.txt", "extra-candidates.txt")) {
            digest.update(Files.readAllBytes(repoRoot.resolve(name)))
        }
        val hash =
            digest
                .digest()
                .joinToString("") { it.toUByte().toString(HEX_RADIX).padStart(2, '0') }
                .take(HASH_HEX_LENGTH)
        return repoRoot.resolve("build").resolve("exact-values-$hash.tsv")
    }

    fun load(file: Path): MutableMap<List<Word>, Double> {
        val cache = mutableMapOf<List<Word>, Double>()
        if (Files.exists(file)) {
            for (line in Files.readAllLines(file)) {
                if (line.isBlank()) continue
                val parts = line.split('\t')
                require(parts.size == 2) {
                    "corrupt exact-value cache line in $file: '$line' — delete the file and re-run"
                }
                cache[parts[0].split(',').map { Word(it) }] = parts[1].toDouble()
            }
        }
        return cache
    }

    /** An appender recording each newly computed value as it lands. */
    fun appender(file: Path): (List<Word>, Double) -> Unit {
        Files.createDirectories(file.parent)
        return { set, value ->
            val line = set.joinToString(",") { it.value } + "\t" + value + "\n"
            Files.writeString(
                file,
                line,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
            )
        }
    }
}
