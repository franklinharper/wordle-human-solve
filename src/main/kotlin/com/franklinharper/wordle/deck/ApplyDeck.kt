package com.franklinharper.wordle.deck

internal data class ApplyCard(
    val role: String,
    val answer: String,
    val guesses: List<String>,
    val target: String,
)

internal fun DeckBuild.buildApply() {
    // -------------------------------------------------------
    // 4. Chant drills on real boards.
    fun firstUnguessed(guesses: List<String>): String? {
        val guessed = guesses.joinToString("").toSet()
        for (ch in chant.lowercase()) {
            if (ch !in guessed) return ch.uppercase()
        }
        return null
    }

    fun chantAnswerDivs(letter: String): String {
        // The whole chant (Frank, 2026-11-30), with the
        // target letter bolded inside its chunk so the
        // continuation reads off from where it starts.
        val full = chantChunks.joinToString(SEPARATOR) { chunk ->
            chunk.replace(letter, "<b>$letter</b>")
        }
        return bodyDiv("<b>$letter</b> &mdash; $full")
    }

    val scanQuestion = "What's the first letter of the " +
        "after-RAISE chant still untested &mdash; and the " +
        "rest of the chant from there?"

    val applyCards = listOf(
        ApplyCard("apply:cloth-gray", "fuzzy", listOf("raise", "cloth"), "N"),
        ApplyCard("apply:court", "dryly", listOf("raise", "court"), "L"),
        ApplyCard("apply:adorn", "mural", listOf("raise", "adorn"), "T"),
        ApplyCard("apply:tangy", "havoc", listOf("raise", "tangy"), "O"),
        ApplyCard("apply:pilot", "civil", listOf("raise", "pilot"), "N"),
        ApplyCard("apply:cleat", "hyena", listOf("raise", "cleat"), "O"),
        ApplyCard("apply:deter", "cover", listOf("raise", "deter"), "O"),
        ApplyCard(
            "apply:fuzzy-p", "fuzzy",
            listOf("raise", "cloth", "bunny", "muddy"), "P"),
        ApplyCard(
            "apply:beefy-u", "beefy",
            listOf("raise", "olden", "eject"), "U"),
        ApplyCard(
            "apply:aloha-u", "aloha",
            listOf("raise", "float", "along"), "U"),
        ApplyCard(
            "apply:aback-y", "aback",
            listOf("raise", "float", "knack", "quack"), "Y"),
        ApplyCard(
            "apply:droll-l", "droll",
            listOf("raise", "court", "brook", "frown"), "L"),
        ApplyCard(
            "apply:buddy-d", "buddy",
            listOf("raise", "cloth", "funky", "mummy", "puppy"), "D"),
        ApplyCard(
            "apply:foggy-m", "foggy",
            listOf("raise", "cloth", "wound", "poppy"), "M"),
        ApplyCard(
            "apply:buggy-d", "buggy",
            listOf("raise", "cloth", "bunny", "bumpy"), "D"),
        ApplyCard(
            "apply:bobby-u", "bobby",
            listOf("raise", "cloth", "downy", "foggy"), "U"),
        ApplyCard(
            "apply:fuzzy-m", "fuzzy",
            listOf("raise", "cloth", "pudgy", "bunny"), "M"),
    )

    for ((role, answer, guesses, target) in applyCards) {
        validateLine(role, answer, guesses)
        // The drill is "the hunt continues from here", so
        // the board must still be open: at least one pool
        // word besides the answer must fit it (Frank,
        // 2026-11-30 — the old droll-h board was already
        // decided: DROLL was its only fit).
        val patterns = guesses.map { feedbackString(it, answer) }
        val fits = pool.filter { word ->
            guesses.indices.all {
                feedbackString(guesses[it], word) == patterns[it]
            }
        }
        if (fits.size < 2) {
            fail(
                "error: $role: board is already decided — " +
                    "only ${fits.size} pool fit(s): $fits"
            )
        }
        if (guesses[0] != "raise") {
            fail("error: $role: first guess is not RAISE")
        }
        val pattern = feedbackString("raise", answer)
        if (pattern in table && guesses.size > 1 &&
            guesses[1] != table[pattern]
        ) {
            fail(
                "error: $role: guess 2 is '${guesses[1]}', but " +
                    "the table word for $pattern is '${table[pattern]}'"
            )
        }
        for ((i, g) in guesses.withIndex()) {
            if (g == answer) {
                fail(
                    "error: $role: guess ${i + 1} solves the " +
                        "board -- the drill would be over"
                )
            }
        }
        if (firstUnguessed(guesses) != target) {
            fail(
                "error: $role: board leaves " +
                    "${firstUnguessed(guesses) ?: "None"} first, not $target"
            )
        }
        add(
            role,
            boardFront(answer, guesses, scanQuestion),
            wrap(chantAnswerDivs(target)),
        )
    }
}
