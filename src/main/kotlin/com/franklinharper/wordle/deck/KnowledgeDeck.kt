package com.franklinharper.wordle.deck

/**
 * The knowledge cards: what strategy.md states outright,
 * before any procedure runs on a board — the opener, the
 * guess-2 mnemonic sentences, the chant, the guess-2
 * table, and the standing doubles facts. Every back is
 * derivable from the spec's text; the builders assert
 * the data underneath (the table words are answers, the
 * facts hold over the whole answer list).
 */

// How many offenders a failed assertion names in its
// error before the list is cut off.
private const val ERROR_EXAMPLE_LIMIT = 3
internal fun DeckBuild.buildKnowledge() {
    addOpenerCard()
    addSentenceCards()
    addChantCards()
    addGuess2TableCards()
    addUntabledCard()
    addMiddleDoublesCard()
    addSplitDoublesCard()
    addCapDoublesCard()
    addScanOrderCard()
}

private fun DeckBuild.addOpenerCard() {
    // The opener: guess 1 is RAISE, always.
    add(
        "opener",
        wrap(bodyDiv("What's the first guess?")),
        wrap(bodyDiv("<b>RAISE</b>")),
    )
}

private fun DeckBuild.addSentenceCards() {
    // The guess-2 mnemonic: nine sentences whose content
    // words are the 42 table words. One card per
    // sentence (the 2026-12-02 deck grill: the deck
    // drills strategy.md, whose guess-2 section is the
    // sentences themselves; the pattern -> word mapping
    // is the table family's job). The sentences and
    // their words live in Guess2Deck — the one source
    // both decks draw on.
    val sentences =
        Guess2Deck.GROUPS.map { group -> group.sentence to group.words }
    val tableWords = tableRows.map { it.second }.toSet()
    for ((i, sentence) in sentences.withIndex()) {
        val (text, words) = sentence
        for (w in words) {
            if (w !in tableWords) {
                fail("error: sentence word '$w' is not a table word")
            }
            if (!text.lowercase().contains(w)) {
                fail("error: sentence '$text' does not contain '$w'")
            }
        }
        val back =
            words.fold(text) { acc, w ->
                acc.replace(Regex("(?i)\\b${Regex.escape(w)}[a-z']*")) { m ->
                    "<b>${m.value.uppercase()}</b>"
                }
            }
        add(
            "sentence:${i + 1}",
            wrap(bodyDiv("Recite sentence ${i + 1} of the guess-2 mnemonic.")),
            wrap(bodyDiv(back)),
        )
    }
    if (sentences.flatMap { it.second }.toSet() != tableWords) {
        fail("error: the sentences do not cover the table words")
    }
}

private fun DeckBuild.addChantCards() {
    // The chant: a first-word card (EARO is drilled
    // cold, not just given on rung 1 — Frank,
    // 2026-12-05), six ladder rungs, and the full
    // recall.
    add(
        "chant:first",
        wrap(
            bodyDiv(
                "What is the first word of the " +
                    "after-RAISE chant?",
            ),
        ),
        wrap(bodyDiv("<b>EARO</b>")),
    )
    for (k in 1 until chantChunks.size) {
        val (front, back) =
            ladderPair(
                chantChunks,
                k,
                "What's the next word of the after-RAISE chant?",
            )
        add("chant:ladder:$k", front, back)
    }
    add(
        "chant:full",
        wrap(bodyDiv("Recite the whole chant.")),
        wrap(
            bodyDiv(chantText) +
                promptDiv(
                    "Every letter, in the order answers use " +
                        "them &mdash; RAISE's five sit at their " +
                        "frequency places, already tested by the " +
                        "time the chant runs. Groups of " +
                        "4-4-4-4-3-3-4.",
                ),
        ),
    )
}

private fun DeckBuild.addGuess2TableCards() {
    // The guess-2 lookup table: RAISE's pattern -> the
    // word the spec plays.
    for ((pattern, word, letters) in tableRows) {
        // The bar is the candidate pool, not answers.txt
        // alone: four extension words (IRKED, TAUPE,
        // INDIE, ANTSY) are extra candidates the
        // procedure itself plays — the original twelve
        // all happened to be answers, so the stricter
        // check never bit before the extension.
        if (word !in pool) {
            fail("error: table word '$word' is not a candidate")
        }
        if (answers.none { feedbackString("raise", it) == pattern }) {
            fail("error: no answer gives RAISE pattern $pattern")
        }
        val front =
            wrap(
                """<div style="margin: 6px 0;">""" +
                    tileRow("raise", pattern.map { it.digitToInt() }) +
                    "</div>" +
                    bodyDiv("What's the next guess?"),
            )
        val back =
            wrap(
                bodyDiv("<b>${word.uppercase()}</b>") +
                    promptDiv("Tests $letters"),
            )
        add("guess2:$pattern", front, back)
    }
}

