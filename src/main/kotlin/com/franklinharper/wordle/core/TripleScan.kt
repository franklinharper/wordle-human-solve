package com.franklinharper.wordle.core

/**
 * The triple scans, shared by the simulator and the
 * deck's mirror of them (2026-12-04 review F1: the
 * Step 3 scan used to be implemented twice, once per
 * engine; 2026-12-05 review F2: Player's Step 4 scan
 * hand-rolled the same loop a third time — both now
 * run through [tripleScanWindow]). The inventories
 * themselves stay in Player, the single source
 * strategy.md points at; callers pass them in.
 *
 * The rule (strategy.md, Steps 3–4): triples in
 * inventory order, skipping any that carries a dead
 * letter; the first triple a candidate carries wins,
 * and among its carriers the play is the first in
 * surface order (the candidates' letters at the open
 * slots, ranked by the chant). Outcomes carry the
 * tried triples even on a miss, so callers can trace
 * what was tried (2026-12-05 review F1: the first
 * extraction returned them only on a hit, and the
 * simulator's miss traces silently disappeared).
 */

// The two whole windows the Step 3 scan can enter:
// slots 1–3 and slots 3–5 (0-based).
private val OPENING_WINDOW = (0..2).toList()
private val ENDING_WINDOW = (2..LAST_SLOT).toList()

/** The candidates that respect a seating. */
fun seatedFits(
    candidates: List<String>,
    seating: Map<Int, Char>,
): List<String> = candidates.filter { word ->
    seating.all { (slot, ch) -> word[slot] == ch }
}

/** A scan hit: the window and triple that fired,
 * and the play. */
data class TripleScanHit(
    val window: List<Int>,
    val triple: String,
    val word: String,
)

/** One triple the scan tried, and whether it was
 * skipped as dead. */
data class TriedTriple(
    val triple: String,
    val dead: Boolean,
)

/** Every triple tried in one window, in order. */
data class WindowTried(
    val window: List<Int>,
    val tried: List<TriedTriple>,
)

/** One window's scan outcome: the hit, if any, and
 * the triples tried in that window. */
data class WindowScan(
    val hit: TripleScanHit?,
    val windowTried: WindowTried,
)

/** Scan one window's inventory over [candidates]. */
fun tripleScanWindow(
    window: List<Int>,
    triples: List<String>,
    candidates: List<String>,
    openSlots: List<Int>,
    absent: Set<Char>,
    chantRank: Map<Char, Int>,
): WindowScan {
    val tried = mutableListOf<TriedTriple>()
    for (triple in triples) {
        if (triple.any { it in absent }) {
            tried += TriedTriple(triple, dead = true)
            continue
        }
        val hits =
            candidates.filter { w ->
                window.indices.all { i -> w[window[i]] == triple[i] }
            }
        if (hits.isNotEmpty()) {
            // hits was just checked non-empty, so a
            // surface-first word always exists.
            val word =
                requireNotNull(
                    hits.minWithOrNull { a, b ->
                        var result = 0
                        for (slot in openSlots) {
                            result =
                                chantRank
                                    .getValue(a[slot])
                                    .compareTo(chantRank.getValue(b[slot]))
                            if (result != 0) break
                        }
                        result
                    },
                ) { "triple scan: no word chosen from a non-empty hit list" }
            return WindowScan(
                TripleScanHit(window, triple, word),
                WindowTried(window, tried),
            )
        }
        tried += TriedTriple(triple, dead = false)
    }
    return WindowScan(null, WindowTried(window, tried))
}

/** The Step 3 scan's outcome: the hit, if any, and
 * the tried triples of every window the scan
 * entered, in order. */
data class Step3ScanResult(
    val hit: TripleScanHit?,
    val tried: List<WindowTried>,
)

/**
 * The Step 3 scan (strategy.md, Step 3, first
 * bullet): when a whole window — slots 1–3 or 3–5 —
 * is open, nothing pinned or seated in it, the scan
 * runs before the chant fill. Windows are tried
 * openings first, then endings, over the candidates
 * that respect the seating.
 */
fun step3TripleScan(
    candidates: List<String>,
    seating: Map<Int, Char>,
    openSlots: List<Int>,
    absent: Set<Char>,
    chantRank: Map<Char, Int>,
    openings: List<String>,
    endings: List<String>,
): Step3ScanResult {
    val seated = seatedFits(candidates, seating)
    val tried = mutableListOf<WindowTried>()
    for ((window, triples) in listOf(
        OPENING_WINDOW to openings,
        ENDING_WINDOW to endings,
    )) {
        if (!window.all { it in openSlots }) continue
        val scan =
            tripleScanWindow(
                window,
                triples,
                seated,
                openSlots,
                absent,
                chantRank,
            )
        tried += scan.windowTried
        if (scan.hit != null) return Step3ScanResult(scan.hit, tried)
    }
    return Step3ScanResult(null, tried)
}
