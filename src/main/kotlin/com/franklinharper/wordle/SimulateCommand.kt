package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.deck.DeckBuild
import com.franklinharper.wordle.sim.Player
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

// A loss counts as a seven-guess game in the corpus average
// (Frank's convention).
private const val LOSS_GUESS_COUNT = 7

// The solved share prints as a percentage.
private const val PERCENT = 100.0

/**
 * The strategy simulator (grilled with Frank, 2026-12-01):
 * plays strategy.md as written, in code, so a walkthrough
 * is generated rather than hand-derived.
 *
 *  - `simulate SAUCE` prints the full step-by-step trace.
 *  - `simulate --all` plays every candidate and reports
 *    the algorithm's measured numbers.
 *  - `simulate --replay` sets the sim's line beside the
 *    line Frank actually played for every logged game in
 *    games.csv (a report, not a gate).
 */
class SimulateCommand : SuspendingCliktCommand(name = "simulate") {
    override fun help(context: Context): String = "Play the strategy in code: trace one answer, " +
        "measure the whole corpus, or replay logged games."

    private val answerArg by argument(
        "ANSWER",
        help = "The answer to play against, e.g. SAUCE",
    ).optional()

    private val all by option(
        "--all",
        help = "Play every candidate answer and report the statistics",
    ).flag()

    private val replay by option(
        "--replay",
        help = "Compare the sim's line with Frank's played line for every logged game",
    ).flag()

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val lists = loadWordLists(repoRoot)
        val build = DeckBuild(repoRoot)
        val pool = loadCandidates(repoRoot)

