package com.franklinharper.wordle.core

import java.nio.file.Path

/**
 * Prices a candidate set in expected guesses: exactly
 * (optimal play, memoized, cached on disk) up to
 * [EXACT_CELL_LIMIT] words, by the fitted table beyond
 * — the hybrid of grill Q1–Q5 (2026-12-28). This
 * prices whole sets that still need solving; the
 * winning cell of a split is the caller's concern,
 * priced at zero further guesses there.
 */
class CellPricer(
    private val valuer: ExactValuer,
    private val fitted: FittedValues,
) {
    fun cost(set: List<Word>): Double = if (set.size <= EXACT_CELL_LIMIT) {
        valuer.value(set)
    } else {
        fitted.value(set.size)
    }

    companion object {
        /**
         * The production pricer for a repo: exact values
         * cached under build/, the fitted table from
         * the repo root.
         */
        fun forRepo(
            repoRoot: Path,
            guesses: List<Word>,
        ): CellPricer {
            val cacheFile = ExactValueCache.fileFor(repoRoot)
            val valuer =
                ExactValuer(
                    guesses,
                    ExactValueCache.load(cacheFile),
                    ExactValueCache.appender(cacheFile),
                )
            return CellPricer(valuer, FittedValues.load(repoRoot))
        }
    }
}
