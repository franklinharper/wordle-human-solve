package com.franklinharper.wordle

import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.shapeOf
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple

/**
 * The shape of a word in the shape alphabet (see
 * [shapeOf]), printed by the tool so an analysis never
 * derives one by eye: hand-classifying VISTA as CVCVC
 * instead of CVCCV is the failure this command exists
 * to remove (game #2004, 2026-12-14).
 */
class ShapeCommand : SuspendingCliktCommand(name = "shape") {
    override fun help(context: Context): String = "Print the shape (C/V/Y pattern) of each word."

    private val words by argument(
        "WORD",
        help = "Words to classify, e.g. VISTA.",
    ).multiple(required = true)

    override suspend fun run() {
        for (line in shapeLines(words)) println(line)
    }
}

/** One "WORD SHAPE" line per input word, in input order. */
internal fun shapeLines(words: List<String>): List<String> = words.map { raw ->
    val word = Word.parse(raw)
    "${word.value.uppercase()} ${shapeOf(word)}"
}
