package com.franklinharper.wordle.deck

import com.franklinharper.wordle.sim.Player

/**
 * The preempting-triple drills (strategy.md, Step 3,
 * since 2026-12-03): Step 3 boards where a whole
 * window is open, so the triple scan runs before the
 * chant fill and produces the play.
 *
 * Three cards, because that is what the board space
 * actually offers — a mining pass over every answer
 * and every reachable line up to three guesses found
 * the scan firing 75 times, ALWAYS on the endings
 * window (slots 3–5): RAISE's R and S collide with
 * every opening triple, so an openings preempt never
 * occurs under RAISE-first play. Only two triples
 * ever preempt divergently: NCH and GHT. (TCH fires
 * too, but on its boards the chant fill lands on the
 * same word, so there is no preempt to teach.) Two
 * NCH boards — guess 2 and guess 3 — and one GHT.
 *
 * The first card is game #1993's own board: RAISE ->
 * 22000 on RADAR, where the scan produces RANCH in
 * seconds and the fill alone would have walked to
 * RATTY. A board earns its card only if the scan
 * genuinely preempts: a Step 3 state (3+ unknown),
 * the window fully open after Step 1 seating, a
 * triple completing a word, and the fill alone
 * producing a different word.
 */
internal fun DeckBuild.buildPreScan() {
    val specs =
        listOf(
            BoardCard("radar", "radar", listOf("raise")),
            BoardCard("cinch", "cinch", listOf("raise", "pilot")),
            BoardCard("bison", "bison", listOf("raise")),
        )
    for (card in specs) {
        val state = stateOf(card)
        val unknown = unknownCount(state)
        if (unknown < 3) {
            fail("error: prescan:${card.suffix}: not a Step 3 board")
        }
        val completions = poolFits(state)
        if (completions.isEmpty()) {
            fail("error: prescan:${card.suffix}: no pool fit")
        }
        val seating =
            primarySeating(state, card.line, completions)
                ?: fail("error: prescan:${card.suffix}: no seating")
        val fixed = state.greens + seating
        val open = (0..4).filter { it !in fixed }
        val scan =
            step3ScanPlay(
                seating,
                open,
                completions,
                chant,
                state.absent,
            ) ?: fail(
                "error: prescan:${card.suffix}: the scan does not fire",
            )
        val fillWord =
            step3FillOnly(
                seating,
                open,
                card.line,
                completions,
                chant,
            )
        if (fillWord == scan.word) {
            fail(
                "error: prescan:${card.suffix}: the fill agrees " +
                    "(${scan.word}) — no preempt to teach",
            )
        }
        val isOpenings = scan.window.first() == 0
        val inventory =
            if (isOpenings) {
                Player.TRIPLES_OPENINGS
            } else {
                Player.TRIPLES_ENDINGS
            }
        val preHit = inventory.takeWhile { it != scan.triple }
        val tried =
            preHit.joinToString(", ") { t ->
                if (t.any { it in state.absent }) {
                    "${t.uppercase()} is dead"
                } else {
                    "${t.uppercase()} makes no word"
                }
            }
        val scanSentence =
            if (tried.isEmpty()) {
                "${scan.triple.uppercase()} is the first " +
                    "${if (isOpenings) "opening" else "ending"} " +
                    "that completes a word."
            } else {
                "$tried — then ${scan.triple.uppercase()} " +
                    "completes it."
            }
        add(
            "prescan:${card.suffix}",
            boardFront(
                card.answer,
                card.line,
                "What's the play?",
            ),
            wrap(
                bodyDiv("<b>${scan.word.uppercase()}</b>") +
                    promptDiv(
                        "$unknown unknown → Step 3. Slots " +
                            "${scan.window.first() + 1}–" +
                            "${scan.window.last() + 1} are all " +
                            "open, so the " +
                            "${if (isOpenings) "openings" else "endings"} " +
                            "scan runs before the fill: " +
                            scanSentence,
                    ),
            ),
        )
    }
}
