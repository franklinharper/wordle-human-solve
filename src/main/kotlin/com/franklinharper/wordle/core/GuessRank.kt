package com.franklinharper.wordle.core

/** One ranked guess: its information metrics over the candidate set. */
data class GuessRank(
    val word: Word,
    val info: Double,
    val expectedRemaining: Double,
    val worstCase: Int,
    val isCandidate: Boolean,
)

/**
 * Rank [guessPool] by expected information gain over
 * [candidates]. Ties break toward a word that can itself
 * be the answer (it can win on the spot; entropy scores
 * identifying the answer and being it the same), then
 * toward the smaller expected remainder, then the
 * smaller worst case, then alphabetically — the order
 * is total, so the ranking is deterministic.
 */
fun rankGuesses(
    candidates: List<Word>,
    guessPool: List<Word>,
    topN: Int,
): List<GuessRank> {
    val candidateSet = candidates.toSet()
    val ranked =
        guessPool.map { word ->
            GuessRank(
                word = word,
                info = expectedInformation(word, candidates),
                expectedRemaining = expectedRemaining(word, candidates),
                worstCase = worstCaseRemaining(word, candidates),
                isCandidate = word in candidateSet,
            )
        }
    return ranked
        .sortedWith(
            compareByDescending<GuessRank> { it.info }
                .thenByDescending { it.isCandidate }
                .thenBy { it.expectedRemaining }
                .thenBy { it.worstCase }
                .thenBy { it.word.value },
        ).take(topN)
}
