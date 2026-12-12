package com.franklinharper.wordle.deck

import com.franklinharper.wordle.sim.Player

/**
 * The triple scan's memorization layer (2026-12-02 deck
 * grill, Q6/Q12): the endings grouped strictly by
 * family — the _CH family, the _TH family, the _HT
 * family, and the residue — chunked 4+2+1+3 (Frank,
 * 2026-12-05: first chunk the _CH family, then chunks
 * by other families), and the openings in alphabetical
 * order, chunked 3+3. A first-chunk card opens each
 * list (Frank, 2026-12-05: the first chunk is drilled
 * cold, not just given on rung 1), ladder cards build
 * it up, and a full-recall card closes it. The chunk
 * tables are asserted against the code's TRIPLES
 * inventories at build time.
 */
internal val tripleEndingChunks: List<List<String>> =
    listOf(
        listOf("TCH", "NCH", "RCH", "LCH"),
        listOf("RTH", "NTH"),
        listOf("GHT"),
        listOf("RST", "MPH", "RSH"),
    )

/** The family each endings chunk belongs to, in
 * chunk order — named on the first and ladder backs. */
internal val tripleEndingFamilies: List<String> =
    listOf(
        "the _CH family",
        "the _TH family",
        "the _HT family",
        "the residue",
    )

internal val tripleOpeningChunks: List<List<String>> =
    listOf(
        listOf("SCR", "SHR", "SPL"),
        listOf("SPR", "STR", "THR"),
    )

internal fun DeckBuild.buildTripleMemory() {
    // Exact-order comparisons: the code's inventories
    // run in the order the deck teaches — the openings
    // alphabetical (Q12), the endings by family since
    // 2026-12-06 (review F4, option c) — so the chunks
    // must spell them exactly.
    if (tripleEndingChunks.flatten() !=
        Player.TRIPLES_ENDINGS.map { it.uppercase() }
    ) {
        fail(
            "error: triple ending chunks spell " +
                "${tripleEndingChunks.flatten()}, but the " +
                "code's endings are ${Player.TRIPLES_ENDINGS}",
        )
    }
    if (tripleOpeningChunks.flatten() !=
        Player.TRIPLES_OPENINGS.map { it.uppercase() }
    ) {
        fail(
            "error: triple opening chunks spell " +
                "${tripleOpeningChunks.flatten()}, but the " +
                "code's openings are ${Player.TRIPLES_OPENINGS}",
        )
    }

    fun ladder(
        roleBase: String,
        chunks: List<List<String>>,
        label: String,
        families: List<String> = emptyList(),
    ) {
        val chunkText = chunks.map { it.joinToString(" ") }

        fun familyLine(k: Int): String =
            if (families.isNotEmpty()) {
                promptDiv(families[k])
            } else {
                ""
            }
        add(
            "$roleBase:first",
            wrap(
                bodyDiv(
                    "What is the first chunk of the " +
                        "triple scan $label?",
                ),
            ),
            wrap(
                bodyDiv("<b>${chunkText[0]}</b>") + familyLine(0),
            ),
        )
        for (k in 1 until chunkText.size) {
            val (front, back) =
                ladderPair(
                    chunkText,
                    k,
                    "Triple scan $label &mdash; what's the next chunk?",
                    backSuffix = familyLine(k),
                )
            add("$roleBase:ladder:$k", front, back)
        }
        add(
            "$roleBase:full",
            wrap(bodyDiv("Recite the triple scan $label, in order.")),
            wrap(bodyDiv(chunkText.joinToString(SEPARATOR))),
        )
    }
    ladder(
        "triplemem:endings",
        tripleEndingChunks,
        "endings",
        tripleEndingFamilies,
    )
    ladder("triplemem:openings", tripleOpeningChunks, "openings")
}
