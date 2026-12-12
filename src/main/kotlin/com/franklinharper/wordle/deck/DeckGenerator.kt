package com.franklinharper.wordle.deck

import java.nio.file.Path

/**
 * Generate Frank's "Wordle" Anki deck.
 *
 * The deck drills strategy.md and nothing else (the
 * 2026-12-02 deck grill): one family per procedure the
 * spec names, and every card's back is derivable from
 * the spec's current text. It replaced the 2026-11 deck
 * wholesale — Frank deleted the old deck in Anki and
 * installed this one fresh, so no role survives from
 * the old design unless the new spec re-earns it.
 *
 * Knowledge and memory (what the spec states outright):
 * 1. The opener and the guess-2 mnemonic sentences.
 * 2. The after-RAISE chant (EARO – TILS – NUCY – HDPM –
 *    GBF – KWV – ZXQJ), as a ladder plus full recall.
 * 3. The guess-2 lookup table: RAISE's pattern -> the
 *    table word.
 * 4. The pair scan's seconds, memorized per head
 *    (chunked ladders for the long lists, full recall
 *    for every drilled head).
 * 5. The triple scan's inventories, memorized by
 *    family (endings) and alphabetically (openings).
 * 6. The standing doubles facts.
 *
 * Procedures on boards (legal lines; every back is
 * recomputed from its board by the procedure mirrors
 * in Procedures.kt and asserted before the deck is
 * written):
 * 7. Step 1 — seat the floaters.
 * 8. Step 2 — pick the phase by the unknown-letter
 *    count.
 * 9. Step 3 — the chant fill: first untested letter,
 *    and the fill run to a word.
 * 10. Step 4 — the pair scan (one board per drilled
 *     head), the triple scan (one board per triple),
 *     middle doubles (positive and negative boards),
 *     and the one-gap scan.
 * 11. The Y-ending cue in its branches.
 * 12. Step 5 — completions pictured, including the
 *     never-probe trap.
 * 13. The S-probe: S green at slot 4 from RAISE, where
 *     no guess-2 table word carries S.
 *
 * Each family is built by a builder function on
 * [DeckBuild] in its own file, adding notes to the
 * shared sink; this object only orchestrates them.
 */

/** A deck build failure: the message is the whole report. */
class DeckError(
    message: String,
) : Exception(message)

internal fun fail(message: String): Nothing = throw DeckError(message)

/** A Python-style list repr of uppercase words, for error messages. */
internal fun pyList(items: Collection<String>): String = items.joinToString("', '", "['", "']")

object DeckGenerator {
    /** The deck's expected size — the single place
     * the number lives (review F3); the generator
     * checks against it and the tests reference it. */
    const val EXPECTED_COUNT = 176

    /**
     * Roles the retired deck design used that must never
     * reappear (review F5, 2026-11-21, adopted as a build
     * requirement of the 2026-12-02 rebuild): the two
     * doubles boards whose families were dropped, named
     * here so a careless paste from the old deck fails
     * the build instead of shipping.
     */
    private val retiredRoles =
        setOf(
            "doubles:happy",
            "doubles:dizzy",
        )

    /** Whole families of the retired design, by prefix:
     * none of these may reappear either. */
    private val retiredPrefixes =
        listOf(
            "mnemonic:",
            "apply:",
            "placement:",
            "frame:",
            "principle:",
            "pairframe:",
            "pairs:",
            "doubles:",
            "triplescan:",
            "endingpairs:",
        )

    fun build(repoRoot: Path): List<DeckNote> {
        val b = DeckBuild(repoRoot)
        b.buildKnowledge()
        b.buildPairMemory()
        b.buildTripleMemory()
        b.buildSeating()
        b.buildPhase()
        b.buildPreScan()
        b.buildFill()
        b.buildPairDrills()
        b.buildTripleDrills()
        b.buildMiddleDoubles()
        b.buildOneGap()
        b.buildY()
        b.buildCompletions()
        b.buildSProbe()

        // -------------------------------------------------------
        // Assemble.
        //
        // 176 cards: 29 knowledge (1 opener, 3 sentences,
        // 8 chant, 12 table + 1 untabled branch,
        // 3 doubles facts, 1 scan-order fact), 52 pair
        // memory (22 full recall + 24 ladder + 6 first
        // chunk), 8 triple
        // memory, 6 seating, 9 phase, 3 pre-scan,
        // 10 chant fill, 22 pair drills, 16 triple
        // drills, 5 middle doubles, 4 one-gap, 5 Y,
        // 4 completions, 3 S-probe.
        for (note in b.notes) {
            if (note.role in retiredRoles ||
                retiredPrefixes.any { note.role.startsWith(it) }
            ) {
                fail(
                    "error: retired role '${note.role}' in " +
                        "the deck — the 2026-12-02 design " +
                        "dropped that family",
                )
            }
        }
        if (b.notes.size != EXPECTED_COUNT) {
            fail(
                "error: deck has ${b.notes.size} notes, " +
                    "expected $EXPECTED_COUNT",
            )
        }
        if (b.notes
                .map { it.role }
                .toSet()
                .size != b.notes.size
        ) {
            fail("error: duplicate roles in the deck")
        }
        return b.notes
    }
}
