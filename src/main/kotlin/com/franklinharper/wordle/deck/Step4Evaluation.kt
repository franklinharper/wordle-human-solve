package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.sim.Player

// The penultimate slot's index: slot 4 of 5, where the
// middle slots end and an ending's first letter sits.
private const val PENULTIMATE_SLOT = 3

// A run of three open slots takes the triple scan.
private const val TRIPLE_RUN_SIZE = 3

/** An outcome on [frame], with the escape flag filled in. */
internal fun step4Outcome(
    via: Step4Via,
    word: String?,
    frame: String,
    escaped: Boolean,
    pair: String? = null,
    triple: String? = null,
    gap: Char? = null,
) = Step4Outcome(via, word, pair, triple, gap, frame, escaped)

/**
 * The play itself, once a non-empty scan list stands:
 * middle doubles first, the Y cue on sight, then the
 * scan for the largest adjacent open run, then the
 * document's tail. Null when no stage produces a word.
 */
internal fun step4Play(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? = middleDoublePlay(state, scans, open, chant, frame, escaped)
    ?: run {
        val (yScans, yOpen) = applyYCue(state, scans, open)
        val biggest = largestRun(yOpen)
        if (biggest == null) {
            null
        } else {
            val scanned =
                when (biggest.size) {
                    TRIPLE_RUN_SIZE ->
                        tripleScanPlay(state, yScans, yOpen, biggest, chant, frame, escaped)

                    2 -> pairScanPlay(state, yScans, yOpen, biggest, chant, frame, escaped)

                    1 -> oneGapPlay(state, yScans, yOpen, biggest, chant, frame, escaped)

                    else -> null
                }
            scanned ?: chantTailPlay(state, yScans, yOpen, chant, frame, escaped)
        }
    }

/** Middle doubles first: E or O pinned at one slot of
 * a middle pair, the other slot open — try the double. */
internal fun middleDoublePlay(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? {
    for ((a, b) in listOf(1 to 2, 2 to PENULTIMATE_SLOT)) {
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
                return step4Outcome(
                    Step4Via.MIDDLE_DOUBLE,
                    surfaceOrder(hits, open, chant).first(),
                    frame,
                    escaped,
                )
            }
        }
    }
    return null
}

/**
 * The Y cue on sight: slot 5 open, a vowel pinned at
 * slot 4 or the _ICY shape, and a Y-ending among the
 * scans — the scans narrow to the Y-endings and slot 5
 * closes. Returns the (possibly narrowed) scans and
 * open slots.
 */
internal fun applyYCue(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
): Pair<List<String>, List<Int>> {
    var cued = scans to open
    if (LAST_SLOT in open) {
        val vowelAt4 = state.greens[PENULTIMATE_SLOT] in Player.VOWELS
        val icy =
            state.greens[2] in Player.VOWELS &&
                state.greens[PENULTIMATE_SLOT] != null &&
                state.greens[PENULTIMATE_SLOT] !in Player.VOWELS
        if ((vowelAt4 || icy) && scans.any { it[LAST_SLOT] == 'y' }) {
            cued = scans.filter { it[LAST_SLOT] == 'y' } to open - LAST_SLOT
        }
    }
    return cued
}

/** The largest adjacent open run; ties to the left.
 * Null when no slot is open. */
internal fun largestRun(open: List<Int>): List<Int>? {
    val runs = mutableListOf<List<Int>>()
    for (slot in open) {
        if (runs.isNotEmpty() && runs.last().last() == slot - 1) {
            runs[runs.lastIndex] = runs.last() + slot
        } else {
            runs += listOf(slot)
        }
    }
    return runs.maxWithOrNull(
        compareBy({ it.size }, { -it.first() }),
    )
}

/**
 * A whole window is open: a middle run takes the
 * surface-order search; an opening or ending run takes
 * the triple scan — the first triple, in inventory
 * order and carrying no dead letter, that a scan
 * carries.
 */
