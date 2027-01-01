package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.LAST_SLOT
import com.franklinharper.wordle.sim.Player

/**
 * The endgame families (2026-12-02 deck grill): the
 * Y-ending cue in its branches, Step 5 completions
 * (including the never-probe trap), and the S-probe.
 * Backs are recomputed from the boards and asserted.
 */

// The penultimate slot's index: slot 4 of 5, where an
// ending's first letter (the S of ST/SH/SS, the vowel
// before a final Y) sits.
private const val PENULTIMATE_SLOT = 3
internal fun DeckBuild.buildY() {
    // (a) The cue on sight: a vowel pinned at slot 4,
    // slot 5 open, and a Y-ending fits — the scans run
    // over the Y-endings only.
    addYCueOnSightCard()
    // (b) The _ICY shape: a vowel pinned at 3 with a
    // consonant pinned at 4, slot 5 open.
    addYIcyShapeCard()
    // (c) Y already pinned at 5: slot 5 is simply not
    // open, and no cue is needed.
    addYPinnedCard()
    // (d) The pair scan at slots 4–5 sounds nothing:
    // audition Y at 5 and scan slots 3–4 over the
    // Y-endings.
    addYFallbackCard()
    // (e) The cue shape is present but no Y-ending
    // fits: play continues uncensored.
    addYNoFitCard()
}

private fun DeckBuild.addYCueOnSightCard() {
    val card = BoardCard("boney", "boney", listOf("raise", "olden"))
    val role = "y:boney"
    val state = stateOf(card)
    if (state.greens[LAST_SLOT] != null || state.greens[PENULTIMATE_SLOT] !in Player.VOWELS) {
        fail("error: $role: not the vowel-at-4 cue shape")
    }
    val fits = poolFits(state)
    val yFits = fits.filter { it[4] == 'y' }
    if (yFits.isEmpty()) {
        fail("error: $role: no Y-ending fits the board")
    }
    val seating =
        primarySeating(state, card.line, fits)
            ?: fail("error: $role: no seating admits a completion")
    val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
    if (outcome.word == null || !outcome.word.endsWith('y')) {
        fail("error: $role: the cue does not produce a Y play")
    }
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
                    "A vowel is pinned at 4 and slot 5 is " +
                        "open &mdash; audition Y at 5. A " +
                        "Y-ending fits, so the scans run " +
                        "over Y-endings only: " +
                        yFits.joinToString(", ") { it.uppercase() },
                ),
        ),
    )
}

private fun DeckBuild.addYIcyShapeCard() {
    val card = BoardCard("bliss", "bliss", listOf("raise", "twist"))
    val role = "y:bliss"
    val state = stateOf(card)
    val icy =
        state.greens[2] in Player.VOWELS &&
            state.greens[3] != null &&
            state.greens[3] !in Player.VOWELS &&
            state.greens[4] == null
    if (!icy) {
        fail("error: $role: not the ICY cue shape")
    }
    val yFits = poolFits(state).filter { it[4] == 'y' }
    if (yFits.isEmpty()) {
        fail("error: $role: no Y-ending fits the board")
    }
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "Slot 5 is open &mdash; what does the Y cue say?",
        ),
        wrap(
            bodyDiv("<b>Audition Y at 5</b>") +
                promptDiv(
                    "A vowel at 3 with a consonant at 4 " +
                        "is the _ICY shape. Y-endings that " +
                        "fit: " +
                        yFits.joinToString(", ") { it.uppercase() } +
                        " &mdash; the scans run over those only.",
                ),
        ),
    )
}

private fun DeckBuild.addYPinnedCard() {
    val card =
        BoardCard(
            "badly",
            "badly",
            listOf("raise", "tangy", "caddy"),
        )
    val role = "y:badly"
    val state = stateOf(card)
    if (state.greens[LAST_SLOT] != 'y') {
        fail("error: $role: Y is not pinned at slot 5")
    }
    val fits = poolFits(state)
    if (fits.size < 2) {
        fail("error: $role: fewer than two fits")
    }
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "What's the play from here?",
        ),
        wrap(
            bodyDiv(
                "Fits: " +
                    fits.joinToString(", ") { it.uppercase() },
            ) +
                promptDiv(
                    "Y is pinned at 5 &mdash; slot 5 is " +
                        "simply not open. No cue, no " +
                        "audition: scan the slots that are.",
                ),
        ),
    )
}

