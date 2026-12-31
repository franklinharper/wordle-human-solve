package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.deck.DeckError
import com.franklinharper.wordle.deck.PAIRS_DECK_NAME
import com.franklinharper.wordle.deck.PAIRS_IDENTITY
import com.franklinharper.wordle.deck.PairsDeck
import com.franklinharper.wordle.deck.deckHtml
import com.franklinharper.wordle.deck.deckMarkdown
import com.franklinharper.wordle.deck.writeApkg
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import java.nio.file.Files

/** Build the closing-pair Anki deck (wordle-pairs.apkg) in the repo root. */
class PairsDeckCommand : SuspendingCliktCommand(name = "pairs-deck") {
    override fun help(context: Context): String = "Generate the closing-pair Anki deck (wordle-pairs.apkg)."

    private val markdown by option(
        "--markdown",
        help = "Also write wordle-pairs.md, a text listing of every card.",
    ).flag()

    private val html by option(
        "--html",
        help =
        "Also write wordle-pairs.html, every card rendered " +
            "exactly as Anki shows it, numbered for review.",
    ).flag()

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        val notes =
            try {
                PairsDeck.build(repoRoot)
            } catch (e: DeckError) {
                log(e.message.toString())
                throw ProgramResult(1)
            }
        writeApkg(notes, repoRoot.resolve("wordle-pairs.apkg"), PAIRS_IDENTITY)
        println("Wrote wordle-pairs.apkg: ${notes.size} cards in deck '$PAIRS_DECK_NAME'")
        if (markdown) {
            Files.writeString(
                repoRoot.resolve("wordle-pairs.md"),
                deckMarkdown(notes),
            )
            println("Wrote wordle-pairs.md: ${notes.size} cards listed")
        }
        if (html) {
            Files.writeString(
                repoRoot.resolve("wordle-pairs.html"),
                deckHtml(notes),
            )
            println("Wrote wordle-pairs.html: ${notes.size} cards rendered")
        }
    }
}
