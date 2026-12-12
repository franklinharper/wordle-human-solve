package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.floatingLetters
import com.franklinharper.wordle.core.seatedFits

/**
 * The procedure drills for Steps 1–3 (2026-12-02 deck
 * grill, Q4): seat the floaters, pick the phase by the
 * unknown-letter count, and run the chant fill. Every
 * board is a legal line; every back is recomputed from
 * the board by the deck-side procedure mirrors in
 * Procedures.kt and asserted against the card's data,
 * so a card can never teach a play its own board
 * contradicts.
 */

/** One board card: (role suffix, answer, line). */
internal data class BoardCard(
    val suffix: String,
    val answer: String,
    val line: List<String>,
)

internal fun DeckBuild.stateOf(card: BoardCard): KnowledgeState {
    validateLine(card.suffix, card.answer, card.line)
    return knowledge(card.answer, card.line)
}

internal fun DeckBuild.buildSeating() {
    val cards =
        listOf(
            BoardCard("abled", "abled", listOf("raise", "cleat")),
            BoardCard("adage", "adage", listOf("raise", "atone", "algae")),
            BoardCard("aging", "aging", listOf("raise", "align")),
            BoardCard("aglow", "aglow", listOf("raise", "float")),
            BoardCard("after", "after", listOf("raise", "arena")),
            BoardCard("amply", "amply", listOf("raise", "float")),
        )
    for (card in cards) {
        val role = "seat:${card.suffix}"
        val state = stateOf(card)
        val floating =
            floatingLetters(
                state.greens,
                state.minCounts,
                state.yellowForbidden,
            )
        if (floating.size < 2) {
            fail("error: $role: fewer than two floaters to seat")
        }
        val fits = poolFits(state)
        if (fits.size < 2) {
            fail("error: $role: fewer than two pool fits")
        }
        val seating =
            primarySeating(state, card.line, fits)
                ?: fail("error: $role: no seating admits a completion")
        // The back's fits are the SKELETON fits — pool
        // fits that match the seating (core.seatedFits)
        // — not every board fit (Frank, 2026-12-05:
        // board fits there contradicted the skeleton
        // and confused).
        val skeletonFits = seatedFits(fits, seating)
        if (skeletonFits.isEmpty()) {
            fail("error: $role: no pool fit matches the seating")
        }
        val seatText =
            seating.entries
                .sortedBy { it.key }
                .joinToString(", ") { (slot, ch) ->
                    "${ch.uppercase()}@${slot + 1}"
                }
        val frame = frameOf(state, seating)
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "Seat the floaters &mdash; what skeleton does it make?",
            ),
            wrap(
                bodyDiv("Seat: $seatText") +
                    bodyDiv("Skeleton: <b>$frame</b>") +
                    promptDiv(
                        "Skeleton fits: " +
                            skeletonFits
                                .take(3)
                                .joinToString(", ") {
                                    it.uppercase()
                                } +
                            if (skeletonFits.size > 3) {
                                " +${skeletonFits.size - 3} more"
                            } else {
                                ""
                            },
                    ),
            ),
        )
    }
}