private fun DeckBuild.addUntabledCard() {
    // The untabled branch (strategy.md, Guess 2): a
    // pattern outside the 42 has no table word —
    // the Guesses 3–6 procedure runs from guess 2.
    // (Restaged 2026-12-31: ABATE's pattern 01002
    // joined the table with the extension — ATONE —
    // so the branch is shown on AGING's 01200.)
    run {
        val answer = "aging"
        val pattern = feedbackString("raise", answer)
        if (tableRows.any { it.first == pattern }) {
            fail(
                "error: guess2:untabled: pattern $pattern " +
                    "is one of the 42 after all",
            )
        }
        add(
            "guess2:untabled",
            boardFront(
                answer,
                listOf("raise"),
                "RAISE gives this pattern. " +
                    "What's the guess-2 move?",
            ),
            wrap(
                bodyDiv("<b>No table word</b>") +
                    promptDiv(
                        "Pattern $pattern isn't one of the " +
                            "forty-two. Go to the Guesses 3–6 " +
                            "procedure, starting at guess 2.",
                    ),
            ),
        )
    }
}

private fun DeckBuild.addMiddleDoublesCard() {
    // The standing doubles facts (strategy.md, Standing
    // facts). Each claim is asserted over the whole
    // answer list at build time, so a list refresh that
    // falsifies one fails the build instead of teaching
    // a falsehood.
    // The fact's scope is the vowels, as strategy.md's
    // Standing facts now state (amended 2026-12-03,
    // review F5): E and O are the only vowels that
    // double side by side across the middle; A, I and
    // U never do. Consonants double there freely
    // (ABBEY, ALLAY) — the fact is not about them, and
    // the card must not claim it is.
    val badMiddle =
        answers.filter { w ->
            (w[1] == w[2] && w[1] in "aiu") ||
                (w[2] == w[3] && w[2] in "aiu")
        }
    if (badMiddle.isNotEmpty()) {
        fail(
            "error: answers double A, I or U across the " +
                "middle: ${badMiddle.take(ERROR_EXAMPLE_LIMIT)}",
        )
    }
    val eoMiddle =
        answers.count { w ->
            (w[1] == w[2] && w[1] in "eo") ||
                (w[2] == w[3] && w[2] in "eo")
        }
    if (eoMiddle == 0) {
        fail("error: no answer doubles E or O across the middle")
    }
    add(
        "doublesfacts:middle",
        wrap(
            bodyDiv(
                "Which vowels can double side by side " +
                    "across the middle (slots 2&ndash;3 or 3&ndash;4)?",
            ),
        ),
        wrap(
            bodyDiv("<b>E and O</b> &mdash; the only vowels that do") +
                promptDiv(
                    "$eoMiddle answers carry an EE or OO there. " +
                        "With E or O pinned at one slot of a " +
                        "middle pair, the double is Step 4's " +
                        "first try.",
                ),
        ),
    )
}

private fun DeckBuild.addSplitDoublesCard() {
    val iiAnswers = answers.filter { "ii" in it }
    if (iiAnswers.toSet() != setOf("radii")) {
        fail("error: answers containing II: $iiAnswers (expected only RADII)")
    }
    if (answers.any { "aa" in it } || answers.any { "uu" in it }) {
        fail("error: an answer contains AA or UU side by side")
    }
    add(
        "doublesfacts:split",
        wrap(
            bodyDiv(
                "Which letters never double side by side, " +
                    "and how do they double instead?",
            ),
        ),
        wrap(
            bodyDiv("<b>A, I and U</b> &mdash; they split") +
                promptDiv(
                    "AA and UU appear in no answer; II only in RADII. " +
                        "A doubled A, I or U sits split, one copy each side of other letters.",
                ),
        ),
    )
}

private fun DeckBuild.addCapDoublesCard() {
    add(
        "doublesfacts:cap",
        wrap(bodyDiv("When is a double off the table?")),
        wrap(
            bodyDiv("<b>Only when a gray copy caps the count</b>") +
                promptDiv(
                    "Otherwise doubles are always in play &mdash; " +
                        "a letter already on the board can still be the gap's letter.",
                ),
        ),
    )
}

private fun DeckBuild.addScanOrderCard() {
    // The scan-order fact (strategy.md, Standing
    // facts): the keyboard shows which letters are
    // alive; it is never the scan order.
    add(
        "facts:scanorder",
        wrap(bodyDiv("What sets the scan order?")),
        wrap(
            bodyDiv("<b>The chant</b>") +
                promptDiv(
                    "For the pair and one-gap scans — " +
                        "never the keyboard, which only " +
                        "shows which letters are alive. " +
                        "Triple scans run in inventory " +
                        "order, not the chant.",
                ),
        ),
    )
}
