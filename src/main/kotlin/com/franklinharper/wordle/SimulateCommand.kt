package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.deck.DeckBuild
import com.franklinharper.wordle.sim.Player
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import java.nio.file.Files
import java.nio.file.Path

/**
 * The strategy simulator (grilled with Frank, 2026-12-01):
 * plays strategy.md as written, in code, so a walkthrough
 * is generated rather than hand-derived.
 *
 *  - `simulate SAUCE` prints the full step-by-step trace.
 *  - `simulate --all` plays every answer and reports the
 *    algorithm's measured numbers, with the Step 2
 *    threshold swept and a scan-recognition comparison.
 *  - `simulate --replay` sets the sim's line beside the
 *    line Frank actually played for every logged game in
 *    games.csv (a report, not a gate).
 */
class SimulateCommand : SuspendingCliktCommand(name = "simulate") {
    override fun help(context: Context): String =
        "Play the strategy in code: trace one answer, " +
            "measure the whole corpus, or replay logged games."

    private val answerArg by argument(
        "ANSWER",
        help = "The answer to play against, e.g. SAUCE",
    ).optional()

    private val all by option(
        "--all",
        help = "Play every answer in answers.txt and report the statistics",
    ).flag()

    private val replay by option(
        "--replay",
        help = "Compare the sim's line with Frank's played line for every logged game",
    ).flag()

