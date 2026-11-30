package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Tile
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.boardFits
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.core.readBoard
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import java.io.File
import javax.imageio.ImageIO

/**
 * Board reader: classifies every tile of a board
 * screenshot by pixel sampling and runs the consistency
 * tripwire (Frank, 2026-11-30). The guesses are supplied
 * as an argument — letters are not the failure mode,
 * colors are. Expects a board screenshot (tiles plus an
 * optional timer line), no on-screen keyboard.
 */
class BoardCommand : SuspendingCliktCommand(name = "board") {
    override fun help(context: Context): String =
        "Read a board screenshot: sample every tile's " +
            "color and check the board is consistent."

    private val imagePath by argument(
        "IMAGE", help = "Board screenshot file (png/jpg)"
    )
    private val guessesArg by argument(
        "GUESSES",
        help = "The board's guesses, comma-separated, " +
            "top to bottom, e.g. RAISE,COURT,MOTOR",
    )

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val lists = loadWordLists(repoRoot)
        val image = ImageIO.read(File(imagePath))
            ?: error("board reader: cannot read image '$imagePath'")
        val rows = readBoard(image)
        val guesses = guessesArg.split(",").map { Word.parse(it) }
        if (guesses.size != rows.size) {
            error(
                "board reader: ${guesses.size} guesses " +
                    "supplied but the image has ${rows.size} " +
                    "board rows"
            )
        }
        for ((i, guess) in guesses.withIndex()) {
            val cells = guess.value.mapIndexed { j, ch ->
                val status = when (rows[i][j]) {
                    Tile.GREEN -> "green"
                    Tile.YELLOW -> "yellow"
                    Tile.GRAY -> "gray"
                }
                "${ch.uppercaseChar()}:$status"
            }
            val digits = rows[i].joinToString("") {
                it.digit.toString()
            }
            println(
                "${i + 1}. ${guess.value.uppercase()}  " +
                    cells.joinToString(" ") + "  [$digits]"
            )
        }
        println()
        val fits = boardFits(guesses, rows, lists.guesses)
        if (fits.isEmpty()) {
            println(
                "INCONSISTENT: no word on the guess list " +
                    "fits this board — the read is wrong " +
                    "somewhere; do not analyze it."
            )
        } else {
            val shown = fits.take(12).joinToString(", ") {
                it.value.uppercase()
            }
            val more = if (fits.size > 12) {
                " … (${fits.size} total)"
            } else {
                ""
            }
            println("Fits: $shown$more")
            if (rows.last().all { it == Tile.GREEN }) {
                println(
                    "Last row is all green — the board " +
                        "ends solved."
                )
            }
        }
    }
}
