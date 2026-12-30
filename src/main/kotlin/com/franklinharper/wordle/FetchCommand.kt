package com.franklinharper.wordle

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.fetch.RefreshOutcome
import com.franklinharper.wordle.fetch.attemptRefresh
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

// How many added or removed guess words the summary names
// before trailing off with "...".
private const val MAX_LISTED_GUESS_CHANGES = 10

// How many newly observed answers the summary names.
private const val MAX_LISTED_NEW_ANSWERS = 20

/** Refresh the word lists from the NYT (fetch_wordle_words.py's CLI). */
class FetchCommand : SuspendingCliktCommand(name = "fetch") {
    override fun help(context: Context): String = "Re-download the valid-guess list and " +
        "forward-collect daily solutions."

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        val today = LocalDate.now(ZoneId.of("America/Los_Angeles"))
        println("Wordle word lists, refreshed $today (America/Los_Angeles):\n")

        val summary =
            when (val outcome = attemptRefresh(repoRoot)) {
                is RefreshOutcome.Ok -> {
                    outcome.summary
                }

                is RefreshOutcome.Failed -> {
                    fail(
                        "${outcome.label}: ${outcome.detail}\n" +
                            "  Hint: ${outcome.hint}",
                    )
                }
            }

        val g = summary.guesses
        val a = summary.answers
        println(
            "  valid guesses: %,d words (+%d added, -%d removed)".format(
                Locale.US,
                g.count,
                g.added.size,
                g.removed.size,
            ),
        )
        if (g.added.isNotEmpty()) {
            println(
                "    added: ${g.added.take(MAX_LISTED_GUESS_CHANGES).joinToString(", ")}" +
                    if (g.added.size > MAX_LISTED_GUESS_CHANGES) "..." else "",
            )
        }
        if (g.removed.isNotEmpty()) {
            println(
                "    removed: ${g.removed.take(MAX_LISTED_GUESS_CHANGES).joinToString(", ")}" +
                    if (g.removed.size > MAX_LISTED_GUESS_CHANGES) "..." else "",
            )
        }
        println(
            "  valid answers: %,d words (+%d newly observed, %d days checked)".format(
                Locale.US,
                a.count,
                a.added.size,
                a.checked,
            ),
        )
        for ((word, date) in a.added.take(MAX_LISTED_NEW_ANSWERS)) {
            println("    + $word (first seen $date)")
        }
        if (a.added.size > MAX_LISTED_NEW_ANSWERS) {
            println("    ... and ${a.added.size - MAX_LISTED_NEW_ANSWERS} more")
        }

        if (!summary.changed) {
            println("\n  lists unchanged; files left as-is (freshness clock reset).")
        } else {
            println("\n  updated: word lists changed -- consider committing.")
        }
    }

    private fun fail(msg: String): Nothing {
        log("  ERROR: $msg")
        log("  Keeping existing word lists unchanged.")
        throw ProgramResult(1)
    }
}
