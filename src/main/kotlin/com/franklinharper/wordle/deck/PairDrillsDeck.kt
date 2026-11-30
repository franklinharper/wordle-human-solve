package com.franklinharper.wordle.deck

internal data class PairCard(
    val role: String,
    val pair: String,
    val answer: String,
    val guesses: List<String>,
)

// The ending-pair scan's 24 pairs, in scan order — the
// single definition (review F2, 2026-11-29): the drills
// assert their cards cover exactly this list, and the
// Y family derives its partner table from it.
internal val endingScanPairs: List<String> = listOf(
    "CH", "CK", "NG", "NT", "NK", "ND", "ST", "SH",
    "SS", "TH", "LL", "LT", "LD", "RT", "RD", "RN",
    "RK", "MP", "WN", "FF", "FT", "HT", "PT", "GH",
)

// Pairs with no board meeting the 2026-11-28 cue
// standard; declared here and pinned in DeckTest
// (review F4, 2026-11-29), so weakening a drill by
// adding a pair is a deliberate, reviewed change.
internal val legacyPairs: Set<String> = setOf(
    "CH", "CK", "NK", "LL", "LD",
    "MP", "WN", "FF", "HT", "GH",
)

// Pairs whose first letter RAISE itself pins green at
// slot 4: the pin stands, the partner shows yellow.
internal val sPinnedPairs: Set<String> =
    setOf("ST", "SH")

// Any-ending drills (Frank, 2026-11-30): the board
// pins S green at slot 4 with the second S unproven,
// and the task is to find the ending -- any word
// ending in the pair that fits solves the card, so
// there is no single answer and no uniqueness or cue
// assertion. Declared here and pinned in DeckTest,
// like the other exception sets.
internal val anyEndingPairs: Set<String> = setOf("SS")

