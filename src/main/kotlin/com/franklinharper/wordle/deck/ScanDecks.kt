package com.franklinharper.wordle.deck

import com.franklinharper.wordle.sim.Player

/**
 * The Step 4 scan drills (2026-12-02 deck grill, Q3/Q5):
 * one board per drilled pair head, the middle-doubles
 * boards, and the one-gap boards. Backs are recomputed
 * from the board by the deck-side Step 4 mirror and
 * asserted against the card's data.
 */

/** The pair-scan walk for one head, in the trace's own
 * marks: ✗d dead, ✗ no fit, → the second that sounds. */
internal fun DeckBuild.pairWalk(
    state: KnowledgeState,
    fits: List<String>,
    window: Pair<Int, Int>,
    head: Char,
): String {
    val seconds = Player.PAIR_TABLE.getValue(head)
    val tried = mutableListOf<String>()
    for (sec in seconds) {
        val pair = "$head$sec"
        when {
            sec in state.absent -> {
                tried += "${pair.uppercase()}✗d"
            }

            fits.any { it[window.first] == head && it[window.second] == sec } -> {
                tried += "${pair.uppercase()}→"
                return tried.joinToString(" ")
            }

            else -> {
                tried += "${pair.uppercase()}✗"
            }
        }
    }
    fail("error: pair walk for head $head never sounds")
}

internal fun DeckBuild.buildPairDrills() {
    // One board per drilled head: (answer, line). The
    // pair scan is the live play on every board — the
    // builder re-derives it and fails if the scan's
    // first sounding pair does not carry the head.
    val cards =
        mapOf(
            'e' to BoardCard("belie", "belie", listOf("raise", "imbue", "binge")),
            'a' to BoardCard("baton", "baton", listOf("raise", "tangy")),
            'r' to BoardCard("dryer", "dryer", listOf("raise", "deter")),
            'o' to BoardCard("broth", "broth", listOf("raise", "court")),
            't' to BoardCard("aorta", "aorta", listOf("raise", "adorn", "arrow")),
            'i' to BoardCard("dying", "dying", listOf("raise", "glint", "owing")),
            'l' to BoardCard("after", "after", listOf("raise", "arena")),
            's' to BoardCard("quash", "quash", listOf("raise", "angst", "clash")),
            'n' to BoardCard("aloha", "aloha", listOf("raise", "float")),
            'u' to BoardCard("admit", "admit", listOf("raise", "attic")),
            'c' to BoardCard("abate", "abate", listOf("raise", "atone")),
            'y' to BoardCard("crypt", "crypt", listOf("raise", "court")),
            'h' to
                BoardCard(
                    "aloha",
                    "aloha",
                    listOf("raise", "float", "along", "aloud"),
                ),
            'd' to BoardCard("adore", "adore", listOf("raise", "argue")),
            'p' to BoardCard("amble", "amble", listOf("raise", "atone", "algae")),
            'm' to BoardCard("amber", "amber", listOf("raise", "arena", "alter")),
            'g' to
                BoardCard(
                    "abate",
                    "abate",
                    listOf("raise", "atone", "acute"),
                ),
            'b' to BoardCard("abase", "abase", listOf("raise", "amuse")),
            'f' to
                BoardCard(
                    "cliff",
                    "cliff",
                    listOf("raise", "glint", "click", "climb"),
                ),
            'k' to BoardCard("knack", "knack", listOf("raise", "float", "aback")),
            'w' to BoardCard("await", "await", listOf("raise", "attic", "audit")),
            'v' to
                BoardCard(
                    "gravy",
                    "gravy",
                    listOf("raise", "adorn", "tract", "graph"),
                ),
        )
    if (cards.keys != drilledHeads().toSet()) {
        fail(
            "error: pair drill boards cover ${cards.keys.sorted()}, " +
                "expected the drilled heads ${drilledHeads().sorted()}",
        )
    }
    for (head in drilledHeads()) {
        val card = cards.getValue(head)
        val role = "pairdrill:$head"
        val state = stateOf(card)
        if (unknownCount(state) != 2) {
            fail("error: $role: not a Step 4 board")
        }
        val fits = poolFits(state)
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
        if (outcome.escaped || outcome.via != Step4Via.PAIR_SCAN ||
            outcome.pair!!.first() != head
        ) {
            fail(
                "error: $role: the pair scan does not surface " +
                    "head $head first (via=${outcome.via}, " +
                    "pair=${outcome.pair})",
            )
        }
        val fixed = state.greens + seating
        val open = (0..4).filter { it !in fixed }
        val window = open[0] to open[1]
        val seated =
            fits.filter { w ->
                seating.all { (s, ch) -> w[s] == ch }
            }
        val walk = pairWalk(state, seated, window, head)
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "Run the pair scan &mdash; what does it play?",
            ),
            wrap(
                bodyDiv(
                    "Frame ${outcome.frame} &mdash; pair scan at " +
                        "slots ${window.first + 1}&ndash;${window.second + 1}",
                ) +
                    bodyDiv("Head ${head.uppercase()}: $walk") +
                    bodyDiv("<b>${outcome.word!!.uppercase()}</b>"),
            ),
        )
    }
}

