package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.floatingLetters
import com.franklinharper.wordle.core.seatedFits
import com.franklinharper.wordle.core.step3TripleScan
import com.franklinharper.wordle.sim.Player

/**
 * Deck-side mirrors of strategy.md's procedures (Steps
 * 1, 3, 4, 5), used to assert that every drill board
 * yields the play its card teaches. These follow the
 * spec text exactly as the simulator does; the
 * simulator's corpus runs and traces are the cross-check
 * that the two readings agree. Words are lowercase here,
 * as everywhere in the deck code.
 */

/** Surface order over [openSlots]: lexicographic by the
 * word's letters at those slots, ranked by the chant. */
fun surfaceOrder(
    words: List<String>,
    openSlots: List<Int>,
    chant: String,
): List<String> {
    val rank =
        chant
            .lowercase()
            .withIndex()
            .associate { (i, ch) -> ch to i }
    return words.sortedWith { a, b ->
        var result = 0
        for (slot in openSlots) {
            result =
                rank
                    .getValue(a[slot])
                    .compareTo(rank.getValue(b[slot]))
            if (result != 0) break
        }
        result
    }
}

/**
 * Step 1 — seat the floaters: the most constrained
 * floater first (fewest legal slots; ties by first
 * appearance among [played]), each copy in its first
 * available position, depth-first with backtracking. A
 * seating stands only if a completion fits the frame.
 * Returns the seating the procedure settles on
 * (slot -> letter), or null when no seating admits a
 * completion.
 */
fun primarySeating(
    state: KnowledgeState,
    played: List<String>,
    completions: List<String>,
): Map<Int, Char>? {
    val floating =
        floatingLetters(
            state.greens,
            state.minCounts,
            state.yellowForbidden,
        )
    if (floating.isEmpty()) return emptyMap()
    val seenOrder = played.joinToString("")
    val letters =
        floating.keys.sortedWith(
            compareBy(
                { floating.getValue(it).size },
                { seenOrder.indexOf(it) },
            ),
        )
    val units = mutableListOf<Char>()
    for (ch in letters) {
        val unpinned =
            state.minCounts.getValue(ch) -
                state.greens.values.count { it == ch }
        repeat(unpinned) { units += ch }
    }

    fun matches(
        word: String,
        placed: Map<Int, Char>,
    ): Boolean = placed.all { (slot, ch) -> word[slot] == ch }

    fun dfs(
        unit: Int,
        used: Set<Int>,
        placed: Map<Int, Char>,
    ): Map<Int, Char>? {
        if (unit == units.size) {
            return if (completions.any { matches(it, placed) }) {
                placed
            } else {
                null
            }
        }
        val ch = units[unit]
        for (slot in floating.getValue(ch)) {
            if (slot in used) continue
            val found = dfs(unit + 1, used + slot, placed + (slot to ch))
            if (found != null) return found
        }
        return null
    }
    return dfs(0, emptySet(), emptyMap())
}

/**
 * The forced seating: floaters whose legal slots number
 * exactly their unpinned copies — seated by rule, not by
 * recognition (a one-choice floater is placed in any
 * player's Step 1). The triple drills frame their
 * windows on greens plus these, because a floater with
 * a choice is exactly what the triple scan exists to
 * resolve.
 */
fun forcedSeating(state: KnowledgeState): Map<Int, Char> {
    val floating =
        floatingLetters(
            state.greens,
            state.minCounts,
            state.yellowForbidden,
        )
    val forced = mutableMapOf<Int, Char>()
    for ((ch, slots) in floating) {
        val need =
            state.minCounts.getValue(ch) -
                state.greens.values.count { it == ch }
        if (slots.size == need) {
            for (s in slots) {
                if (s !in forced && s !in state.greens) {
                    forced[s] = ch
                }
            }
        }
    }
    return forced
}

/** The frame a seating makes: greens and seated letters
 * in place, "_" elsewhere, uppercase. */
fun frameOf(
    state: KnowledgeState,
    seating: Map<Int, Char>,
): String =
    (0..4)
        .map { slot ->
            seating[slot] ?: state.greens[slot] ?: '_'
        }.joinToString("")
        .uppercase()

/** A Step 3 scan hit: the window it fired on, the
 * triple that completed a word, and the play. */
data class Step3Scan(
    val window: List<Int>,
    val triple: String,
    val word: String,
)