    private val threshold by option(
        "--threshold",
        help = "Step 2 boundary: more guess-list fits than this → Step 3 probes",
    ).int().default(2)

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val lists = loadWordLists(repoRoot)
        val build = DeckBuild(repoRoot)
        val pool = (lists.answers + listOf(Word("dreck"), Word("parch"))).distinct()
        fun makePlayer(
            t: Int = threshold,
            scanWords: List<Word> = lists.guesses,
            trace: (String) -> Unit = {},
        ) = Player(
            pool = pool,
            guesses = lists.guesses,
            table = build.table,
            chant = build.chant,
            threshold = t,
            scanWords = scanWords,
            trace = trace,
        )
        when {
            all -> corpus(lists.answers, lists.guesses, pool) { t, scan ->
                makePlayer(t, scan)
            }
            replay -> replayGames(repoRoot, makePlayer())
            answerArg != null -> {
                val answer = Word.parse(answerArg!!)
                require(answer in lists.guesses) {
                    "'$answerArg' is not a word the game accepts as a guess"
                }
                val lines = mutableListOf<String>()
                val result = makePlayer(trace = { lines += it }).play(answer)
                println("== ${answer.value.uppercase()} ==")
                lines.forEach { println(it) }
                println()
                println(outcomeLine(result))
            }
            else -> println("Give an answer, --all, or --replay.")
        }
    }

    private fun outcomeLine(result: Player.Result): String {
        val line = result.line.joinToString(", ") { it.value.uppercase() }
        return when {
            result.stall != null ->
                "STALLED after ${result.line.size} guesses " +
                    "(${result.stall}): $line"
            result.won -> "Solved in ${result.line.size}: $line"
            else -> "Lost in 6: $line"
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
        makePlayer: (Int) -> Player,
        t: Int,
    ): Stats {
        val p = makePlayer(t)
        var solved = 0
        var guessTotal = 0
        val distribution = sortedMapOf<Int, Int>()
        val losses = mutableListOf<Pair<Word, Player.Result>>()
        val stalls = mutableListOf<Pair<Word, Player.Result>>()
        for (answer in answers) {
            val result = p.play(answer)
            when {
                result.stall != null -> stalls += answer to result
                result.won -> {
                    solved++
                    guessTotal += result.line.size
                    distribution[result.line.size] =
                        (distribution[result.line.size] ?: 0) + 1
                }
                else -> losses += answer to result
            }
            if (!result.won) guessTotal += 7
        }
        return Stats(
            solved, answers.size,
            guessTotal.toDouble() / answers.size,
            distribution, losses, stalls,
        )
    }

    private fun corpus(
        answers: List<Word>,
        guesses: List<Word>,
        pool: List<Word>,
        makePlayer: (Int, List<Word>) -> Player,
    ) {
        val stats = runCorpus(answers, { t -> makePlayer(t, guesses) }, threshold)
        println("Corpus: ${stats.total} answers, threshold $threshold")
        println(
            "Solved: ${stats.solved} " +
                "(${"%.1f".format(100.0 * stats.solved / stats.total)}%)"
        )
        println(
            "Average guesses (a loss counts 7, Frank's convention): " +
                "%.2f".format(stats.avgLossCounts7)
        )
        println(
            "Distribution: " + stats.distribution.entries
                .joinToString("  ") { "${it.key}:${it.value}" }
        )
        if (stats.losses.isNotEmpty()) {
            println("Losses (${stats.losses.size}):")
            for ((answer, result) in stats.losses) {
                println(
                    "  ${answer.value.uppercase()}: " +
                        result.line.joinToString(", ") { it.value.uppercase() }
                )
            }
        }
        if (stats.stalls.isNotEmpty()) {
            println("Stalls (${stats.stalls.size}):")
            for ((answer, result) in stats.stalls) {
                println(
                    "  ${answer.value.uppercase()}: ${result.stall} after " +
                        result.line.joinToString(", ") { it.value.uppercase() }
                )
            }
        }
        println()
        println("Threshold sensitivity (Step 2 boundary):")
        // Sweep values: 6 and 8 sit just above the endgame
        // counts, 10 was the grilled starting value, 15 and
        // 20 show the cost of staying in Step 3 longer. The
        // shipped default is picked from this sweep.
        for (t in listOf(6, 8, 10, 15, 20)) {
            val s = runCorpus(answers, { makePlayer(it, guesses) }, t)
            println(
                "  T=$t: solved ${s.solved}/${s.total} " +
                    "(${"%.1f".format(100.0 * s.solved / s.total)}%), " +
                    "avg ${"%.2f".format(s.avgLossCounts7)}, " +
                    "stalls ${s.stalls.size}"
            )
        }
        println()
        println("Scan recognition comparison (scans recognising pool words only):")
        val poolScan = runCorpus(answers, { t -> makePlayer(t, pool) }, threshold)
        println(
            "  solved ${poolScan.solved}/${poolScan.total} " +
                "(${"%.1f".format(100.0 * poolScan.solved / poolScan.total)}%), " +
                "avg ${"%.2f".format(poolScan.avgLossCounts7)}, " +
                "stalls ${poolScan.stalls.size}"
        )
    }

    private fun replayGames(repoRoot: Path, p: Player) {
        val rows = Files.readAllLines(repoRoot.resolve("games.csv"))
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
            val playedSeq = row.getOrNull(6)?.trim().orEmpty()
                .split(";")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            val result = p.play(answer)
            val simSeq = result.line.map { it.value }
            compared++
            if (playedSeq.isNotEmpty()) {
                if (simSeq == playedSeq) {
                    identical++
                } else {
                    divergent++
                    val firstDiff = playedSeq.indices.firstOrNull {
                        it >= simSeq.size || simSeq[it] != playedSeq[it]
                    } ?: simSeq.size
                    println(
                        "#${row[1]} ${answer.value.uppercase()} " +
                            "(${row[0]}): played " +
                            playedSeq.joinToString(", ") { it.uppercase() } +
                            " | sim " +
                            simSeq.joinToString(", ") { it.uppercase() } +
                            " | first divergence at guess ${firstDiff + 1}"
                    )
                }
            } else {
                val playedGuesses = row.getOrNull(3)?.trim()?.toIntOrNull()
                val playedWon = row.getOrNull(4)?.trim() == "yes"
                if (result.won != playedWon ||
                    (playedWon && playedGuesses != null &&
                        result.line.size != playedGuesses)
                ) {
                    divergent++
                    println(
                        "#${row[1]} ${answer.value.uppercase()} " +
                            "(${row[0]}): played ${playedGuesses ?: "?"} guesses, " +
                            "won=$playedWon | sim ${result.line.size} guesses, " +
                            "won=${result.won}: " +
                            simSeq.joinToString(", ") { it.uppercase() }
                    )
                } else {
                    identical++
                }
            }
        }
        println()
        println(
            "Replay: $compared logged games with a known answer; " +
                "$identical lines identical, $divergent divergent."
        )
    }
}
