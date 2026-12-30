package com.franklinharper.wordle

import com.franklinharper.wordle.core.PrefixState
import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.SlotFate
import com.franklinharper.wordle.core.Tile
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.boardFits
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.core.prefixState
import com.franklinharper.wordle.core.readBoard
import com.franklinharper.wordle.core.shapeCensus
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import java.io.File
import javax.imageio.ImageIO

/** A prefix's fits print as a word list only up to this
 *  many; past it the count alone prints, so an early
 *  prefix cannot flood the sheet. */
private const val MAX_PREFIX_FIT_WORDS = 40

/** A prefix's shape census prints only up to this many
 *  fits; past it (the empty prefix fits the whole guess
 *  list) the census is the global one and serves no
 *  per-prefix analysis. */
private const val MAX_PREFIX_CENSUS_FITS = 1_000

/** The whole board's fits print as a word list only up
 *  to this many; past it the count alone prints, so a
 *  loose board cannot flood the report. */
private const val MAX_SHOWN_BOARD_FITS = 12

/**
 * Board reader: classifies every tile of a board
 * screenshot by pixel sampling and runs the consistency
 * tripwire (Frank, 2026-11-30). The guesses are supplied
 * as an argument — letters are not the failure mode,
 * colors are. Expects a board screenshot (tiles plus an
 * optional timer line), no on-screen keyboard.
 */
class BoardCommand : SuspendingCliktCommand(name = "board") {
    override fun help(context: Context): String = "Read a board screenshot: sample every tile's " +
        "color and check the board is consistent."