/**
 * The Step 3 triple scan (strategy.md, Step 3, since
 * 2026-12-03): when a whole window — slots 1–3 or
 * 3–5 — is open, the scan runs before the fill. The
 * first triple, in inventory order and carrying no
 * dead letter, that a seated completion carries;
 * among its carriers, the first in surface order —
 * the simulator's rule. Null when no window is fully
 * open or no triple completes a word.
 */
fun step3ScanPlay(
    seating: Map<Int, Char>,
    openSlots: List<Int>,
    candidates: List<String>,
    chant: String,
    absent: Set<Char>,
): Step3Scan? {
    // The scan is core.step3TripleScan, shared with
    // the simulator (review F1); this wrapper only
    // adapts the deck's shapes to it.
    val rank =
        chant
            .lowercase()
            .withIndex()
            .associate { (index, ch) -> ch to index }
    val hit =
        step3TripleScan(
            candidates = candidates,
            seating = seating,
            openSlots = openSlots,
            absent = absent,
            chantRank = rank,
            openings = Player.TRIPLES_OPENINGS,
            endings = Player.TRIPLES_ENDINGS,
        ).hit ?: return null
    return Step3Scan(hit.window, hit.triple, hit.word)
}

/** The Step 3 chant fill alone, with no scan in
 * front of it: fill the open positions left to
 * right, each in chant order with fresh letters
 * first and tested letters after; the first word
 * the fill completes over [candidates]. */
fun step3FillOnly(
    seating: Map<Int, Char>,
    openSlots: List<Int>,
    played: List<String>,
    candidates: List<String>,
    chant: String,
): String? {
    val seated = seatedFits(candidates, seating)
    val tested = played.flatMap { it.toList() }.toSet()
    val order = chant.lowercase()
    val fresh = order.filter { it !in tested }
    val loopOrder = fresh + order.filter { it in tested }

    fun walk(
        slotIndex: Int,
        cands: List<String>,
    ): String? {
        if (slotIndex == openSlots.size) return cands.firstOrNull()
        val slot = openSlots[slotIndex]
        for (ch in loopOrder) {
            val sub = cands.filter { it[slot] == ch }
            if (sub.isEmpty()) continue
            val found = walk(slotIndex + 1, sub)
            if (found != null) return found
        }
        return null
    }
    return walk(0, seated)
}

/**
 * Step 3 — test fresh letters: the triple scan
 * first when a whole window is open, then the
 * chant fill.
 */
fun step3Fill(
    seating: Map<Int, Char>,
    openSlots: List<Int>,
    played: List<String>,
    candidates: List<String>,
    chant: String,
    absent: Set<Char>,
): String? =
    step3ScanPlay(seating, openSlots, candidates, chant, absent)
        ?.word
        ?: step3FillOnly(seating, openSlots, played, candidates, chant)

/** How a Step 4 evaluation produced its word. */
enum class Step4Via {
    MIDDLE_DOUBLE,
    TRIPLE_SCAN,
    MIDDLE_TRIPLE_SEARCH,
    PAIR_SCAN,
    PAIR_SCAN_Y,
    ONE_GAP,
    CHANT_TAIL,
    NONE,
}

data class Step4Outcome(
    val via: Step4Via,
    val word: String?,
    /** The pair that surfaced, for PAIR_SCAN / PAIR_SCAN_Y. */
    val pair: String?,
    /** The triple that surfaced, for TRIPLE_SCAN. */
    val triple: String?,
    /** The letter the one-gap scan sounded, for ONE_GAP. */
    val gapLetter: Char?,
    val frame: String,
    /** True when no pool word fit and the guess list
     * stood in (the recognition escape). */
    val escaped: Boolean,
)

/**
 * Step 4 — generate the word: middle doubles first, the
 * Y cue on sight, then the scan for the largest adjacent
 * open run (triple / pair / one-gap), then the document's
 * tail — chant, slot by slot. Recognition is the pool;
 * on an escaped board the guess fits stand in.
 */
