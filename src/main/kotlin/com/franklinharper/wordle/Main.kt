package com.franklinharper.wordle

import com.github.ajalt.clikt.command.main
import com.github.ajalt.clikt.core.subcommands

suspend fun main(args: Array<String>) {
    // Print in UTF-8 on every platform: the reports use block/emoji
    // glyphs, and the JVM's default charset follows the OS locale
    // (US-ASCII under a POSIX locale would mangle them to '?').
    System.setOut(
        java.io.PrintStream(
            java.io.FileOutputStream(java.io.FileDescriptor.out),
            true,
            Charsets.UTF_8,
        ),
    )
    return WordleCommand()
        .subcommands(
            PatternsCommand(),
            AnalysisCommand(),
            FetchCommand(),
            DeckCommand(),
            PairsDeckCommand(),
            Guess2DeckCommand(),
            BoardCommand(),
            SimulateCommand(),
            ShapeCommand(),
            RankCommand(),
            FitCommand(),
        )
        .main(args)
}
