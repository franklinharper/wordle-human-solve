package com.franklinharper.wordle.sim

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.core.Word

/**
 * Step 3's chant fill (strategy.md, Step 3): narrow
 * the candidates slot by slot, left to right, each
 * slot in the fill's letter order; play the first
 * word the fill completes. Extracted from Player
 * (detekt, TooManyFunctions — the same extraction
 * Step 4 already had); the enumeration and traces
 * are unchanged.
 */
class Step3Fill(
    private val trace: (String) -> Unit,
) {
    fun fill(
        candidates: List<Word>,
        openSlots: List<Int>,
        loopOrder: String,
    ): Word? = walk(0, candidates, "", openSlots, loopOrder)

    // Slot 5 with slot 4 already determined
    // (strategy.md, Closing-pair scan): the seconds
    // of that head's closing pairs come first, in
    // read order; the rest follow in the fill's
    // usual order. Slot 4's letter is uniform
    // across the candidates at that point — it is
    // pinned, or the fill has narrowed to it.
    private fun letterOrder(
        slot: Int,
        cands: List<Word>,
        loopOrder: String,
    ): String = if (slot != LAST_SLOT) {
        loopOrder
    } else {
        val head = cands.firstOrNull()?.get(LAST_SLOT - 1)
        if (head == null) {
            loopOrder
        } else {
            val seconds = Player.CLOSING_PAIRS.filter { it[0] == head }.map { it[1] }
            seconds.joinToString("") + loopOrder.filter { it !in seconds }
        }
    }

    /** The fill's recursion: narrow the candidates slot by slot, in the fill's letter order. */
    private fun walk(
        slotIndex: Int,
        cands: List<Word>,
        prefix: String,
        openSlots: List<Int>,
        loopOrder: String,
    ): Word? {
        var result: Word? = null
        if (slotIndex == openSlots.size) {
            result = cands.firstOrNull()
        } else {
            val slot = openSlots[slotIndex]
            // The closing-pair read inside the fill
            // (strategy.md): slots 4–5 are the last
            // two open slots → read the pairs in
            // CLOSING_PAIRS order before any letter
            // is tried at slot 4. The candidates are
            // narrowed to one letter at every earlier
            // open slot by then, so a pair's hits
            // hold at most one word.
            if (slot == LAST_SLOT - 1 &&
                slotIndex + 1 < openSlots.size &&
                openSlots[slotIndex + 1] == LAST_SLOT
            ) {
                val pairTried = mutableListOf<String>()
                for (pair in Player.CLOSING_PAIRS) {
                    val sub = cands.filter { it[slot] == pair[0] && it[LAST_SLOT] == pair[1] }
                    if (sub.isEmpty()) {
                        pairTried += pair.uppercase() + "✗"
                    } else {
                        pairTried += pair.uppercase() + "→"
                        trace(
                            "  Step 3: $prefix closing pairs at slots 4–5: " +
                                pairTried.joinToString(" "),
                        )
                        return sub.first()
                    }
                }
                trace(
                    "  Step 3: $prefix closing pairs at slots 4–5: " +
                        pairTried.joinToString(" ") + " — no word, fill by letters",
                )
            }
            val tried = mutableListOf<String>()
            for (ch in letterOrder(slot, cands, loopOrder)) {
                val sub = cands.filter { it[slot] == ch }
                if (sub.isEmpty()) {
                    tried += "${ch.uppercase()}✗"
                } else {
                    tried += "${ch.uppercase()}→"
                    trace("  Step 3: $prefix slot ${slot + 1}: ${tried.joinToString(" ")}")
                    result =
                        walk(
                            slotIndex + 1,
                            sub,
                            "$prefix slot ${slot + 1}=${ch.uppercase()};",
                            openSlots,
                            loopOrder,
                        )
                    if (result != null) break
                    tried[tried.lastIndex] = "${ch.uppercase()}✗(dead end)"
                }
            }
            if (result == null) {
                trace("  Step 3: $prefix slot ${slot + 1}: ${tried.joinToString(" ")}")
            }
        }
        return result
    }
}