internal fun tripleScanPlay(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    run: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? = if (run.first() == 1) {
    step4Outcome(
        Step4Via.MIDDLE_TRIPLE_SEARCH,
        surfaceOrder(scans, run, chant).first(),
        frame,
        escaped,
    )
} else {
    val triples =
        if (run.first() == 0) {
            Player.TRIPLES_OPENINGS
        } else {
            Player.TRIPLES_ENDINGS
        }
    triples.firstNotNullOfOrNull { triple ->
        if (triple.any { it in state.absent }) {
            null
        } else {
            val hits =
                scans.filter { w ->
                    run.indices.all { i -> w[run[i]] == triple[i] }
                }
            if (hits.isEmpty()) {
                null
            } else {
                step4Outcome(
                    Step4Via.TRIPLE_SCAN,
                    surfaceOrder(hits, open, chant).first(),
                    frame,
                    escaped,
                    triple = triple,
                )
            }
        }
    }
}

/**
 * A pair run: the pair scan, and — when the run is
 * slots 4–5 and it sounds nothing — the Y fallback:
 * audition Y at 5 and scan slots 3–4 over the
 * Y-endings.
 */
internal fun pairScanPlay(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    run: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? {
    val hit = pairScan(state, scans, run[0] to run[1], open, chant)
    val yHit =
        if (hit == null &&
            run == listOf(PENULTIMATE_SLOT, LAST_SLOT) &&
            scans.any { it[LAST_SLOT] == 'y' }
        ) {
            pairScan(
                state,
                scans.filter { it[LAST_SLOT] == 'y' },
                2 to PENULTIMATE_SLOT,
                open,
                chant,
            )
        } else {
            null
        }
    return when {
        hit != null ->
            step4Outcome(Step4Via.PAIR_SCAN, hit.second, frame, escaped, pair = hit.first)

        yHit != null ->
            step4Outcome(Step4Via.PAIR_SCAN_Y, yHit.second, frame, escaped, pair = yHit.first)

        else -> null
    }
}

/**
 * The pair scan over [words] at window [at]: heads in
 * chant order, seconds in the pair table's order, dead
 * letters skipped; the first pair a word carries, with
 * the first such word in surface order.
 */
internal fun pairScan(
    state: KnowledgeState,
    words: List<String>,
    at: Pair<Int, Int>,
    open: List<Int>,
    chant: String,
): Pair<String, String>? = chant.lowercase().asSequence().firstNotNullOfOrNull { head ->
    val seconds = Player.PAIR_TABLE[head]
    if (seconds == null || head in state.absent) {
        null
    } else {
        seconds.asSequence().firstNotNullOfOrNull { sec ->
            if (sec in state.absent) {
                null
            } else {
                val hits =
                    words.filter {
                        it[at.first] == head && it[at.second] == sec
                    }
                if (hits.isEmpty()) {
                    null
                } else {
                    "$head$sec" to surfaceOrder(hits, open, chant).first()
                }
            }
        }
    }
}

/** A one-slot run: the one-gap scan — slot the chant
 * through the gap, skipping only dead letters. */
internal fun oneGapPlay(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    run: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? {
    val slot = run.single()
    return chant.lowercase().asSequence().firstNotNullOfOrNull { ch ->
        if (ch in state.absent) {
            null
        } else {
            val hits = scans.filter { it[slot] == ch }
            if (hits.isEmpty()) {
                null
            } else {
                step4Outcome(
                    Step4Via.ONE_GAP,
                    surfaceOrder(hits, open, chant).first(),
                    frame,
                    escaped,
                    gap = ch,
                )
            }
        }
    }
}

/** The document's tail: chant, slot by slot — the
 * first letter, at the first slot, that a scan carries. */
internal fun chantTailPlay(
    state: KnowledgeState,
    scans: List<String>,
    open: List<Int>,
    chant: String,
    frame: String,
    escaped: Boolean,
): Step4Outcome? = open.firstNotNullOfOrNull { slot ->
    chant.lowercase().asSequence().firstNotNullOfOrNull { ch ->
        if (ch in state.absent) {
            null
        } else {
            val hits = scans.filter { it[slot] == ch }
            if (hits.isEmpty()) {
                null
            } else {
                step4Outcome(
                    Step4Via.CHANT_TAIL,
                    surfaceOrder(hits, open, chant).first(),
                    frame,
                    escaped,
                )
            }
        }
    }
}