private fun DeckBuild.addYFallbackCard() {
    val card =
        BoardCard(
            "epoxy",
            "epoxy",
            listOf("raise", "olden", "epoch"),
        )
    val role = "y:epoxy"
    val state = stateOf(card)
    val fits = poolFits(state)
    val seating =
        primarySeating(state, card.line, fits)
            ?: fail("error: $role: no seating admits a completion")
    val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
    if (outcome.escaped || outcome.via != Step4Via.PAIR_SCAN_Y) {
        fail(
            "error: $role: the Y fallback is not the play " +
                "(via=${outcome.via})",
        )
    }
    val word =
        outcome.word
            ?: fail("error: $role: Y fallback outcome carries no word")
    val pair =
        outcome.pair
            ?: fail("error: $role: Y fallback outcome carries no pair")
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "The pair scan at slots 4&ndash;5 sounds nothing. What's the play?",
        ),
        wrap(
            bodyDiv("<b>${word.uppercase()}</b>") +
                promptDiv(
                    "Audition Y at 5 and run the pair " +
                        "scan at slots 3&ndash;4 over the " +
                        "Y-endings: pair ${pair.uppercase()} sounds.",
                ),
        ),
    )
}

private fun DeckBuild.addYNoFitCard() {
    val card =
        BoardCard(
            "actor",
            "actor",
            listOf("raise", "adorn", "arrow"),
        )
    val role = "y:actor"
    val state = stateOf(card)
    if (state.greens[LAST_SLOT] != null ||
        state.greens[PENULTIMATE_SLOT] !in Player.VOWELS
    ) {
        fail("error: $role: not the vowel-at-4 cue shape")
    }
    val fits = poolFits(state)
    if (fits.size < 2 || fits.any { it[LAST_SLOT] == 'y' }) {
        fail("error: $role: expected fits, none ending in Y")
    }
    val seating =
        primarySeating(state, card.line, fits)
            ?: fail("error: $role: no seating admits a completion")
    val outcome = evaluateStep4(state, seating, fits, allGuesses, chant)
    if (outcome.word == null) {
        fail("error: $role: no play follows the failed cue")
    }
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
                    "Audition Y at 5: no Y-ending fits " +
                        "this frame, so play continues " +
                        "uncensored &mdash; the cue " +
                        "censors nothing when nothing fits.",
                ),
        ),
    )
}

internal fun DeckBuild.buildCompletions() {
    val twoFit =
        listOf(
            // ABOVE's gray V is what keeps this board
            // at two fits: with AGAVE a candidate, the
            // old RAISE/ATONE/ALGAE line fits three.
            BoardCard("adage", "adage", listOf("raise", "above", "acute", "algae")),
            BoardCard("arbor", "arbor", listOf("raise", "adorn", "arrow")),
        )
    for (card in twoFit) {
        addTwoFitCompletionCard(card)
    }
    // Exactly one fit.
    addSingleFitCompletionCard()
    // The trap: two pictured completions and a legal
    // probe that splits them — the probe is never the
    // play. (An earlier board, ARMOR after RAISE/ADORN/
    // ARROW, had no legal non-fit probe at all: the
    // pinned A, R, O and the second R leave only the
    // two fits playable.)
    addCompletionTrapCard()
}

private fun DeckBuild.addTwoFitCompletionCard(card: BoardCard) {
    val role = "completions:${card.suffix}"
    val state = stateOf(card)
    if (unknownCount(state) > 1) {
        fail("error: $role: not a completions board")
    }
    val fits = poolFits(state)
    if (fits.size != 2 || card.answer !in fits) {
        fail("error: $role: expected exactly two fits, got $fits")
    }
    val seating =
        primarySeating(state, card.line, fits)
            ?: fail("error: $role: no seating admits a completion")
    val fixed = state.greens + seating
    val open = (0..4).filter { it !in fixed }
    val ordered = surfaceOrder(fits, open, chant)
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "What's the play?",
        ),
        wrap(
            bodyDiv(
                "Pictured: " +
                    ordered.joinToString(", ") { it.uppercase() },
            ) +
                promptDiv(
                    "Play the first completion that " +
                        "surfaces. With two pictured, never " +
                        "spend the guess on a probe that " +
                        "cannot itself be the answer.",
                ),
        ),
    )
}