    private val imagePath by argument(
        "IMAGE",
        help = "Board screenshot file (png/jpg)",
    )
    private val guessesArg by argument(
        "GUESSES",
        help =
        "The board's guesses, comma-separated, " +
            "top to bottom, e.g. RAISE,COURT,MOTOR",
    )
    private val prefixes by option(
        "--prefixes",
        help =
        "Also print, for every guess, the " +
            "knowledge state built only from the rows " +
            "above it — the sheet a from-the-seat " +
            "analysis is written from",
    ).flag()

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val lists = loadWordLists(repoRoot)
        val image =
            ImageIO.read(File(imagePath))
                ?: error("board reader: cannot read image '$imagePath'")
        val rows = readBoard(image)
        val guesses = guessesArg.split(",").map { Word.parse(it) }
        if (guesses.size != rows.size) {
            error(
                "board reader: ${guesses.size} guesses " +
                    "supplied but the image has ${rows.size} " +
                    "board rows",
            )
        }
        printRows(guesses, rows)
        printConsistency(guesses, rows, lists.guesses)
        if (prefixes) {
            printPrefixes(guesses, rows, lists.guesses)
        }
    }

    /** Every board row: its guess, each tile's color
     *  named per letter, and the row's digit pattern. */
    private fun printRows(
        guesses: List<Word>,
        rows: List<List<Tile>>,
    ) {
        for ((i, guess) in guesses.withIndex()) {
            val cells =
                guess.value.mapIndexed { j, ch ->
                    val status =
                        when (rows[i][j]) {
                            Tile.GREEN -> "green"
                            Tile.YELLOW -> "yellow"
                            Tile.GRAY -> "gray"
                        }
                    "${ch.uppercaseChar()}:$status"
                }
            val digits =
                rows[i].joinToString("") {
                    it.digit.toString()
                }
            println(
                "${i + 1}. ${guess.value.uppercase()}  " +
                    cells.joinToString(" ") + "  [$digits]",
            )
        }
        println()
    }

    /** The consistency tripwire: the words fitting every
     *  row, or the warning that the read is wrong. */
    private fun printConsistency(
        guesses: List<Word>,
        rows: List<List<Tile>>,
        guessList: List<Word>,
    ) {
        val fits = boardFits(guesses, rows, guessList)
        if (fits.isEmpty()) {
            println(
                "INCONSISTENT: no word on the guess list " +
                    "fits this board — the read is wrong " +
                    "somewhere; do not analyze it.",
            )
        } else {
            val shown =
                fits.take(MAX_SHOWN_BOARD_FITS).joinToString(", ") {
                    it.value.uppercase()
                }
            val more =
                if (fits.size > MAX_SHOWN_BOARD_FITS) {
                    " … (${fits.size} total)"
                } else {
                    ""
                }
            println(
                "Dictionary check (not player knowledge) — " +
                    "words fitting every row: $shown$more",
            )
            if (rows.last().all { it == Tile.GREEN }) {
                println(
                    "Last row is all green — the board " +
                        "ends solved.",
                )
            }
        }
    }

    /** The --prefixes sheet: each guess's state built
     *  from the rows above it alone, then the final
     *  state after every row. */
    private fun printPrefixes(
        guesses: List<Word>,
        rows: List<List<Tile>>,
        guessList: List<Word>,
    ) {
        println()
        println("Prefix states (rows above only):")
        for (i in guesses.indices) {
            val state = prefixState(guesses, rows, i)
            printState(
                "Before guess ${i + 1} " +
                    "(${guesses[i].value.uppercase()}):",
                state,
            )
            printFits(
                boardFits(
                    guesses.take(i),
                    rows.take(i),
                    guessList,
                ),
            )
            printFreshLetters(guesses, i)
        }
        printState(
            "After guess ${guesses.size}:",
            prefixState(guesses, rows, guesses.size),
        )
        printFits(boardFits(guesses, rows, guessList))
    }

    /** The letters guess [i] tests that no earlier guess
     *  on the board tested. */
    private fun printFreshLetters(
        guesses: List<Word>,
        i: Int,
    ) {
        val seen =
            guesses
                .take(i)
                .flatMap { it.value.toSet() }
                .toSet()
        val fresh =
            (guesses[i].value.toSet() - seen)
                .sorted()
        println(
            "  Fresh letters tested: " +
                if (fresh.isEmpty()) {
                    "none"
                } else {
                    fresh.joinToString(", ") {
                        it.uppercase()
                    }
                },
        )
    }

    /**
     * The fits of one prefix, printed under that prefix's
     * own state (Frank, 2026-12-13): every count an
     * analysis quotes is printed by the tool under the
     * prefix that produced it, so a set computed for one
     * prefix can no longer be quoted as another prefix's
     * board — the #2003 RENAL error, where the fits of
     * RAISE alone were quoted as the shape distribution
     * of the board RENAL created.
     */
    private fun printFits(fits: List<Word>) {
        val header = "  Fits (dictionary check): ${fits.size}"
        if (fits.size <= MAX_PREFIX_FIT_WORDS) {
            val words =
                fits.joinToString(", ") {
                    it.value.uppercase()
                }
            println(
                if (words.isEmpty()) {
                    header
                } else {
                    "$header — $words"
                },
            )
        } else {
            println(header)
        }
        if (fits.isNotEmpty() &&
            fits.size <= MAX_PREFIX_CENSUS_FITS
        ) {
            val census =
                shapeCensus(fits).joinToString(" · ") { (shape, count) ->
                    "$shape $count"
                }
            println("  Shapes (dictionary check): $census")
        }
    }

    private fun slotLine(state: PrefixState): String = state
        .slotFates()
        .mapIndexed { i, fate ->
            when (fate) {
                is SlotFate.Green -> {
                    "${i + 1} green ${fate.letter.uppercase()}"
                }

                is SlotFate.Forced -> {
                    "${i + 1} forced ${fate.letter.uppercase()}"
                }

                SlotFate.Open -> {
                    "${i + 1} open"
                }
            }
        }.joinToString(" · ")

    private fun printState(
        title: String,
        state: PrefixState,
    ) {
        println(title)
        if (state.isEmpty) {
            println("  No information yet.")
            println("  Slots: ${slotLine(state)}")
            return
        }
        val greens =
            state.greens.entries
                .sortedBy { it.key }
                .joinToString(", ") {
                    "${it.value.uppercase()}@${it.key + 1}"
                }
        println("  Greens: ${greens.ifEmpty { "—" }}")
        println("  Slots: ${slotLine(state)}")
        val floating = state.floating()
        if (floating.isEmpty()) {
            println("  Floating: —")
        } else {
            val parts =
                floating.entries
                    .sortedBy { it.key }
                    .joinToString("; ") { (letter, slots) ->
                        val min = state.minCounts[letter] ?: 1
                        "${letter.uppercase()} (≥$min) — slots " +
                            slots.joinToString(", ") {
                                (it + 1).toString()
                            }
                    }
            println("  Floating: $parts")
        }
        val exact =
            state.caps
                .filterValues { it > 0 }
                .entries
                .sortedBy { it.key }
                .joinToString(", ") {
                    "${it.key.uppercase()}=${it.value}"
                }
        if (exact.isNotEmpty()) {
            println("  Exact counts: $exact")
        }
        val dead =
            state.dead.sorted().joinToString(", ") {
                it.uppercase()
            }
        println("  Dead: ${dead.ifEmpty { "—" }}")
    }
}
