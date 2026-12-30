package com.franklinharper.wordle.deck

import com.franklinharper.wordle.sim.Player

/**
 * The pair scan's memorization layer (2026-12-02 deck
 * grill, Q5/Q10/Q11): one full-recall card per drilled
 * head — the 21 heads with at least five seconds — plus
 * ladder cards for the seven long lists. The seconds
 * are chunked by the chant's own method: chunks of
 * four, a boundary shifted a letter either way when
 * that turns a lump into something pronounceable. The
 * chunk table below is asserted against the code's
 * PAIR_TABLE at build time, so the deck and the scan
 * can never hold different lists.
 */

// Ladder cards are built only for heads with at
// least this many seconds — the long lists.
private const val LADDER_MIN_SECONDS = 16
internal val pairChunks: Map<Char, List<String>> =
    mapOf(
        'e' to listOf("RALN", "ETDS", "CPMV", "IYGF", "WXBK"),
        'a' to listOf("LRNS", "TCDI", "MPKV", "BUGY", "WFZX"),
        'r' to listOf("EAOI", "UYTD", "RNSG", "KLCM", "VPB"),
        'o' to listOf("RNUO", "TWLS", "DMVA", "CPIK", "BYFG", "XZ"),
        't' to listOf("EHAO", "RYIT", "UCW"),
        'i' to listOf("NLC", "TDSR", "EGMV", "OFAP", "XBZK"),
        'l' to listOf("EAOY", "LIUT", "DKVS", "CPM"),
        's' to listOf("THEP", "SCAL", "IOYW", "KNUM"),
        'n' to listOf("EGT", "KADO", "ICYN", "US"),
        'u' to listOf("NSRT", "MLEI", "DCGA", "PBF"),
        'c' to listOf("HARK", "OELU", "TIY"),
        'y' to listOf("ELOI", "APM"),
        'h' to listOf("AOEI", "UYTR"),
        'd' to listOf("EY", "RIOA", "GDUL"),
        'p' to listOf("EIAO", "RLUY", "THPS"),
        'm' to listOf("AE", "OIPU", "BYM"),
        'g' to listOf("ERAO", "ULHI", "YNG"),
        'b' to listOf("ELR", "OAUI", "YB"),
        'f' to listOf("LIER", "FOTA", "UY"),
        'k' to listOf("EY", "INA"),
        'w' to listOf("EIA", "OHNR", "LD"),
        'v' to listOf("EI", "OAY"),
    )

/** The drilled heads: pair-table heads with at least
 * five seconds, in the chant's order. */
internal fun DeckBuild.drilledHeads(): List<Char> {
    val heads =
        Player.PAIR_TABLE
            .filterValues { it.length >= 5 }
            .keys
    return chant.lowercase().toList().filter { it in heads }
}

internal fun DeckBuild.buildPairMemory() {
    val table = Player.PAIR_TABLE
    val drilledHeads = drilledHeads()
    if (pairChunks.keys != drilledHeads.toSet()) {
        fail(
            "error: pair chunk table covers " +
                "${pairChunks.keys.sorted()}, expected the " +
                "drilled heads ${drilledHeads.sorted()}",
        )
    }
    for (head in drilledHeads) {
        val chunks = pairChunks.getValue(head)
        val joined = chunks.joinToString("")
        if (joined != table.getValue(head).uppercase()) {
            fail(
                "error: pair chunks for head $head spell " +
                    "'$joined', but the pair table says " +
                    "'${table.getValue(head)}'",
            )
        }
        // Ladder cards (the long lists only, 16+
        // seconds) come first and the full-recall card
        // closes the head — the complete scan comes
        // after its ladders (Frank, 2026-12-05). A
        // first-chunk card opens each ladder, so the
        // chunk every rung gives away is drilled cold
        // too (Frank, 2026-12-05, as on the chant and
        // the triple lists).
        if (table.getValue(head).length >= LADDER_MIN_SECONDS) {
            add(
                "pairfirst:$head",
                wrap(
                    bodyDiv(
                        "Pair scan head: ${head.uppercase()}",
                    ) +
                        bodyDiv(
                            "What is the first chunk of seconds?",
                        ),
                ),
                wrap(bodyDiv("<b>${chunks[0]}</b>")),
            )
            for (k in 1 until chunks.size) {
                val (front, back) =
                    ladderPair(
                        chunks,
                        k,
                        "Pair scan head ${head.uppercase()} &mdash; " +
                            "what's the next chunk of seconds?",
                    )
                add("pairladder:$head:$k", front, back)
            }
        }
        add(
            "pairmem:$head",
            wrap(
                bodyDiv("Pair scan head: ${head.uppercase()}") +
                    bodyDiv("Seconds, in order?"),
            ),
            wrap(bodyDiv(chunks.joinToString(SEPARATOR))),
        )
    }
}
