package com.franklinharper.wordle.core

/**
 * The Step 3 triple scan, shared by the simulator
 * and the deck's mirror of it (2026-12-04 review
 * F1: the scan used to be implemented twice, once
 * per engine, and a rule change had to be made in
 * both). The inventories themselves stay in Player,
 * the single source strategy.md points at; callers
 * pass them in.
 *
 * The rule (strategy.md, Step 3): when a whole
 * window — slots 1–3 or 3–5 — is open, nothing
 * pinned or seated in it, the scan runs before the
 * chant fill. Windows are tried openings first, then
 * endings; within a window, triples in inventory
 * order, skipping any that carries a dead letter;
 * the first triple a seated completion carries
 * wins, and among its carriers the play is the
 * first in surface order (the completions' letters
 * at the open slots, ranked by the chant).
 */

/** The candidates that respect a seating. */
fun seatedFits(
    candidates: List<String>,
    seating: Map<Int, Char>,
): List<String> = candidates.filter { word ->
    seating.all { (slot, ch) -> word[slot] == ch }
}

/** A scan hit: the window and triple that fired,
 * the play, and the triples tried before the hit
 * in that window (triple to whether it was dead). */
data class TripleScanHit(
    val window: List<Int>,
    val triple: String,
    val word: String,
    val tried: List<Pair<String, Boolean>>,
)

fun step3TripleScan(
    candidates: List<String>,
    seating: Map<Int, Char>,
    openSlots: List<Int>,
    absent: Set<Char>,
    chantRank: Map<Char, Int>,
    openings: List<String>,
    endings: List<String>,
): TripleScanHit? {
    val seated = seatedFits(candidates, seating)
    for ((window, triples) in listOf(
        listOf(0, 1, 2) to openings,
        listOf(2, 3, 4) to endings,
    )) {
        if (!window.all { it in openSlots }) continue
        val tried = mutableListOf<Pair<String, Boolean>>()
        for (triple in triples) {
            if (triple.any { it in absent }) {
                tried += triple to true
                continue
            }
            val hits = seated.filter { w ->
                window.indices.all { i ->
                    w[window[i]] == triple[i]
                }
            }
            if (hits.isNotEmpty()) {
                val word = hits.minWithOrNull { a, b ->
                    var result = 0
                    for (slot in openSlots) {
                        result = chantRank.getValue(a[slot])
                            .compareTo(chantRank.getValue(b[slot]))
                        if (result != 0) break
                    }
                    result
                }!!
                return TripleScanHit(window, triple, word, tried)
            }
            tried += triple to false
        }
    }
    return null
}
