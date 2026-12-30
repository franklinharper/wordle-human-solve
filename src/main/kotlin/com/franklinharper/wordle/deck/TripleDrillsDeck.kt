package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.sim.Player

/**
 * The triple scan drills (2026-12-02 deck grill, Q6):
 * one board per triple — the ten endings at slots 3–5
 * and the six openings at slots 1–3. No middle triples:
 * the spec searches those, it does not scan them.
 *
 * A drill board is a Step 4 state whose frame (greens
 * plus the forced seatings — floaters with exactly one
 * legal slot, placed by rule in any player's Step 1)
 * leaves at least two of the window's slots open, with
 * the window's fixed letters agreeing with the triple.
 * Scanning the inventory in order over the board's
 * pool fits — dead-letter triples skipped — the card's
 * triple is the first that sounds, and the back walks
 * that scan. Middle doubles and the Y cue must not
 * pre-empt the scan on a drill board; the builder
 * fails if either does.
 */
internal fun DeckBuild.buildTripleDrills() {
    val allTriples = Player.TRIPLES_ENDINGS + Player.TRIPLES_OPENINGS
    if (tripleDrillCards.keys != allTriples.toSet()) {
        fail(
            "error: triple drill boards cover ${tripleDrillCards.keys.sorted()}, " +
                "expected all sixteen triples",
        )
    }
    for (triple in allTriples) {
        addTripleDrillCard(triple, tripleDrillCards.getValue(triple))
    }
}

// triple -> (answer, line)
private val tripleDrillCards =
    mapOf(
        "tch" to BoardCard("catch", "catch", listOf("raise", "tangy", "caput")),
        "nch" to
            BoardCard(
                "cinch",
                "cinch",
                listOf("raise", "pilot", "biddy", "civic"),
            ),
        "rch" to BoardCard("birch", "birch", listOf("raise", "broil")),
        "lch" to
            BoardCard(
                "belch",
                "belch",
                listOf("raise", "olden", "belly"),
            ),
        "ght" to BoardCard("eight", "eight", listOf("raise", "inept")),
        "rth" to BoardCard("earth", "earth", listOf("raise", "baker")),
        "nth" to
            BoardCard(
                "ninth",
                "ninth",
                listOf("raise", "pilot", "nifty"),
            ),
        "rst" to BoardCard("burst", "burst", listOf("raise", "crush")),
        // Found by a focused DFS over answer-only
        // lines: BLOCK yellows L and grays C — the
        // gray C matters now that LYNCH is a
        // candidate, since a live C lets NCH sound
        // before MPH on this frame. PULPY pins P at
        // slot 4 and floats L and Y, leaving the
        // window's other two slots open.
        "mph" to
            BoardCard(
                "lymph",
                "lymph",
                listOf("raise", "block", "pulpy"),
            ),
        // RSH's board is RAISE alone: A and S green, R
        // yellow is already a Step 4 state (two letters
        // unknown), and it is the only RSH board the
        // geometry allows — every legal second guess on
        // a carrier board either kills H, pins R at
        // slot 2, or collapses the unknown count.
        "rsh" to BoardCard("harsh", "harsh", listOf("raise")),
        "scr" to BoardCard("scarf", "scarf", listOf("raise", "arson")),
        "shr" to BoardCard("shred", "shred", listOf("raise", "sewer")),
        "spl" to
            BoardCard(
                "splat",
                "splat",
                listOf("raise", "ascot", "shaft"),
            ),
        "spr" to BoardCard("serve", "serve", listOf("raise", "score")),
        "str" to BoardCard("solar", "solar", listOf("raise", "scary")),
        "thr" to
            BoardCard(
                "three",
                "three",
                listOf("raise", "borne", "curve", "merge"),
            ),
    )

