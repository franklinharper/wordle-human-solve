package com.franklinharper.wordle

import com.franklinharper.wordle.core.CellPricer
import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.letterFrequency
import com.franklinharper.wordle.core.loadAllGuesses
import com.franklinharper.wordle.core.loadAnswers
import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.core.positionalLetterFrequency
import com.franklinharper.wordle.core.rankGuesses
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2

/**
 * The analysis.py main report: letter frequencies, the 50%
 * principle, and the top opening words by expected guesses.
 */
class AnalysisCommand : SuspendingCliktCommand(name = "analysis") {
    override fun help(context: Context): String = "Letter-frequency report over the answer list; " +
        "top opening words over the candidate set."

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val answers = loadAnswers(repoRoot)
        val n = answers.size
        println("Answer list: $n words")
        println("Theoretical minimum info needed: %.2f bits".format(Locale.US, log2(n.toDouble())))
        println("Max info per guess: %.2f bits".format(Locale.US, log2(243.0)))
        println()

        val freq = letterFrequency(answers)
        val posFreq = positionalLetterFrequency(answers)
        val byCount = freq.entries.sortedByDescending { it.value }

        println("=== LETTER FREQUENCY (% of answer words containing each letter) ===")
        for ((ch, count) in byCount) {
            val pct = count.toDouble() / n * 100
            val bar = "█".repeat((pct / 2).toInt())
            println("  %s: %5.1f%% (%4d) %s".format(Locale.US, ch, pct, count, bar))
        }
        println()

        println("=== POSITIONAL FREQUENCY (top 5 letters per position) ===")
        for (i in 0..4) {
            val top5 =
                posFreq[i]
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
            val parts =
                top5.joinToString(", ") { (ch, count) ->
                    "%s:%.0f%%".format(Locale.US, ch, count.toDouble() / n * 100)
                }
            println("  Position ${i + 1}: $parts")
        }
        println()

        println("=== 50% PRINCIPLE: Letters closest to 50% frequency ===")
        println("  (These give maximum information per letter test)")
        val byDistance =
            freq.entries
                .sortedBy { abs(it.value.toDouble() / n - 0.5) }
        for ((ch, count) in byDistance.take(10)) {
            println("  %s: %.1f%%".format(Locale.US, ch, count.toDouble() / n * 100))
        }
        println()

        val candidates = loadCandidates(repoRoot)
        val pricer = CellPricer.forRepo(repoRoot, loadAllGuesses(repoRoot))
        println("=== TOP OPENING WORDS (by expected guesses over the candidate set) ===")
        println("  Computing... (evaluating all ${candidates.size} candidates)")
        val top =
            rankGuesses(candidates, candidates, topN = 25, cellCost = pricer::cost) { done, total ->
                println("  Evaluated $done/$total...")
            }
        println(
            "  %-8s %11s %13s %13s %11s".format(
                "Word",
                "E[guesses]",
                "Info (bits)",
                "E[remaining]",
                "Worst case",
            ),
        )
        for (rank in top) {
            println(
                "  %-8s %11.2f %13.4f %13.2f %11d".format(
                    Locale.US,
                    rank.word,
                    rank.expectedGuesses,
                    rank.info,
                    rank.expectedRemaining,
                    rank.worstCase,
                ),
            )
        }
    }
}