internal fun DeckBuild.buildPhase() {
    // (answer, line, unknown letters the board must show)
    val cards =
        listOf(
            Triple("buddy", listOf("raise", "cloth"), 5),
            Triple("beech", listOf("raise", "olden"), 4),
            Triple("admin", listOf("raise", "attic"), 3),
            Triple("abhor", listOf("raise", "adorn"), 2),
            Triple("abate", listOf("raise", "atone"), 2),
            Triple("abide", listOf("raise", "alike"), 2),
            Triple("adage", listOf("raise", "atone", "algae"), 1),
            Triple("aging", listOf("raise", "align"), 1),
            Triple("arbor", listOf("raise", "adorn", "arrow"), 1),
        )
    for ((answer, line, unknown) in cards) {
        val role = "phase:$answer"
        val card = BoardCard(answer, answer, line)
        val state = stateOf(card)
        val actual = unknownCount(state)
        if (actual != unknown) {
            fail(
                "error: $role: board shows $actual unknown " +
                    "letters, card says $unknown",
            )
        }
        val step =
            when {
                unknown >= 3 -> 3
                unknown == 2 -> 4
                else -> 5
            }
        val stepText =
            when (step) {
                3 -> "Step 3 &mdash; test fresh letters: build from the chant"
                4 -> "Step 4 &mdash; generate the word: middle doubles, then the scans"
                else -> "Step 5 &mdash; completions pictured: play the first that surfaces"
            }
        val known =
            state.minCounts.entries
                .filter { it.value > 0 }
                .sortedBy { it.key }
                .joinToString(", ") { (ch, n) ->
                    if (n > 1) "${ch.uppercase()}×$n" else "${ch.uppercase()}"
                }.ifEmpty { "none" }
        add(
            role,
            boardFront(
                answer,
                line,
                "How many letters are still unknown &mdash; and which step runs?",
            ),
            wrap(
                bodyDiv("<b>$unknown unknown &rarr; Step $step</b>") +
                    promptDiv("Known copies: $known. $stepText."),
            ),
        )
    }
}

internal fun DeckBuild.buildFill() {
    // First-untested-letter boards (the chant fill's
    // opening question, in the whole-chant format the
    // apply family established).
    val firstCards =
        listOf(
            BoardCard("aback", "aback", listOf("raise", "float")),
            BoardCard("abbey", "abbey", listOf("raise", "cleat")),
            BoardCard("adage", "adage", listOf("raise", "atone")),
            BoardCard("alarm", "alarm", listOf("raise", "adorn")),
            BoardCard("album", "album", listOf("raise", "float")),
            BoardCard("agape", "agape", listOf("raise", "atone")),
        )
    for (card in firstCards) {
        val role = "fill:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) < 3) {
            fail("error: $role: not a probe-phase board")
        }
        if (poolFits(state).size < 2) {
            fail("error: $role: fewer than two pool fits")
        }
        val tested = card.line.flatMap { it.toList() }.toSet()
        val rest = chantSkippingTested(tested)
        if (rest.isEmpty()) {
            fail("error: $role: the whole chant is tested")
        }
        val target = rest.first()
        val back =
            chantText.replace(
                target.toString(),
                "<b>$target</b>",
            )
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "What's the first letter of the chant still untested?",
            ),
            wrap(bodyDiv(back)),
        )
    }
    // Fill-to-a-word boards: the Step 3 fill, run over
    // the frame, completes exactly the word the back
    // names.
    val wordCards =
        listOf(
            BoardCard("abbey", "abbey", listOf("raise", "cleat")),
            BoardCard("abyss", "abyss", listOf("raise", "angst")),
            BoardCard("adage", "adage", listOf("raise", "atone")),
            BoardCard(
                "affix",
                "affix",
                listOf("raise", "attic", "anvil"),
            ),
        )
    for (card in wordCards) {
        val role = "fillword:${card.suffix}"
        val state = stateOf(card)
        if (unknownCount(state) < 3) {
            fail("error: $role: not a probe-phase board")
        }
        val fits = poolFits(state)
        val completions =
            fits.ifEmpty {
                allGuesses.filter { legal(it, state) }.sorted()
            }
        val seating =
            primarySeating(state, card.line, completions)
                ?: fail("error: $role: no seating admits a completion")
        val fixed = state.greens + seating
        val open = (0..4).filter { it !in fixed }
        val word =
            step3Fill(
                seating,
                open,
                card.line,
                completions,
                chant,
                state.absent,
            )
                ?: fail("error: $role: the fill completes no word")
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "Run the chant fill over the frame &mdash; what word comes out?",
            ),
            wrap(
                bodyDiv("<b>${word.uppercase()}</b>") +
                    promptDiv(
                        "Frame ${frameOf(state, seating)}: seat the " +
                            "floaters, then fill the open slots from " +
                            "the chant &mdash; fresh letters first, " +
                            "tested letters after.",
                    ),
            ),
        )
    }
}
