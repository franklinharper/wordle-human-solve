package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.deck.DeckError
import com.franklinharper.wordle.deck.DeckGenerator
import com.franklinharper.wordle.deck.deckHtml
import com.franklinharper.wordle.deck.deckMarkdown
import com.franklinharper.wordle.deck.writeApkg
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import java.nio.file.Files

/** Build the Wordle Anki deck (wordle.apkg) in the repo root. */
class DeckCommand : SuspendingCliktCommand(name = "deck") {
    override fun help(context: Context): String = "Generate the Wordle Anki deck (wordle.apkg)."

    private val markdown by option(
        "--markdown",
        help = "Also write wordle-deck.md, a text listing of every card.",
    ).flag()

    private val html by option(
        "--html",
        help =
            "Also write wordle-deck.html, every card rendered " +
                "exactly as Anki shows it, numbered for review.",
    ).flag()

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        val notes =
            try {
                DeckGenerator.build(repoRoot)
            } catch (e: DeckError) {
                System.err.println(e.message)
                throw ProgramResult(1)
            }
        writeApkg(notes, repoRoot.resolve("wordle.apkg"))
        println("Wrote wordle.apkg: ${notes.size} cards in deck 'Wordle'")
        if (markdown) {
            Files.writeString(
                repoRoot.resolve("wordle-deck.md"),
                deckMarkdown(notes),
            )
            println("Wrote wordle-deck.md: ${notes.size} cards listed")
        }
        if (html) {
            Files.writeString(
                repoRoot.resolve("wordle-deck.html"),
                deckHtml(notes),
            )
            println("Wrote wordle-deck.html: ${notes.size} cards rendered")
        }
    }
}