        fun makePlayer(trace: (String) -> Unit = {}) = Player(
            pool = pool,
            guesses = lists.guesses,
            table = build.table,
            chant = build.chant,
            trace = trace,
        )
        val answerText = answerArg
        when {
            all -> {
                corpus(pool) { makePlayer() }
            }

            replay -> {
                replayGames(repoRoot, makePlayer())
            }

            answerText != null -> {
                val answer = Word.parse(answerText)
                require(answer in lists.guesses) {
                    "'$answerText' is not a word the game accepts as a guess"
                }
                val lines = mutableListOf<String>()
                val result = makePlayer(trace = { lines += it }).play(answer)
                println("== ${answer.value.uppercase()} ==")
                lines.forEach { println(it) }
                println()
                println(outcomeLine(result))
            }

            else -> {
                println("Give an answer, --all, or --replay.")
            }
        }
    }

    private fun outcomeLine(result: Player.Result): String {
        val line = result.line.joinToString(", ") { it.value.uppercase() }
        return when {
            result.stall != null -> {
                "STALLED after ${result.line.size} guesses " +
                    "(${result.stall}): $line"
            }

            result.won -> {
                "Solved in ${result.line.size}: $line"
            }

            else -> {
                "Lost in 6: $line"
            }
        }
    }

    private data class Stats(
        val solved: Int,
        val total: Int,
        val avgLossCounts7: Double,
        val distribution: Map<Int, Int>,
        val losses: List<Pair<Word, Player.Result>>,
        val stalls: List<Pair<Word, Player.Result>>,
    )

    private fun runCorpus(
        answers: List<Word>,
        makePlayer: () -> Player,
    ): Stats {
        val p = makePlayer()
        var solved = 0
        var guessTotal = 0
        val distribution = sortedMapOf<Int, Int>()
        val losses = mutableListOf<Pair<Word, Player.Result>>()
        val stalls = mutableListOf<Pair<Word, Player.Result>>()
        for (answer in answers) {
            val result = p.play(answer)
            when {
                result.stall != null -> {
                    stalls += answer to result
                }

                result.won -> {
                    solved++
                    guessTotal += result.line.size
                    distribution[result.line.size] =
                        (distribution[result.line.size] ?: 0) + 1
                }

                else -> {
                    losses += answer to result
                }
            }
            if (!result.won) guessTotal += LOSS_GUESS_COUNT
        }
        return Stats(
            solved,
            answers.size,
            guessTotal.toDouble() / answers.size,
            distribution,
            losses,
            stalls,
        )
    }

    private fun corpus(
        answers: List<Word>,
        makePlayer: () -> Player,
    ) {
        val stats = runCorpus(answers) { makePlayer() }
        println("Corpus: ${stats.total} candidates")
        println(
            "Solved: ${stats.solved} " +
                "(${"%.1f".format(Locale.US, PERCENT * stats.solved / stats.total)}%)",
        )
        println(
            "Average guesses (a loss counts 7, Frank's convention): " +
                "%.2f".format(Locale.US, stats.avgLossCounts7),
        )
        println(
            "Distribution: " +
                stats.distribution.entries
                    .joinToString("  ") { "${it.key}:${it.value}" },
        )
        if (stats.losses.isNotEmpty()) {
            println("Losses (${stats.losses.size}):")
            for ((answer, result) in stats.losses) {
                println(
                    "  ${answer.value.uppercase()}: " +
                        result.line.joinToString(", ") { it.value.uppercase() },
                )
            }
        }
        if (stats.stalls.isNotEmpty()) {
            println("Stalls (${stats.stalls.size}):")
            for ((answer, result) in stats.stalls) {
                println(
                    "  ${answer.value.uppercase()}: ${result.stall} after " +
                        result.line.joinToString(", ") { it.value.uppercase() },
                )
            }
        }
    }

    private fun replayGames(
        repoRoot: Path,
        p: Player,
    ) {
        val rows =
            Files
                .readAllLines(repoRoot.resolve("games.csv"))
                .drop(1)
                .filter { it.isNotBlank() }
                .map { it.split(",") }
        var compared = 0
        var identical = 0
        var divergent = 0
        for (row in rows) {
            val answerText = row.getOrNull(2)?.trim().orEmpty()
            if (answerText.isEmpty()) continue
            val answer = Word.parse(answerText)
            val result = p.play(answer)
            compared++
            if (replayMatches(row, answer, result)) {
                identical++
            } else {
                divergent++
            }
        }
        println()
        println(
            "Replay: $compared logged games with a known answer; " +
                "$identical lines identical, $divergent divergent.",
        )
    }

    /**
     * Whether the sim's line for one logged game matches
     * what the log records; prints the divergence line
     * when it does not. A log row with a played sequence
     * compares sequence against sequence; a row without
     * one compares only the outcome (won or not, and the
     * guess count of a win).
     */
    private fun replayMatches(
        row: List<String>,
        answer: Word,
        result: Player.Result,
    ): Boolean {
        val simSeq = result.line.map { it.value }
        val playedSeq =
            row
                .getOrNull(6)
                ?.trim()
                .orEmpty()
                .split(";")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
        return if (playedSeq.isNotEmpty()) {
            sequenceMatches(row, answer, playedSeq, simSeq)
        } else {
            summaryMatches(row, answer, result, simSeq)
        }
    }

    private fun sequenceMatches(
        row: List<String>,
        answer: Word,
        playedSeq: List<String>,
        simSeq: List<String>,
    ): Boolean {
        val matches = simSeq == playedSeq
        if (!matches) {
            val firstDiff =
                playedSeq.indices.firstOrNull {
                    it >= simSeq.size || simSeq[it] != playedSeq[it]
                } ?: simSeq.size
            println(
                "#${row[1]} ${answer.value.uppercase()} " +
                    "(${row[0]}): played " +
                    playedSeq.joinToString(", ") { it.uppercase() } +
                    " | sim " +
                    simSeq.joinToString(", ") { it.uppercase() } +
                    " | first divergence at guess ${firstDiff + 1}",
            )
        }
        return matches
    }

    private fun summaryMatches(
        row: List<String>,
        answer: Word,
        result: Player.Result,
        simSeq: List<String>,
    ): Boolean {
        val playedGuesses = row.getOrNull(3)?.trim()?.toIntOrNull()
        val playedWon = row.getOrNull(4)?.trim() == "yes"
        val wonDiffers = result.won != playedWon
        val countDiffers =
            playedWon && playedGuesses != null &&
                result.line.size != playedGuesses
        val matches = !wonDiffers && !countDiffers
        if (!matches) {
            println(
                "#${row[1]} ${answer.value.uppercase()} " +
                    "(${row[0]}): played ${playedGuesses ?: "?"} guesses, " +
                    "won=$playedWon | sim ${result.line.size} guesses, " +
                    "won=${result.won}: " +
                    simSeq.joinToString(", ") { it.uppercase() },
            )
        }
        return matches
    }
}
