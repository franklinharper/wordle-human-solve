package com.franklinharper.wordle.deck

import com.franklinharper.wordle.sim.Player

/**
 * The triple scan's memorization layer (2026-12-02 deck
 * grill, Q6/Q12): the endings grouped by family — the
 * CH family, the H-ending family, and the residue —
 * chunked 4+4+2, and the openings in alphabetical
 * order, chunked 3+3. Ladder cards build each list up;
 * a full-recall card closes it. The chunk tables are
 * asserted against the code's TRIPLES inventories at
 * build time.
 */
internal val tripleEndingChunks: List<List<String>> = listOf(
    listOf("TCH", "NCH", "RCH", "LCH"),
    listOf("RTH", "NTH", "MPH", "RSH"),
    listOf("RST", "GHT"),
)

internal val tripleOpeningChunks: List<List<String>> = listOf(
    listOf("SCR", "SHR", "SPL"),
    listOf("SPR", "STR", "THR"),
)

internal fun DeckBuild.buildTripleMemory() {
    // Coverage is a set comparison: the ending chunks
    // deliberately regroup the code's frequency-ordered
    // inventory by family (Q12). The openings stay an
    // exact-order comparison — Q12 made them alphabetical
    // in the code itself.
    if (tripleEndingChunks.flatten().toSet() !=
        Player.TRIPLES_ENDINGS.map { it.uppercase() }.toSet() ||
        tripleEndingChunks.flatten().size !=
        Player.TRIPLES_ENDINGS.size
    ) {
        fail(
            "error: triple ending chunks spell " +
                "${tripleEndingChunks.flatten()}, but the " +
                "code's endings are ${Player.TRIPLES_ENDINGS}"
        )
    }
    if (tripleOpeningChunks.flatten() !=
        Player.TRIPLES_OPENINGS.map { it.uppercase() }
    ) {
        fail(
            "error: triple opening chunks spell " +
                "${tripleOpeningChunks.flatten()}, but the " +
                "code's openings are ${Player.TRIPLES_OPENINGS}"
        )
    }
    fun ladder(
        roleBase: String,
        chunks: List<List<String>>,
        label: String,
    ) {
        val chunkText = chunks.map { it.joinToString(" ") }
        for (k in 1 until chunkText.size) {
            val (front, back) = ladderPair(
                chunkText, k,
                "Triple scan $label &mdash; what's the next chunk?",
            )
            add("$roleBase:ladder:$k", front, back)
        }
        add(
            "$roleBase:full",
            wrap(bodyDiv("Recite the triple scan $label, in order.")),
            wrap(bodyDiv(chunkText.joinToString(SEPARATOR))),
        )
    }
    ladder("triplemem:endings", tripleEndingChunks, "endings")
    ladder("triplemem:openings", tripleOpeningChunks, "openings")
}
