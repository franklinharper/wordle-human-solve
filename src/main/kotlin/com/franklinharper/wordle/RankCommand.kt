package com.franklinharper.wordle

import com.franklinharper.wordle.core.CellPricer
import com.franklinharper.wordle.core.Feedback
import com.franklinharper.wordle.core.GuessRank
import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.boardFits
import com.franklinharper.wordle.core.loadAllGuesses
import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.core.prefixState
import com.franklinharper.wordle.core.rankGuesses
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import java.util.Locale
import kotlin.math.log2

/**
 * The best next guesses after a played prefix, ranked
 * by expected total guesses over the words that can
 * still be the answer — the ranking an analysis quotes
 * as "the best words that could have been played" at a
 * guess. One command, the repo's own feedback code, no
 * per-analysis reimplementation.
 */
class RankCommand : SuspendingCliktCommand(name = "rank") {
    override fun help(context: Context): String = "Rank the next guesses after a played prefix " +
        "by expected total guesses."

    private val rows by argument(
        "ROW",
        help = "A played row as WORD:PATTERN, e.g. RAISE:00210. No rows = the opening position.",
    ).multiple()

    private val top by option("--top", help = "How many ranked guesses to print.").int().default(DEFAULT_TOP)

    private val played by option("--played", help = "Also report where this played word ranks.")

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        // The candidate set, as the simulator defines it:
        // every word that can be the answer.
        val pool = loadCandidates(repoRoot)
        val allGuesses = loadAllGuesses(repoRoot)
        val pricer = CellPricer.forRepo(repoRoot, allGuesses)
        for (line in rankLines(rows, top, played, pool, allGuesses, pricer::cost)) {
            println(line)
        }
    }

    private companion object {
        // Ten lines fit a chat reply and cover the ranks
        // an analysis ever quotes.
        const val DEFAULT_TOP = 10
    }
}

/** The rank report lines for a played prefix. */
internal fun rankLines(
    rows: List<String>,
    top: Int,
    played: String?,
    pool: List<Word>,
    allGuesses: List<Word>,
    cellCost: (List<Word>) -> Double,
): List<String> {
    require(top > 0) { "--top must be positive: $top" }
    val parsed =
        rows.map { row ->
            val parts = row.split(':')
            require(parts.size == 2) { "row must be WORD:PATTERN: '$row'" }
            Word.parse(parts[0]) to Feedback.parse(parts[1])
        }
    val guesses = parsed.map { it.first }
    val patterns = parsed.map { it.second }
    val candidates = boardFits(guesses, patterns.map { it.tiles }, pool)
    require(candidates.isNotEmpty()) { "no word fits this prefix — a row is wrong" }
    // The ranked field is every hard-mode-legal next
    // guess (PrefixState.isLegalGuess), not only the
    // words that could themselves be the answer: a probe
    // that reuses a dead letter still ranks, and --played
    // can report where it stood. No field restriction is
    // needed at two candidates: the score prices the
    // win, so the candidates top the ranking on price
    // alone there — Step 5's rule as a consequence of
    // the prices, not a special case.
    val state = prefixState(guesses, patterns.map { it.tiles }, guesses.size)
    val field = allGuesses.filter { state.isLegalGuess(it) }
    val ranking = rankGuesses(candidates, field, field.size, cellCost)

    val lines = mutableListOf<String>()
    val position =
        if (parsed.isEmpty()) {
            "Opening position"
        } else {
            parsed.joinToString(", ") { (word, pattern) -> "${word.value.uppercase()} ${pattern.emoji()}" }
        }
    val uncertainty = log2(candidates.size.toDouble())
    lines += "$position: ${candidates.size} candidates remain " +
        "(%.2f bits of uncertainty).".format(Locale.US, uncertainty)
    lines += "  %-4s %-8s %11s %13s %13s %11s".format(
        Locale.US,
        "Rank",
        "Word",
        "E[guesses]",
        "Info (bits)",
        "E[remaining]",
        "Worst case",
    )
    for ((index, rank) in ranking.take(top).withIndex()) {
        lines += rankLine(index + 1, rank)
    }
    if (ranking.take(top).any { it.isCandidate }) {
        lines += "  * the word can itself be the answer"
    }
    if (played != null) {
        lines += playedReport(played, ranking)
    }
    return lines
}

/** Where the played word stood in the ranking, or that it was never legal here. */
private fun playedReport(
    played: String,
    ranking: List<GuessRank>,
): String {
    val playedWord = Word.parse(played)
    val index = ranking.indexOfFirst { it.word == playedWord }
    return if (index < 0) {
        "Played ${playedWord.value.uppercase()}: not a legal guess after this prefix."
    } else {
        "Played ${playedWord.value.uppercase()}: " +
            "rank ${index + 1} of ${ranking.size} — " +
            "%.2f guesses expected, %.2f bits, E[remaining] %.2f, worst case %d.".format(
                Locale.US,
                ranking[index].expectedGuesses,
                ranking[index].info,
                ranking[index].expectedRemaining,
                ranking[index].worstCase,
            )
    }
}

private fun rankLine(
    rank: Int,
    guess: GuessRank,
): String {
    val marker = if (guess.isCandidate) " *" else ""
    return "  %-4d %-8s %11.2f %13.2f %13.2f %11d".format(
        Locale.US,
        rank,
        guess.word.value.uppercase() + marker,
        guess.expectedGuesses,
        guess.info,
        guess.expectedRemaining,
        guess.worstCase,
    )
}
