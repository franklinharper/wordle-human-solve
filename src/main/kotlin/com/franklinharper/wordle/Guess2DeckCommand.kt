package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.deck.DeckError
import com.franklinharper.wordle.deck.GUESS2_DECK_NAME
import com.franklinharper.wordle.deck.GUESS2_IDENTITY
import com.franklinharper.wordle.deck.Guess2Deck
import com.franklinharper.wordle.deck.deckHtml
import com.franklinharper.wordle.deck.deckMarkdown
import com.franklinharper.wordle.deck.writeApkg
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import java.nio.file.Files

/** Build the guess-2 table Anki deck (wordle-guess2.apkg) in the repo root. */
class Guess2DeckCommand : SuspendingCliktCommand(name = "guess2-deck") {
    override fun help(context: Context): String = "Generate the guess-2 table Anki deck (wordle-guess2.apkg)."

    private val markdown by option(
        "--markdown",
        help = "Also write wordle-guess2.md, a text listing of every card.",
    ).flag()

    private val html by option(
        "--html",
        help =
        "Also write wordle-guess2.html, every card rendered " +
            "exactly as Anki shows it, numbered for review.",
    ).flag()

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        val notes =
            try {
                Guess2Deck.build(repoRoot)
            } catch (e: DeckError) {
                log(e.message.toString())
                throw ProgramResult(1)
            }
        writeApkg(notes, repoRoot.resolve("wordle-guess2.apkg"), GUESS2_IDENTITY)
        println("Wrote wordle-guess2.apkg: ${notes.size} cards in deck '$GUESS2_DECK_NAME'")
        if (markdown) {
            Files.writeString(
                repoRoot.resolve("wordle-guess2.md"),
                deckMarkdown(notes),
            )
            println("Wrote wordle-guess2.md: ${notes.size} cards listed")
        }
        if (html) {
            Files.writeString(
                repoRoot.resolve("wordle-guess2.html"),
                deckHtml(notes),
            )
            println("Wrote wordle-guess2.html: ${notes.size} cards rendered")
        }
    }
}
