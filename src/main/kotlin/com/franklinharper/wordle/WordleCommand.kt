package com.franklinharper.wordle

import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context

/** Root command: `wordle <subcommand>`. */
class WordleCommand : SuspendingCliktCommand(name = "wordle") {
    override fun help(context: Context): String = "Wordle analysis tools: pattern queries, word-list refresh, " +
        "letter/opening analysis, guess ranking, and the Anki deck generator."

    override suspend fun run() = Unit
}