fun evaluateStep4(
    state: KnowledgeState,
    seating: Map<Int, Char>,
    pool: List<String>,
    allGuesses: Set<String>,
    chant: String,
): Step4Outcome {
    val frame = frameOf(state, seating)

    fun matches(word: String): Boolean = seating.all { (slot, ch) -> word[slot] == ch }
    var scans = pool.filter { matches(it) }
    val escaped = scans.isEmpty()
    if (escaped) {
        scans =
            allGuesses
                .filter { legal(it, state) && matches(it) }
                .sorted()
    }
    val fixed = state.greens + seating
    var open = (0..4).filter { it !in fixed }

    fun none() =
        Step4Outcome(
            Step4Via.NONE,
            null,
            null,
            null,
            null,
            frame,
            escaped,
        )
    if (scans.isEmpty()) return none()
    // Middle doubles first.
    for ((a, b) in listOf(1 to 2, 2 to 3)) {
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
                return Step4Outcome(
                    Step4Via.MIDDLE_DOUBLE,
                    surfaceOrder(hits, open, chant).first(),
                    null,
                    null,
                    null,
                    frame,
                    escaped,
                )
            }
        }
    }
    // The Y cue on sight.
    if (4 in open) {
        val vowelAt4 = state.greens[3] in Player.VOWELS
        val icy =
            state.greens[2] in Player.VOWELS &&
                state.greens[3] != null &&
                state.greens[3] !in Player.VOWELS
        if ((vowelAt4 || icy) && scans.any { it[4] == 'y' }) {
            scans = scans.filter { it[4] == 'y' }
            open = open - 4
        }
    }
    // The largest adjacent open run; ties to the left.
    val runs = mutableListOf<List<Int>>()
    for (slot in open) {
        if (runs.isNotEmpty() && runs.last().last() == slot - 1) {
            runs[runs.lastIndex] = runs.last() + slot
        } else {
            runs += listOf(slot)
        }
    }
    val run =
        runs.maxWithOrNull(
            compareBy({ it.size }, { -it.first() }),
        ) ?: return none()

    fun out(
        via: Step4Via,
        word: String,
        pair: String? = null,
        triple: String? = null,
        gap: Char? = null,
    ) = Step4Outcome(via, word, pair, triple, gap, frame, escaped)
    when (run.size) {
        3 -> {
            if (run.first() == 1) {
                return out(
                    Step4Via.MIDDLE_TRIPLE_SEARCH,
                    surfaceOrder(scans, run, chant).first(),
                )
            }
            val triples =
                if (run.first() == 0) {
                    Player.TRIPLES_OPENINGS
                } else {
                    Player.TRIPLES_ENDINGS
                }
            for (triple in triples) {
                if (triple.any { it in state.absent }) continue
                val hits =
                    scans.filter { w ->
                        run.indices.all { i -> w[run[i]] == triple[i] }
                    }
                if (hits.isNotEmpty()) {
                    return out(
                        Step4Via.TRIPLE_SCAN,
                        surfaceOrder(hits, open, chant).first(),
                        triple = triple,
                    )
                }
            }
        }

        2 -> {
            val (first, second) = run[0] to run[1]

            fun pairScan(
                words: List<String>,
                at: Pair<Int, Int>,
            ): Pair<String, String>? {
                for (head in chant.lowercase()) {
                    val seconds = Player.PAIR_TABLE[head] ?: continue
                    if (head in state.absent) continue
                    for (sec in seconds) {
                        if (sec in state.absent) continue
                        val hits =
                            words.filter {
                                it[at.first] == head && it[at.second] == sec
                            }
                        if (hits.isNotEmpty()) {
                            return "$head$sec" to
                                surfaceOrder(hits, open, chant).first()
                        }
                    }
                }
                return null
            }
            val hit = pairScan(scans, first to second)
            if (hit != null) {
                return out(Step4Via.PAIR_SCAN, hit.second, pair = hit.first)
            }
            if (run == listOf(3, 4) && scans.any { it[4] == 'y' }) {
                val yScans = scans.filter { it[4] == 'y' }
                val yHit = pairScan(yScans, 2 to 3)
                if (yHit != null) {
                    return out(
                        Step4Via.PAIR_SCAN_Y,
                        yHit.second,
                        pair = yHit.first,
                    )
                }
            }
        }

        1 -> {
            val slot = run.single()
            for (ch in chant.lowercase()) {
                if (ch in state.absent) continue
                val hits = scans.filter { it[slot] == ch }
                if (hits.isNotEmpty()) {
                    return out(
                        Step4Via.ONE_GAP,
                        surfaceOrder(hits, open, chant).first(),
                        gap = ch,
                    )
                }
            }
        }
    }
    // The document's tail: chant, slot by slot.
    for (slot in open) {
        for (ch in chant.lowercase()) {
            if (ch in state.absent) continue
            val hits = scans.filter { it[slot] == ch }
            if (hits.isNotEmpty()) {
                return out(
                    Step4Via.CHANT_TAIL,
                    surfaceOrder(hits, open, chant).first(),
                )
            }
        }
    }
    return none()
}