internal fun DeckBuild.buildMiddleDoubles() {
    val positives =
        listOf(
            BoardCard("bleed", "bleed", listOf("raise", "olden")),
            BoardCard("booth", "booth", listOf("raise", "cloth")),
            BoardCard("brood", "brood", listOf("raise", "court", "droll")),
        )
    for (card in positives) {
        val role = "middle:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) != 2) {
            fail("error: $role: not a Step 4 board")
        }
        val fits = poolFits(state)
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
        if (outcome.escaped || outcome.via != Step4Via.MIDDLE_DOUBLE) {
            fail(
                "error: $role: the middle double is not the " +
                    "play (via=${outcome.via})",
            )
        }
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "What's the play?",
            ),
            wrap(
                bodyDiv("<b>${outcome.word!!.uppercase()}</b>") +
                    promptDiv(
                        "Middle doubles first: E or O pinned at " +
                            "one slot of a middle pair, the other " +
                            "slot open &mdash; try the double.",
                    ),
            ),
        )
    }
    // Negatives: E or O pinned at slot 1 or slot 5 —
    // pairs 1–2 and 4–5 are not middle pairs, so no
    // double is tried; the scans decide.
    val negatives =
        listOf(
            BoardCard("abide", "abide", listOf("raise", "alike")),
            BoardCard("abode", "abode", listOf("raise", "atone")),
        )
    for (card in negatives) {
        val role = "middle:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) != 2) {
            fail("error: $role: not a Step 4 board")
        }
        val fits = poolFits(state)
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        val frame = frameOf(state, seating)
        val shape =
            (frame[0] in "EO" && frame[1] == '_') ||
                (frame[4] in "EO" && frame[3] == '_')
        if (!shape) {
            fail("error: $role: frame $frame is not the negative shape")
        }
        val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
        if (outcome.escaped || outcome.via == Step4Via.MIDDLE_DOUBLE ||
            outcome.word == null
        ) {
            fail(
                "error: $role: expected a scan play, got " +
                    "via=${outcome.via}",
            )
        }
        val letter = if (frame[0] in "EO") frame[0] else frame[4]
        val slot = if (frame[0] in "EO") 1 else 5
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "What's the play?",
            ),
            wrap(
                bodyDiv("<b>${outcome.word.uppercase()}</b>") +
                    promptDiv(
                        "$letter is pinned at slot $slot &mdash; " +
                            "not a middle pair, so no double is " +
                            "tried. The scans decide.",
                    ),
            ),
        )
    }
}

internal fun DeckBuild.buildOneGap() {
    // Step 4 shape: two separated one-gaps; the scan
    // works the left gap first, slotting the chant
    // through it (dead letters skipped, board letters
    // never skipped).
    val step4Cards =
        listOf(
            BoardCard("abhor", "abhor", listOf("raise", "adorn")),
            BoardCard("about", "about", listOf("raise", "float")),
        )
    for (card in step4Cards) {
        val role = "onegap:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) != 2) {
            fail("error: $role: not a Step 4 board")
        }
        val fits = poolFits(state)
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
        if (outcome.escaped || outcome.via != Step4Via.ONE_GAP) {
            fail(
                "error: $role: the one-gap scan is not the " +
                    "play (via=${outcome.via})",
            )
        }
        val fixed = state.greens + seating
        val gap = (0..4).first { it !in fixed }
        val seated =
            fits.filter { w ->
                seating.all { (s, ch) -> w[s] == ch }
            }
        val tried = mutableListOf<String>()
        for (ch in chantSkippingDead(state.absent)) {
            val lower = ch.lowercaseChar()
            if (seated.any { it[gap] == lower }) {
                tried += "$ch→"
                break
            }
            tried += "$ch✗"
        }
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "Run the one-gap scan &mdash; what does it play?",
            ),
            wrap(
                bodyDiv(
                    "Frame ${outcome.frame} &mdash; one-gap scan " +
                        "at slot ${gap + 1}: ${tried.joinToString(" ")}",
                ) +
                    bodyDiv("<b>${outcome.word!!.uppercase()}</b>"),
            ),
        )
    }
    // Single open slot: the scan as a recognition
    // procedure — slot the whole chant through the gap;
    // every letter that sounds is a completion. One
    // board's gap is a live letter's double (the parked
    // review finding F6): the scan never skips a letter
    // for already being on the board.
    val singleCards =
        listOf(
            BoardCard(
                "baste",
                "baste",
                listOf("raise", "salve", "taste"),
            ) to false,
            BoardCard("botch", "botch", listOf("raise", "cloth")) to true,
        )
    for ((card, isDouble) in singleCards) {
        val role = "onegap:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) > 1) {
            fail("error: $role: not a single-gap board")
        }
        val fits = poolFits(state)
        if (fits.size < 2) {
            fail("error: $role: fewer than two fits")
        }
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        val fixed = state.greens + seating
        val open = (0..4).filter { it !in fixed }
        if (open.size != 1) {
            fail("error: $role: ${open.size} open slots, expected 1")
        }
        val gap = open.single()
        val frame = frameOf(state, seating)
        val gapIsDouble =
            card.answer[gap] in
                frame.filter { it != '_' }.lowercase()
        if (gapIsDouble != isDouble) {
            fail(
                "error: $role: gap-double is $gapIsDouble, " +
                    "card expects $isDouble",
            )
        }
        val sounding =
            chantSkippingDead(state.absent)
                .filter { ch -> fits.any { it[gap] == ch.lowercaseChar() } }
        val note =
            if (isDouble) {
                "The gap's letter ${card.answer[gap].uppercase()} is " +
                    "already on the board &mdash; the scan never " +
                    "skips a letter for that, only for being dead."
            } else {
                "Slot the whole chant through the gap, " +
                    "skipping only dead letters."
            }
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "One gap at slot ${gap + 1} &mdash; which letters sound there?",
            ),
            wrap(
                bodyDiv(
                    "Frame $frame &mdash; sounding: " +
                        sounding.toList().joinToString(", "),
                ) +
                    bodyDiv("<b>${card.answer.uppercase()}</b>") +
                    promptDiv(note),
            ),
        )
    }
}
