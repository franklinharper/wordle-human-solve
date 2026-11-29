package com.franklinharper.wordle.deck

internal enum class YShape { PIN4, OPEN4, VOWEL3, VOWEL4, CCY }

internal data class YCard(
    val role: String,
    val answer: String,
    val guesses: List<String>,
    val shape: YShape,
    // The back's reason clause, after the play.
    val reason: String,
    // Guess-list fits that do not end in Y, declared
    // obscure: the builder asserts the board's non-Y fits
    // are exactly this set, so a list change that admits
    // a plausible non-Y word fails the build instead of
    // silently weakening the drill.
    val obscureFits: Set<String> = emptySet(),
)

internal fun DeckBuild.buildY() {
    // -------------------------------------------------------
    // Words ending in Y: the discovery rule and five
    // boards.
    //
    // The strategy's Y rule (grilled and entered
    // 2026-11-28, out of the 2026-11-25 SPICY game): the
    // ending-pair scan cannot generate a Y -- its pairs
    // are consonants -- so a Y ending is found by
    // elimination (slot 5 open, the scan barren, no live
    // consonant partner and no live vowel: audition Y) or
    // by recognition (a vowel pinned at slot 3 with a
    // consonant pinned at slot 4, or a vowel pinned at
    // slot 4, calls for Y at 5). Each board leaves Y
    // untested and slot 5 open, and every completion over
    // the candidate pool ends in Y -- the discovery is
    // forced over the pool. Guess-list fits that do not
    // end in Y are declared obscure per board and asserted
    // exact, the doubles family's discipline; Y-ending
    // fits are named on the back, the pair drills'
    // convention.
    add(
        "y:rule",
        wrap(
            bodyDiv(
                "Slot 5 is open and the pair scan is " +
                    "barren. What do you do?"
            )
        ),
        wrap(
            bodyDiv(
                "<b>Audition Y</b> &mdash; if slot 5 has no " +
                    "live consonant partner and no live " +
                    "vowel, Y is the letter left standing. " +
                    "Before the Y, slots 3&ndash;4 are a " +
                    "pair: CCY doubles 28%, mixed consonants " +
                    "37% (the open-frame default), vowel " +
                    "shapes 35% &mdash; those pay by " +
                    "recognition: &ndash;ICY, or a vowel " +
                    "pinned at slot 4."
            )
        ),
    )

    val yCards = listOf(
        YCard(
            "y:spicy", "spicy",
            listOf("raise", "stick"), YShape.PIN4,
            "H barren, K dead, no live vowel at 5",
            obscureFits = setOf("spics"),
        ),
        YCard(
            "y:essay", "essay",
            listOf("raise", "asset"), YShape.OPEN4,
            "E is barred from slot 5 and every consonant " +
                "ending is barren",
        ),
        YCard(
            "y:daisy", "daisy",
            listOf("raise", "waist"), YShape.VOWEL3,
            "vowel I and consonant S pinned side by side " +
                "at 3&ndash;4 call for Y at 5",
            obscureFits = setOf("baisa", "paisa"),
        ),
        YCard(
            "y:inlay", "inlay",
            listOf("raise", "final"), YShape.VOWEL4,
            "A pinned at slot 4 calls for Y at 5 " +
                "&mdash; the &ndash;AY shape",
        ),
        YCard(
            "y:fussy", "fussy",
            listOf("raise", "floss"), YShape.CCY,
            "FLOSS proves a second S is owed",
        ),
    )

    // The ending-pair scan's pairs, from the single
    // definition in PairDrillsDeck.kt (review F2,
    // 2026-11-29); the partner source for PIN4.
    val scanPairs = endingScanPairs.map { it.lowercase() }
    val pairHeads = scanPairs.map { it.first() }.toSet()
    val partnersOf = scanPairs
        .groupBy({ it.first() }, { it[1] })

    for ((role, answer, guesses, shape, reason, obscure)
        in yCards) {
        if (!answer.endsWith("y")) {
            fail("error: $role: ${answer.uppercase()} does not end in Y")
        }
        if (guesses.any { "y" in it }) {
            fail(
                "error: $role: a guess tests Y -- the " +
                    "discovery would already be made"
            )
        }
        validateLine(role, answer, guesses)
        val tableWord = table[feedbackString("raise", answer)]
        if (tableWord != null && guesses[1] != tableWord) {
            fail(
                "error: $role: guess 2 is " +
                    guesses[1].uppercase() +
                    ", but the rails play the table word " +
                    tableWord.uppercase() +
                    " after RAISE on this board"
            )
        }
        if (answer in guesses) {
            fail(
                "error: $role: a guess in the line solves " +
                    "the board -- the drill would be over"
            )
        }
        val knowledge = knowledge(answer, guesses)
        val greens = knowledge.greens
        if (greens.containsKey(4)) {
            fail(
                "error: $role: slot 5 is already green " +
                    "-- nothing left to discover"
            )
        }
        when (shape) {
            YShape.PIN4 -> {
                val head = answer[3]
                if (!greens.containsKey(3) ||
                    head !in pairHeads
                ) {
                    fail(
                        "error: $role: slot 4 must pin a " +
                            "pair-scan head green; greens " +
                            "are $greens"
                    )
                }
                val fitsAll = allGuesses.filter { w ->
                    guesses.all {
                        feedbackString(it, w) ==
                            feedbackString(it, answer)
                    }
                }
                val live = partnersOf.getValue(head).filter {
                    partner ->
                    partner !in knowledge.absent &&
                        fitsAll.any { it[4] == partner }
                }
                if (live.isNotEmpty()) {
                    fail(
                        "error: $role: scan partners of " +
                            head.uppercaseChar() +
                            " still live at slot 5: " +
                            pyList(live.map { it.toString() })
                    )
                }
            }
            YShape.OPEN4 -> {
                if (greens.containsKey(3)) {
                    fail(
                        "error: $role: slot 4 is green " +
                            "-- not an open-pair board"
                    )
                }
            }
            YShape.VOWEL3 -> {
                if (!greens.containsKey(2) ||
                    !greens.containsKey(3) ||
                    answer[2] !in "aeiou" ||
                    answer[3] in "aeiou"
                ) {
                    fail(
                        "error: $role: the recognition " +
                            "configuration (vowel pinned at " +
                            "slot 3, consonant at slot 4) " +
                            "does not hold; greens are $greens"
                    )
                }
            }
            YShape.VOWEL4 -> {
                if (greens[3] != answer[3] ||
                    answer[3] !in "aeiou"
                ) {
                    fail(
                        "error: $role: slot 4 must pin " +
                            "the answer's vowel green; " +
                            "greens are $greens"
                    )
                }
            }
            YShape.CCY -> {
                if (answer[2] != answer[3] ||
                    answer[2] in "aeiou" ||
                    (greens.containsKey(2) &&
                        greens.containsKey(3))
                ) {
                    fail(
                        "error: $role: not an unrevealed " +
                            "CCY board (answer " +
                            answer.uppercase() +
                            ", greens $greens)"
                    )
                }
            }
        }
        val candidates = pool.filter { w ->
            guesses.all {
                feedbackString(it, w) == feedbackString(it, answer)
            }
        }.toSet()
        if (answer !in candidates) {
            fail(
                "error: $role: ${answer.uppercase()} is not " +
                    "consistent with its own board"
            )
        }
        val impure = candidates.filter { !it.endsWith("y") }
        if (impure.isNotEmpty()) {
            fail(
                "error: $role: board's candidate set is " +
                    "not pure Y -- candidates not ending " +
                    "in Y: " +
                    pyList(impure.sorted().map { it.uppercase() })
            )
        }
        val fits = allGuesses.filter { w ->
            w != answer && guesses.all {
                feedbackString(it, w) == feedbackString(it, answer)
            }
        }.sorted()
        val nonY = fits.filter { !it.endsWith("y") }.toSet()
        if (nonY != obscure) {
            fail(
                "error: $role: non-Y guess fits are " +
                    pyList(nonY.sorted().map { it.uppercase() }) +
                    ", declared obscure are " +
                    pyList(obscure.sorted().map { it.uppercase() }) +
                    " -- a list change has moved the board"
            )
        }
        val alsoFits = fits.filter { it.endsWith("y") }
        val headline = when (shape) {
            YShape.CCY -> "Audition Y, then double the " +
                "${answer[2].uppercaseChar()}:"
            else -> "Audition Y:"
        }
        val cardText = "$headline <b>${answer.uppercase()}</b>" +
            " &mdash; $reason." +
            if (alsoFits.isEmpty()) {
                ""
            } else {
                " Also " +
                    alsoFits.joinToString(", ") { it.uppercase() } +
                    "."
            }
        add(
            role,
            boardFront(answer, guesses, "What's the next guess?"),
            wrap(bodyDiv(cardText)),
        )
    }
}
