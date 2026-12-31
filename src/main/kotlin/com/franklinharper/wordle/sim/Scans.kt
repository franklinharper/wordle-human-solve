package com.franklinharper.wordle.sim

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.tripleScanWindow
import com.franklinharper.wordle.deck.KnowledgeState

/**
 * The surface ordering and the Step 4 scans, extracted
 * from Player (detekt 2.0 migration, TooManyFunctions).
 * Behaviour is unchanged: the scans enumerate
 * deterministically — positions in slot order, letters
 * in chant order, pairs head by head — and the first
 * word that surfaces and matches is the play.
 */
class Scans(
    private val chantOrder: String,
    private val chantRank: Map<Char, Int>,
    private val trace: (String) -> Unit,
) {
    /** Lexicographic key: the word's letters at [slots], by chant rank. */
    private fun surfaceKey(
        word: Word,
        slots: List<Int>,
    ): List<Int> = slots.map { chantRank.getValue(word[it]) }

    /** Surface order over [slots]: lexicographic by chant rank. */
    fun surfaceComparator(slots: List<Int>): Comparator<Word> = Comparator { a, b ->
        val ka = surfaceKey(a, slots)
        val kb = surfaceKey(b, slots)
        var result = 0
        for (i in ka.indices) {
            result = ka[i].compareTo(kb[i])
            if (result != 0) break
        }
        result
    }

    /**
     * The first word in surface order. Callers pass only
     * non-empty lists (a scan hit, a checked filter), so
     * an empty list here is a bug — crash loud.
     */
    fun surfaceFirst(
        words: List<Word>,
        slots: List<Int>,
    ): Word = requireNotNull(words.minWithOrNull(surfaceComparator(slots))) {
        "surfaceFirst over an empty word list — callers pass only non-empty hits"
    }

    fun tripleScan(
        state: KnowledgeState,
        run: List<Int>,
        scans: List<Word>,
        open: List<Int>,
        label: String = "Step 4",
    ): Word? {
        var result: Word? = null
        if (run.first() == 1) {
            // Middle triples (slots 2–4): search, don't scan.
            if (scans.isNotEmpty()) {
                val word = surfaceFirst(scans, run)
                trace("  $label: middle triple — search, first fit in chant order → ${word.value.uppercase()}")
                result = word
            }
        } else {
            // The inventory loop is core.tripleScanWindow,
            // shared with the Step 3 scan (2026-12-05
            // review F2); only the middle-triple search
            // above stays local.
            val triples = if (run.first() == 0) Player.TRIPLES_OPENINGS else Player.TRIPLES_ENDINGS
            val outcome =
                tripleScanWindow(
                    window = run,
                    triples = triples,
                    candidates = scans.map { it.value },
                    openSlots = open,
                    absent = state.absent,
                    chantRank = chantRank,
                )
            val tried =
                outcome.windowTried.tried.joinToString(" ") {
                    it.triple.uppercase() + "✗" + if (it.dead) "d" else ""
                }
            val hit = outcome.hit
            if (hit != null) {
                trace(
                    "  $label: triple scan:" +
                        (if (tried.isEmpty()) "" else " $tried") +
                        " ${hit.triple.uppercase()}→",
                )
                result = Word(hit.word)
            } else {
                trace("  $label: triple scan: $tried — no word")
            }
        }
        return result
    }

    fun pairScanWithY(
        state: KnowledgeState,
        run: List<Int>,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        var result = pairScan(state, run, scans, open)
        // Words ending in Y: the pair scan at slots 4–5
        // produced no word → audition Y at 5 and run the
        // pair scan at slots 3–4.
        if (result == null && run == listOf(LAST_SLOT - 1, LAST_SLOT) && scans.any { it[LAST_SLOT] == 'y' }) {
            trace("  Step 4: no pair at slots 4–5 → audition Y@5 and scan slots 3–4")
            val yScans = scans.filter { it[LAST_SLOT] == 'y' }
            result = pairScan(state, listOf(LAST_SLOT - 2, LAST_SLOT - 1), yScans, open)
        }
        return result
    }

    private fun pairScan(
        state: KnowledgeState,
        run: List<Int>,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        // The slots 4–5 window runs the closing-pair
        // scan (strategy.md), not the pooled pair table.
        if (run == listOf(LAST_SLOT - 1, LAST_SLOT)) {
            return closingPairScan(state, scans, open)
        }
        val (first, second) = run[0] to run[1]
        var result: Word? = null
        for (head in chantOrder) {
            result = pairScanHead(state, head, first, second, scans, open)
            if (result != null) break
        }
        return result
    }

    /**
     * The closing-pair scan (strategy.md): CLOSING_PAIRS
     * in read order over the scan words; the first pair
     * that completes a word surfaces it, in surface
     * order over the open slots.
     */
    private fun closingPairScan(
        state: KnowledgeState,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        val tried = mutableListOf<String>()
        for (pair in Player.CLOSING_PAIRS) {
            if (pair.any { it in state.absent }) {
                tried += pair.uppercase() + "✗d"
                continue
            }
            val hits = scans.filter { it[LAST_SLOT - 1] == pair[0] && it[LAST_SLOT] == pair[1] }
            if (hits.isEmpty()) {
                tried += pair.uppercase() + "✗"
            } else {
                tried += pair.uppercase() + "→"
                trace("  Step 4: closing-pair scan: ${tried.joinToString(" ")}")
                return surfaceFirst(hits, open)
            }
        }
        trace("  Step 4: closing-pair scan: ${tried.joinToString(" ")} — no word")
        return null
    }

    private fun pairScanHead(
        state: KnowledgeState,
        head: Char,
        first: Int,
        second: Int,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        val seconds = Player.PAIR_TABLE[head]
        var result: Word? = null
        if (seconds != null) {
            if (head in state.absent) {
                trace("  Step 4: pair scan head ${head.uppercase()}: dead — skipped")
            } else {
                val tried = mutableListOf<String>()
                result =
                    seconds.asSequence().firstNotNullOfOrNull { sec ->
                        val pair = "$head$sec"
                        if (sec in state.absent) {
                            tried += "${pair.uppercase()}✗d"
                            null
                        } else {
                            val hits = scans.filter { it[first] == head && it[second] == sec }
                            if (hits.isEmpty()) {
                                tried += "${pair.uppercase()}✗"
                                null
                            } else {
                                tried += "${pair.uppercase()}→"
                                trace("  Step 4: pair scan head ${head.uppercase()}: ${tried.joinToString(" ")}")
                                surfaceFirst(hits, open)
                            }
                        }
                    }
                if (result == null) {
                    trace("  Step 4: pair scan head ${head.uppercase()}: ${tried.joinToString(" ")}")
                }
            }
        }
        return result
    }

    fun oneGapScan(
        state: KnowledgeState,
        slot: Int,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        val tried = mutableListOf<String>()
        for (ch in chantOrder) {
            if (ch in state.absent) {
                tried += "${ch.uppercase()}✗d"
                continue
            }
            val hits = scans.filter { it[slot] == ch }
            if (hits.isNotEmpty()) {
                tried += "${ch.uppercase()}→"
                trace("  Step 4: one-gap scan slot ${slot + 1}: ${tried.joinToString(" ")}")
                return surfaceFirst(hits, open)
            }
            tried += "${ch.uppercase()}✗"
        }
        trace("  Step 4: one-gap scan slot ${slot + 1}: ${tried.joinToString(" ")} — no word")
        return null
    }
}
