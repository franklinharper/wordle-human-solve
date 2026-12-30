package com.franklinharper.wordle.sim

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.deck.KnowledgeState

// The adjacent middle slot pairs (0-based) Step 4
// tries a double across: slots 2–3 and 3–4.
private val MIDDLE_SLOT_PAIRS = listOf(1 to 2, 2 to LAST_SLOT - 1)

/**
 * Step 4 — generate the word. Middle doubles first,
 * then the scan for the largest adjacent open run, then
 * the document's own tail: chant, slot by slot. Scans
 * recognise against the pool (see Player's class
 * comment); a scan hit plays the first fitting word in
 * surface order. On an escaped board (no pool word fits)
 * the guess fits stand in, as everywhere else.
 *
 * Extracted from Player (detekt 2.0 migration,
 * TooManyFunctions and LongMethod); the enumeration,
 * traces and fallbacks are unchanged.
 */
class Step4(
    private val scanEngine: Scans,
    private val chantOrder: String,
    private val trace: (String) -> Unit,
) {
    fun generate(
        state: KnowledgeState,
        openSlots: List<Int>,
        scanFits: List<Word>,
        seatedGuessFits: List<Word>,
    ): Word? {
        var scans = scanFits
        if (scans.isEmpty()) scans = seatedGuessFits
        var open = openSlots
        val double = middleDoubleGuess(state, scans, open)
        if (double != null) return double
        val cued = applyYCue(state, scans, open)
        scans = cued.first
        open = cued.second
        val run = largestOpenRun(open)
        val word =
            when (run.size) {
                3 -> scanEngine.tripleScan(state, run, scans, open)
                2 -> scanEngine.pairScanWithY(state, run, scans, open)
                1 -> scanEngine.oneGapScan(state, run.single(), scans, open)
                else -> null
            }
        return word ?: chantTail(state, scans, open)
    }

    /** Middle doubles first: a pinned E or O at one middle slot tries its double at the other. */
    private fun middleDoubleGuess(
        state: KnowledgeState,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        for ((a, b) in MIDDLE_SLOT_PAIRS) {
            val pinnedSlot =
                when {
                    state.greens[a] in Player.MIDDLE_DOUBLE_LETTERS && b in open -> a
                    state.greens[b] in Player.MIDDLE_DOUBLE_LETTERS && a in open -> b
                    else -> null
                }
            if (pinnedSlot != null) {
                val letter = state.greens.getValue(pinnedSlot)
                val openSlot = if (pinnedSlot == a) b else a
                val hits = scans.filter { it[openSlot] == letter }
                if (hits.isNotEmpty()) {
                    trace(
                        "  Step 4: middle double — ${letter.uppercase()} pinned " +
                            "at ${pinnedSlot + 1}, try the double at ${openSlot + 1}",
                    )
                    return scanEngine.surfaceFirst(hits, open)
                }
                trace(
                    "  Step 4: middle double ${letter.uppercase()}@${openSlot + 1} " +
                        "pronounces nothing — move on",
                )
            }
        }
        return null
    }

    /**
     * Y cues on sight (strategy.md, Words ending in Y):
     * returns the scan list and open slots, narrowed to
     * Y-ending words with the last slot closed when the
     * cue fires and a word fits.
     */
    private fun applyYCue(
        state: KnowledgeState,
        scans: List<Word>,
        open: List<Int>,
    ): Pair<List<Word>, List<Int>> {
        var cuedScans = scans
        var cuedOpen = open
        if (LAST_SLOT in cuedOpen) {
            val vowelAt4 = state.greens[3] in Player.VOWELS
            val icy =
                state.greens[2] in Player.VOWELS &&
                    state.greens[3] != null &&
                    state.greens[3] !in Player.VOWELS
            if (vowelAt4 || icy) {
                if (cuedScans.any { it[LAST_SLOT] == 'y' }) {
                    trace("  Step 4: Y cue on sight → audition Y@5: a word fits")
                    cuedScans = cuedScans.filter { it[LAST_SLOT] == 'y' }
                    cuedOpen = cuedOpen - LAST_SLOT
                } else {
                    trace("  Step 4: Y cue on sight → audition Y@5: no word fits")
                }
            }
        }
        return cuedScans to cuedOpen
    }

    /** The largest adjacent open run; ties go to the leftmost. */
    private fun largestOpenRun(open: List<Int>): List<Int> {
        val runs = mutableListOf<List<Int>>()
        for (slot in open) {
            if (runs.isNotEmpty() && runs.last().last() == slot - 1) {
                runs[runs.lastIndex] = runs.last() + slot
            } else {
                runs += listOf(slot)
            }
        }
        val run =
            runs
                .maxWithOrNull(
                    compareBy({ it.size }, { -it.first() }),
                ).orEmpty()
        if (run.isNotEmpty()) {
            val slotList = run.joinToString(",") { (it + 1).toString() }
            trace("  Step 4: largest open run is ${run.size} (slots $slotList)")
        }
        return run
    }

    /** The document's tail: no scan produced a word → chant, slot by slot. */
    private fun chantTail(
        state: KnowledgeState,
        scans: List<Word>,
        open: List<Int>,
    ): Word? {
        for (slot in open) {
            for (ch in chantOrder) {
                if (ch in state.absent) continue
                val hits = scans.filter { it[slot] == ch }
                if (hits.isNotEmpty()) {
                    trace("  Step 4: chant slot by slot — slot ${slot + 1}, ${ch.uppercase()} → a word fits")
                    return scanEngine.surfaceFirst(hits, open)
                }
            }
        }
        return null
    }
}