internal fun DeckBuild.buildPairDrills() {
    // -------------------------------------------------------
    // 8. Ending-pair drills, one per pair.
    //
    // Construction rules, all asserted: where RAISE's
    // pattern is tabled, guess 2 is the mnemonic's table
    // word; on untabled patterns guess 2 is a free probe
    // (its hard-mode legality is asserted like every later
    // guess — the Y family's rule). Every board carries at
    // least one green and one yellow somewhere; at slots
    // 4-5 at most one letter of the pair may be green, and
    // only where the system's own line pins it.
    //
    // The cue standard (Frank, 2026-11-28, replacing the
    // 2026-11-15 one-letter cue): both letters of the pair
    // show yellow on the board — known present, never
    // green — and the answer ends in a clean pair (a vowel
    // at slot 3, never a three-consonant combo; that shape
    // is the triple scan's, a different drill). ST and SH
    // are the forced exception to "never green": RAISE
    // itself pins S green at slot 4 on every such board,
    // so the pin stands and the partner shows yellow.
    // SS is the any-ending exception (see anyEndingPairs):
    // its board pins S at slot 4 with the double unproven,
    // and any SS-ending word that fits solves the card.
    // Ten pairs have no board meeting the standard under
    // these rules (mined exhaustively 2026-11-28 — the
    // table word greens a pair letter, or no legal probe
    // cues the partner): they are declared in legacyPairs
    // below, keep their old boards, and answer only to
    // the old one-letter cue.
    //
    // Each back also names the pair's head letter's scan
    // group — "R scan: T D N K" — derived from
    // endingScanPairs (Frank, 2026-11-29), so the drill
    // reinforces the scan, not just its own pair.
    //
    // The uniqueness above holds over the pool. The back
    // also names every other word on the guess list the
    // board admits ("— also …"), derived from the guess
    // list: possible solutions from the player's seat
    // (Frank, 2026-11-16) — the guess list is what the
    // game enforces, and the answer list is not
    // authoritative, so a board can admit playable words
    // beyond its pool answer.
    val pairCards = listOf(
        PairCard("pairs:ch", "CH", "torch", listOf("raise", "court")),
        PairCard("pairs:ck", "CK", "truck", listOf("raise", "court")),
        PairCard("pairs:ng", "NG", "being", listOf("raise", "neigh")),
        PairCard("pairs:nt", "NT", "gaunt", listOf("raise", "tangy")),
        PairCard("pairs:nk", "NK", "think", listOf("raise", "glint")),
        PairCard("pairs:nd", "ND", "blend", listOf("raise", "olden")),
        PairCard("pairs:st", "ST", "crust", listOf("raise", "torso")),
        PairCard("pairs:sh", "SH", "clash", listOf("raise", "chasm")),
        PairCard("pairs:ss", "SS", "bless", listOf("raise", "guest")),
        PairCard("pairs:th", "TH", "smith", listOf("raise", "shift")),
        PairCard("pairs:ll", "LL", "atoll", listOf("raise", "float")),
        PairCard("pairs:lt", "LT", "fault", listOf("raise", "tangy", "fatal")),
        PairCard("pairs:ld", "LD", "guild", listOf("raise", "glint")),
        PairCard("pairs:rt", "RT", "alert", listOf("raise", "alter")),
        PairCard("pairs:rd", "RD", "beard", listOf("raise", "debar")),
        PairCard("pairs:rn", "RN", "stern", listOf("raise", "sneer")),
        PairCard("pairs:rk", "RK", "quirk", listOf("raise", "krill")),
        PairCard("pairs:mp", "MP", "slump", listOf("raise", "stunk", "soupy")),
        PairCard("pairs:wn", "WN", "blown", listOf("raise", "cloth", "blond")),
        PairCard("pairs:ff", "FF", "bluff", listOf("raise", "cloth", "flung")),
        PairCard("pairs:ft", "FT", "drift", listOf("raise", "trick", "fritz")),
        PairCard("pairs:ht", "HT", "yacht", listOf("raise", "tangy")),
        PairCard("pairs:pt", "PT", "inept", listOf("raise", "piety")),
        PairCard("pairs:gh", "GH", "thigh", listOf("raise", "glint")),
    )

    if (pairCards.map { it.pair } != endingScanPairs) {
        fail(
            "error: pair drill cards do not cover the " +
                "ending-scan pair list exactly"
        )
    }

    for ((role, pair, answer, guesses) in pairCards) {
        if (!answer.endsWith(pair.lowercase())) {
            fail(
                "error: $role: ${answer.uppercase()} does not " +
                    "end in $pair"
            )
        }
        if (answer !in pool) {
            fail("error: $role: '$answer' is not in the candidate pool")
        }
        if (guesses[0] != "raise") {
            fail("error: $role: first guess is not RAISE")
        }
        for ((i, g) in guesses.withIndex()) {
            if (g !in pool) {
                fail("error: $role: '$g' is not in the candidate pool")
            }
            if (g == answer) {
                fail(
                    "error: $role: guess ${i + 1} solves the " +
                        "board -- the drill would be over"
                )
            }
            if (i > 0 && !legal(g, knowledge(answer, guesses.take(i)))) {
                fail(
                    "error: $role: guess ${i + 1} (${g.uppercase()}) " +
                        "is not a legal hard-mode guess on this board"
                )
            }
        }
        val pattern = feedbackString("raise", answer)
        if (pattern in table) {
            if (guesses[1] != table[pattern]) {
                fail(
                    "error: $role: guess 2 is '${guesses[1]}', " +
                        "but the table word for $pattern is " +
                        "'${table[pattern]}'"
                )
            }
        }
        // Untabled pattern: guess 2 is a free probe; its
        // hard-mode legality was asserted in the loop above.
        if (pair in anyEndingPairs) {
            // Any-ending drill: the board's line word is
            // only a representative -- every word on its
            // line gives the same board. Asserted: S is
            // green at slot 4, nothing is green at slot
            // 5, the second S is unproven (proven count
            // exactly 1), and at least three words ending
            // in the pair fit, so "any word" is a real
            // set. The back names them all.
            val st = knowledge(answer, guesses)
            if (st.greens[3] != pair.lowercase()[0] ||
                4 in st.greens.keys
            ) {
                fail(
                    "error: $role: an any-ending board " +
                        "pins the pair's first letter green " +
                        "at slot 4 and nothing at slot 5; " +
                        "greens are ${st.greens}"
                )
            }
            if ((st.minCounts[pair.lowercase()[0]] ?: 0) != 1) {
                fail(
                    "error: $role: the pair's doubled " +
                        "letter must be unproven (count 1); " +
                        "minCounts are ${st.minCounts}"
                )
            }
            val endingFits = allGuesses.filter { w ->
                w.endsWith(pair.lowercase()) &&
                    guesses.all {
                        feedbackString(it, w) ==
                            feedbackString(it, answer)
                    }
            }.sorted()
            if (answer !in endingFits || endingFits.size < 3) {
                fail(
                    "error: $role: any-ending board admits " +
                        pyList(endingFits.map { it.uppercase() }) +
                        " -- needs the line word and at " +
                        "least three fits"
                )
            }
            val head = pair.first()
            val seconds = endingScanPairs
                .filter { it.first() == head }
                .map { it[1] }
            val backText = "<b>$pair</b> &mdash; any " +
                "$pair ending &mdash; $head scan: " +
                seconds.joinToString(" ") +
                " &mdash; fits: " +
                endingFits.joinToString(", ") { it.uppercase() } +
                "."
            add(
                role,
                boardFront(
                    answer, guesses, "What's the next guess?"
                ),
                wrap(bodyDiv(backText)),
            )
            continue
        }
        val candidates = pool.filter { w ->
            guesses.all {
                feedbackString(it, w) == feedbackString(it, answer)
            }
        }.toSet()
        if (candidates != setOf(answer)) {
            fail(
                "error: $role: board leaves " +
                    pyList(candidates.sorted().map { it.uppercase() }) +
                    ", not just ${answer.uppercase()}"
            )
        }
        val rows = guesses.map { feedbackDigits(it, answer) }
        val greens = rows.sumOf { row -> row.count { it == 2 } }
        val yellows = rows.sumOf { row -> row.count { it == 1 } }
        if (greens < 1 || yellows < 1) {
            fail(
                "error: $role: board has $greens greens and " +
                    "$yellows yellows -- every drill board needs " +
                    "at least one of each"
            )
        }
        val pairLetters = pair.lowercase().toSet()
        if (pair in legacyPairs) {
            // Declared exception to the 2026-11-28
            // standard: the old one-letter cue.
            val cued = guesses.indices.any { gi ->
                guesses[gi].indices.any { pos ->
                    guesses[gi][pos] in pairLetters &&
                        rows[gi][pos] != 0
                }
            }
            if (!cued) {
                fail(
                    "error: $role: no letter of $pair shows " +
                        "yellow or green on this board -- a " +
                        "pair drill's board must cue the pair " +
                        "it trains"
                )
            }
        } else {
            // The 2026-11-28 standard: a clean pair
            // ending, and both pair letters yellow.
            if (answer[2] !in "aeiou") {
                fail(
                    "error: $role: ${answer.uppercase()} " +
                        "ends in a three-consonant combo -- " +
                        "a pair drill's answer ends in a " +
                        "clean pair (vowel at slot 3)"
                )
            }
            val state = knowledge(answer, guesses)
            val greenLetters = state.greens.values.toSet()
            val pairLow = pair.lowercase()
            fun yellowCued(ch: Char): Boolean =
                (state.minCounts[ch] ?: 0) >= 1 &&
                    ch !in greenLetters
            val cueOk = when (pair) {
                in sPinnedPairs ->
                    state.greens[3] == 's' &&
                        if (pair == "SS") {
                            (state.minCounts['s'] ?: 0) >= 2
                        } else {
                            yellowCued(pairLow[1])
                        }
                else -> pairLow.all { yellowCued(it) }
            }
            if (!cueOk) {
                fail(
                    "error: $role: the board does not cue " +
                        "both letters of $pair yellow " +
                        "(greens ${state.greens}, minCounts " +
                        "${state.minCounts}) -- the 2026-11-28 " +
                        "cue standard"
                )
            }
        }
        val green45 = guesses.indices.flatMap { gi ->
            listOf(3, 4).filter { pos -> rows[gi][pos] == 2 }
                .map { pos -> guesses[gi][pos] }
        }.toSet()
        if (green45.size > 1 ||
            (green45.isNotEmpty() &&
                green45.first() !in pair.lowercase())
        ) {
            fail(
                "error: $role: greens at slots 4-5 are " +
                    pyList(green45.sorted().map { it.toString() }) +
                    " -- at most one letter of the pair may be " +
                    "green there, and only where the system's " +
                    "own line pins it"
            )
        }
        val alsoFits = allGuesses.filter { w ->
            w != answer && guesses.all {
                feedbackString(it, w) == feedbackString(it, answer)
            }
        }.sorted()
        // The head letter's scan group, derived from the
        // single pair list (Frank, 2026-11-29): the
        // seconds this head pairs with, in scan order,
        // the pair's own second included.
        val head = pair.first()
        val seconds = endingScanPairs
            .filter { it.first() == head }
            .map { it[1] }
        val backText = "<b>$pair</b> &mdash; ${answer.uppercase()}" +
            " &mdash; $head scan: ${seconds.joinToString(" ")}" +
            if (alsoFits.isEmpty()) {
                ""
            } else {
                " &mdash; also " +
                    alsoFits.joinToString(", ") { it.uppercase() } +
                    "."
            }
        add(
            role,
            boardFront(answer, guesses, "What's the next guess?"),
            wrap(bodyDiv(backText)),
        )
    }
}
