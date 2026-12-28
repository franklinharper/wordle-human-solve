package com.franklinharper.wordle.core

/**
 * One ranked guess: its expected total guesses from
 * this position (the win priced in — see [rankGuesses])
 * and its information metrics over the candidate set.
 */
data class GuessRank(
    val word: Word,
    val expectedGuesses: Double,
    val info: Double,
    val expectedRemaining: Double,
    val worstCase: Int,
    val isCandidate: Boolean,
)

/** How often rankGuesses reports progress, in guesses evaluated. */
private const val PROGRESS_INTERVAL = 500

/**
 * Rank [guessPool] by expected total guesses over
 * [candidates]: playing the guess costs one guess,
 * plus each non-winning cell's price — [cellCost],
 * the expected guesses that cell still needs —
 * weighted by the cell's share of the candidates. The
 * winning cell costs nothing further, so a word that
 * can itself be the answer is credited with its win
 * chance in the score itself (grill Q6, 2026-12-28;
 * the entropy standard it replaced scored identifying
 * the answer and being it the same). The information
 * metrics ride along as diagnostics and tie-breaks:
 * after expected guesses, the order falls to
 * information, then a possible answer over a probe,
 * then the smaller expected remainder, the smaller
 * worst case, and alphabetically — total, so the
 * ranking is deterministic.
 */
fun rankGuesses(
    candidates: List<Word>,
    guessPool: List<Word>,
    topN: Int,
    cellCost: (List<Word>) -> Double,
    onProgress: ((done: Int, total: Int) -> Unit)? = null,
): List<GuessRank> {
    val candidateSet = candidates.toSet()
    val n = candidates.size
    val ranked =
        guessPool.mapIndexed { index, word ->
            if (onProgress != null && (index + 1) % PROGRESS_INTERVAL == 0) {
                onProgress(index + 1, guessPool.size)
            }
            var further = 0.0
            for (cell in partitionByFeedback(word, candidates).values) {
                val isWinCell = cell.size == 1 && cell[0] == word
                if (!isWinCell) {
                    further += cell.size.toDouble() / n * cellCost(cell)
                }
            }
            GuessRank(
                word = word,
                expectedGuesses = 1.0 + further,
                info = expectedInformation(word, candidates),
                expectedRemaining = expectedRemaining(word, candidates),
                worstCase = worstCaseRemaining(word, candidates),
                isCandidate = word in candidateSet,
            )
        }
    return ranked
        .sortedWith(
            compareBy<GuessRank> { it.expectedGuesses }
                .thenByDescending { it.info }
                .thenByDescending { it.isCandidate }
                .thenBy { it.expectedRemaining }
                .thenBy { it.worstCase }
                .thenBy { it.word.value },
        ).take(topN)
}
