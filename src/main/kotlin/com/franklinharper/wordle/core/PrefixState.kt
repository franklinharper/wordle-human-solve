package com.franklinharper.wordle.core

/**
 * The knowledge state of a board built from guesses and
 * their tile patterns ONLY — the answer is never an
 * input (Frank, 2026-12-01). Post-game analysis reads
 * these prefix states in order, one per guess, so a
 * guess is judged against the board the player actually
 * saw when playing it; later rows and the answer cannot
 * leak backward into the judgement. The state mirrors
 * the deck builder's knowledge model exactly (greens
 * pinned, per-letter minimum counts and exact caps,
 * yellow-forbidden slots), derived from the patterns
 * instead of from feedback against a known answer.
 * Slots are 0-based here; display layers add 1.
 */
data class PrefixState(
    /** slot -> letter pinned green there */
    val greens: Map<Int, Char>,
    /** letter -> at least this many copies */
    val minCounts: Map<Char, Int>,
    /** letter -> exactly this many copies */
    val caps: Map<Char, Int>,
    /** letter -> slots it cannot occupy (showed yellow) */
    val yellowForbidden: Map<Char, Set<Int>>,
) {
    /** Letters known to be absent (capped at zero). */
    val dead: Set<Char>
        get() = caps.filterValues { it == 0 }.keys

    /**
     * Whether [word] may be played next under hard mode:
     * every green replayed in its slot, and every letter
     * known present used at least its known minimum number
     * of times. Nothing else is required of a guess — it
     * may reuse a dead letter, exceed a cap, or sit a
     * floater in a barred slot; those facts bar it from
     * being the answer, not from being played as a probe.
     */
    fun isLegalGuess(word: Word): Boolean {
        val value = word.value
        val counts = value.groupingBy { it }.eachCount()
        return greens.all { (slot, letter) -> value[slot] == letter } &&
            minCounts.all { (letter, min) -> (counts[letter] ?: 0) >= min }
    }

    val isEmpty: Boolean
        get() =
            greens.isEmpty() && minCounts.isEmpty() &&
                caps.isEmpty() && yellowForbidden.isEmpty()

    /** Slots a further copy of [letter] could still
     *  occupy: unpinned, and not a slot where the letter
     *  already showed yellow. */
    fun legalSlots(letter: Char): List<Int> = legalSlots(greens, yellowForbidden, letter)

    /** Letters known present with at least one copy not
     *  pinned green, mapped to that copy's legal slots. */
    fun floating(): Map<Char, List<Int>> = floatingLetters(greens, minCounts, yellowForbidden)

    /** The fate of every slot, in slot order, under
     *  Frank's definition (2026-12-04): a slot is
     *  determined when it is green, or when a floating
     *  letter is forced into it by logical elimination
     *  — every legal seating of the floaters puts the
     *  same letter there, chains included (a floater
     *  cornered to one slot can corner another into
     *  the slot it vacates). Anything else is open:
     *  filling it takes a search. Computed from board
     *  state alone — floaters, legal slots, copy
     *  counts; no dictionary enters the classification.
     *  A state with no legal seating at all (an
     *  inconsistent board, the tripwire's case) forces
     *  nothing. */
    fun slotFates(): List<SlotFate> {
        val floating = floating()
        val copies: List<Char> =
            floating.keys.flatMap { letter ->
                val pinned = greens.values.count { it == letter }
                List((minCounts[letter] ?: 0) - pinned) { letter }
            }
        val seatings = mutableListOf<Map<Int, Char>>()

        fun place(
            index: Int,
            used: Set<Int>,
            acc: Map<Int, Char>,
        ) {
            if (index == copies.size) {
                seatings += acc
                return
            }
            val letter = copies[index]
            for (slot in floating.getValue(letter)) {
                if (slot !in used) {
                    place(index + 1, used + slot, acc + (slot to letter))
                }
            }
        }
        if (copies.isNotEmpty()) place(0, emptySet(), emptyMap())
        return (0..LAST_SLOT).map { slot ->
            val green = greens[slot]
            when {
                green != null -> {
                    SlotFate.Green(green)
                }

                seatings.isEmpty() -> {
                    SlotFate.Open
                }

                else -> {
                    val alwaysSeated =
                        seatings.all { it.containsKey(slot) }
                    val letters =
                        seatings.mapNotNull { it[slot] }.toSet()
                    if (alwaysSeated && letters.size == 1) {
                        SlotFate.Forced(letters.single())
                    } else {
                        SlotFate.Open
                    }
                }
            }
        }
    }
}

/** How a slot stands in a prefix state: pinned green,
 *  forced by elimination, or open (a search fills it). */