private fun DeckBuild.addSingleFitCompletionCard() {
    val card = BoardCard("abuse", "abuse", listOf("raise", "amuse"))
    val role = "completions:abuse"
    val state = stateOf(card)
    val fits = poolFits(state)
    if (fits != listOf("abuse")) {
        fail("error: $role: expected the single fit ABUSE, got $fits")
    }
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "What's the play?",
        ),
        wrap(
            bodyDiv("<b>ABUSE</b>") +
                promptDiv("One completion fits &mdash; play it."),
        ),
    )
}

private fun DeckBuild.addCompletionTrapCard() {
    val card =
        BoardCard(
            "erect",
            "erect",
            listOf("raise", "berry", "cower"),
        )
    val role = "completions:erect"
    val state = stateOf(card)
    val fits = poolFits(state)
    if (fits.size != 2) {
        fail("error: $role: expected exactly two fits, got $fits")
    }
    val probe =
        allGuesses
            .filter {
                legal(it, state) && it !in fits &&
                    feedbackString(it, fits[0]) !=
                    feedbackString(it, fits[1])
            }.sorted()
            .firstOrNull()
            ?: fail(
                "error: $role: no legal splitting " +
                    "non-fit probe exists",
            )
    add(
        role,
        boardFront(
            card.answer,
            card.line,
            "Two completions are pictured. A probe could split them &mdash; what's the play?",
        ),
        wrap(
            bodyDiv(
                "Play one of the pictured: " +
                    fits.joinToString(", ") { it.uppercase() },
            ) +
                promptDiv(
                    "${probe.uppercase()} is legal and " +
                        "would split them &mdash; and is " +
                        "never the play. A probe that " +
                        "cannot be the answer spends the " +
                        "guess; a pictured completion " +
                        "might end the game.",
                ),
        ),
    )
}

internal fun DeckBuild.buildSProbe() {
    // Standing fact: a table word carries S at slot 4 only
    // where its pattern pins S green there — the replay.
    if (tableRows.any { it.second[PENULTIMATE_SLOT] == 's' && it.first[PENULTIMATE_SLOT] != '2' }) {
        fail("error: a guess-2 table word tests S at slot 4")
    }
    val cards =
        listOf(
            // BOAST replaces AVAST (not an answer, so it
            // cannot carry a deck line): AMASS pins A and S
            // green at 3 and 4 and leaves B and L alive for
            // the BLAST probe.
            Triple(
                BoardCard("boast", "boast", listOf("raise", "amass")),
                "st",
                "blast",
            ),
            // CLASH replaces BRASH/ARTSY (ARTSY grays T,
            // which the STASH probe needs; an R word is
            // illegal here anyway — RAISE capped R, and a
            // second S anywhere caps S at one, which
            // STASH's two S's would break). AWASH carries
            // its only S at slot 4 and pins A, S and H
            // green at 3, 4 and 5, leaving STASH legal.
            Triple(
                BoardCard("clash", "clash", listOf("raise", "awash")),
                "sh",
                "stash",
            ),
            Triple(
                BoardCard("abyss", "abyss", listOf("raise", "angst")),
                "ss",
                "amass",
            ),
        )
    for ((card, ending, probe) in cards) {
        val role = "sprobe:$ending"
        val state = stateOf(card)
        if (state.greens[PENULTIMATE_SLOT] != 's') {
            fail("error: $role: S is not green at slot 4")
        }
        if (probe !in allGuesses || !legal(probe, state)) {
            fail("error: $role: probe $probe is not a legal guess here")
        }
        if (probe[PENULTIMATE_SLOT] != 's' || !probe.endsWith(ending)) {
            fail("error: $role: probe $probe does not carry the $ending ending")
        }
        val fits = poolFits(state)
        if (fits.none { it[PENULTIMATE_SLOT] == 's' && it.endsWith(ending) }) {
            fail("error: $role: no pool fit ends in $ending")
        }
        add(
            role,
            boardFront(
                card.answer,
                card.line,
                "S is green at slot 4. How do you probe the ${ending.uppercase()} ending?",
            ),
            wrap(
                bodyDiv("<b>${probe.uppercase()}</b>") +
                    promptDiv(
                        "Guess 2 never tests the S-endings — its word " +
                            "carries S at slot 4 only as the green's replay. " +
                            "Probe ${ending.uppercase()} " +
                            "with a word that puts S at 4 and " +
                            "the ending after it.",
                    ),
            ),
        )
    }
}