private fun DeckBuild.addTripleDrillCard(
    triple: String,
    card: BoardCard,
) {
    val role = "tripledrill:$triple"
    val window = tripleWindow(triple)
    val inventory = tripleInventory(window)
    val state = stateOf(card)
    if (unknownCount(state) != 2) {
        fail("error: $role: not a Step 4 board")
    }
    val fits = poolFits(state)
    if (fits.isEmpty()) {
        fail("error: $role: no pool fits")
    }
    val seating =
        primarySeating(state, card.line, fits)
            ?: fail("error: $role: no seating admits a completion")
    val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
    if (outcome.escaped || outcome.via == Step4Via.MIDDLE_DOUBLE) {
        fail("error: $role: the scan is pre-empted (via=${outcome.via})")
    }
    if (yCueFires(state, fits)) {
        fail("error: $role: the Y cue fires on this board")
    }
    val frame = frameOf(state, forcedSeating(state))
    checkFrameAgrees(role, frame, window, triple)
    val hits = soundsInWindow(fits, window, triple)
    if (hits.isEmpty()) {
        fail("error: $role: no fit carries $triple at the window")
    }
    val tried = scanWalk(role, inventory, triple, state, fits, window)
    val fixed = state.greens + seating
    val open = (0..4).filter { it !in fixed }
    val play = surfaceOrder(hits, open, chant).first()
    // The play must itself carry the triple at the
    // window (it does by construction of hits).
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "Run the triple scan &mdash; what does it play?",
        ),
        wrap(
            bodyDiv(
                "Frame $frame &mdash; triple scan at slots " +
                    "${window.first() + 1}&ndash;${window.last() + 1}: " +
                    tried.joinToString(" "),
            ) +
                bodyDiv("<b>${play.uppercase()}</b>"),
        ),
    )
}

private fun tripleWindow(triple: String): List<Int> = if (triple in Player.TRIPLES_OPENINGS) {
    (0..2).toList()
} else {
    (2..LAST_SLOT).toList()
}

private fun tripleInventory(window: List<Int>): List<String> = if (window.first() == 0) {
    Player.TRIPLES_OPENINGS
} else {
    Player.TRIPLES_ENDINGS
}

private fun yCueFires(
    state: KnowledgeState,
    fits: List<String>,
): Boolean = state.greens[LAST_SLOT] == null &&
    (
        state.greens[LAST_SLOT - 1] in Player.VOWELS ||
            (
                state.greens[LAST_SLOT - 2] in Player.VOWELS &&
                    state.greens[LAST_SLOT - 1] != null &&
                    state.greens[LAST_SLOT - 1] !in Player.VOWELS
                )
        ) &&
    fits.any { it[LAST_SLOT] == 'y' }

private fun checkFrameAgrees(
    role: String,
    frame: String,
    window: List<Int>,
    triple: String,
) {
    val openInWindow = window.count { frame[it] == '_' }
    if (openInWindow < 2) {
        fail(
            "error: $role: frame $frame leaves only " +
                "$openInWindow window slots open",
        )
    }
    val agrees =
        window.indices.all { i ->
            frame[window[i]] == '_' ||
                frame[window[i]].lowercaseChar() == triple[i]
        }
    if (!agrees) {
        fail("error: $role: frame $frame disagrees with $triple")
    }
}

private fun soundsInWindow(
    fits: List<String>,
    window: List<Int>,
    triple: String,
): List<String> = fits.filter { w ->
    window.indices.all { i -> w[window[i]] == triple[i] }
}

private fun scanWalk(
    role: String,
    inventory: List<String>,
    triple: String,
    state: KnowledgeState,
    fits: List<String>,
    window: List<Int>,
): List<String> {
    val tried = mutableListOf<String>()
    for (t in inventory) {
        if (t == triple) {
            tried += "${t.uppercase()}→"
            break
        }
        when {
            t.any { it in state.absent } -> {
                tried += "${t.uppercase()}✗d"
            }

            soundsInWindow(fits, window, t).isNotEmpty() -> {
                fail(
                    "error: $role: earlier triple $t sounds " +
                        "before $triple",
                )
            }

            else -> {
                tried += "${t.uppercase()}✗"
            }
        }
    }
    return tried
}