sealed interface SlotFate {
    data class Green(
        val letter: Char,
    ) : SlotFate

    data class Forced(
        val letter: Char,
    ) : SlotFate

    data object Open : SlotFate
}

/**
 * Slots a further copy of [letter] could still occupy:
 * unpinned, and not a slot where the letter already
 * showed yellow. The one implementation, shared by
 * [PrefixState] and by the simulator (whose state is the
 * deck's KnowledgeState — the same three maps).
 */
fun legalSlots(
    greens: Map<Int, Char>,
    yellowForbidden: Map<Char, Set<Int>>,
    letter: Char,
): List<Int> = (0..LAST_SLOT).filter { slot ->
    greens[slot] == null &&
        slot !in yellowForbidden[letter].orEmpty()
}

/**
 * Letters known present with at least one copy not
 * pinned green, mapped to that copy's legal slots.
 */
fun floatingLetters(
    greens: Map<Int, Char>,
    minCounts: Map<Char, Int>,
    yellowForbidden: Map<Char, Set<Int>>,
): Map<Char, List<Int>> {
    val out = mutableMapOf<Char, List<Int>>()
    for ((letter, min) in minCounts) {
        val pinned = greens.values.count { it == letter }
        if (min - pinned > 0) {
            out[letter] = legalSlots(greens, yellowForbidden, letter)
        }
    }
    return out
}

/** The state after the first [upTo] rows of a board. */
fun prefixState(
    guesses: List<Word>,
    rows: List<List<Tile>>,
    upTo: Int,
): PrefixState {
    require(guesses.size == rows.size) {
        "guesses (${guesses.size}) and board rows " +
            "(${rows.size}) differ"
    }
    require(upTo in 0..guesses.size) {
        "upTo $upTo out of range 0..${guesses.size}"
    }
    val greens = mutableMapOf<Int, Char>()
    val minCounts = mutableMapOf<Char, Int>()
    val caps = mutableMapOf<Char, Int>()
    val yellowForbidden =
        mutableMapOf<Char, MutableSet<Int>>()
    for (r in 0 until upTo) {
        val guess = guesses[r].value
        val guessCounts = guess.groupingBy { it }.eachCount()
        val coloredCounts =
            absorbRow(guess, rows[r], greens, yellowForbidden)
        for (ch in guessCounts.keys) {
            updateLetterCounts(
                ch,
                guessCounts,
                coloredCounts,
                minCounts,
                caps,
            )
        }
    }
    for (ch in caps.keys) {
        minCounts[ch] = caps.getValue(ch)
    }
    return PrefixState(
        greens,
        minCounts,
        caps,
        yellowForbidden.mapValues { it.value.toSet() },
    )
}

/**
 * One board row absorbed into the running state: greens
 * pinned, yellow slots forbidden. Returns the row's
 * colored counts — how many copies of each letter the
 * row shows green or yellow.
 */
private fun absorbRow(
    guess: String,
    row: List<Tile>,
    greens: MutableMap<Int, Char>,
    yellowForbidden: MutableMap<Char, MutableSet<Int>>,
): Map<Char, Int> {
    val coloredCounts = mutableMapOf<Char, Int>()
    for (i in 0..LAST_SLOT) {
        val ch = guess[i]
        when (row[i]) {
            Tile.GREEN -> {
                greens[i] = ch
                coloredCounts[ch] =
                    (coloredCounts[ch] ?: 0) + 1
            }

            Tile.YELLOW -> {
                coloredCounts[ch] =
                    (coloredCounts[ch] ?: 0) + 1
                yellowForbidden
                    .getOrPut(ch) { mutableSetOf() }
                    .add(i)
            }

            Tile.GRAY -> {
                // Gray tiles record nothing: no colored
                // count, no forbidden slot.
            }
        }
    }
    return coloredCounts
}

/**
 * One letter's minimum and cap after a row: the minimum
 * rises to the row's colored count when that is higher,
 * and a letter the row shows fewer colored copies of
 * than the guess holds is capped at the colored count.
 */
private fun updateLetterCounts(
    ch: Char,
    guessCounts: Map<Char, Int>,
    coloredCounts: Map<Char, Int>,
    minCounts: MutableMap<Char, Int>,
    caps: MutableMap<Char, Int>,
) {
    minCounts[ch] =
        maxOf(
            minCounts[ch] ?: 0,
            coloredCounts[ch] ?: 0,
        )
    if ((coloredCounts[ch] ?: 0) <
        guessCounts.getValue(ch)
    ) {
        caps[ch] = coloredCounts[ch] ?: 0
    }
}
