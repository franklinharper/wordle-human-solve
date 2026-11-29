package com.franklinharper.wordle.deck

import java.nio.file.Path

/**
 * Generate Frank's "Wordle" Anki deck (port of
 * generate_anki_mnemonic_deck.py).
 *
 * The deck teaches the memorized parts of his hard-mode system:
 * 1. The guess-2 mnemonic, as a ladder over its twelve words.
 * 2. The after-RAISE chant (EARO - TILS - NUCY - HDPM -
 *    GBF - KWV - ZXQJ), as a ladder.
 * 3. The guess-2 lookup table: RAISE's feedback row -> the table word.
 * 4. Chant drills on real boards: legal lines (RAISE, the table
 *    word, then answer-list words) asking for the first chant
 *    letter still untested, and the rest of the chant from there.
 * 5. Doubles: the doubled-consonant-before-Y rule and its boards.
 * 6. Pair-frame drills: a Y-ending board whose pool
 *    completions are all doubles, where the best play is
 *    the mixed-pair word that can itself be the answer and
 *    cross-examines every double — the pair before the Y
 *    is scanned like an ending pair, and it is usually
 *    mixed.
 * 7. The ending-pair scan, memorized in two stages: the twelve
 *    first letters in three chunks (CNST - LRMW - FHPG) as a
 *    ladder, then each first letter's second letters.
 * 8. Ending-pair drills: boards whose only consistent completion
 *    over the candidate pool ends in the card's pair; the back
 *    also names any other guess-list words the board admits.
 * 9. Placement drills: boards holding three floating yellows
 *    after RAISE and the table word, with no green tile.
 * 10. Frame drills: an untabled RAISE board whose lesson is a
 *    derivation, not a unique completion — float the yellow,
 *    take the chant's head, build round the green; the back
 *    walks that derivation to the recommended guess.
 * 11. Principle drills: a board whose lesson is a general
 *    decision principle — the back names the play the
 *    principle picks, not a unique completion.
 * 12. The triple scans: the three-consonant runs that stall
 *    generation, as two ladders (endings, openings) whose
 *    backs name one triple with up to four example answers
 *    — the full set where fewer than four exist — plus a
 *    recite and a trigger card per scan.
 * 13. One-gap drills: a board with exactly one open slot,
 *    whose lesson is the one-gap scan — slot the chant
 *    through the gap and pronounce each skeleton until
 *    one sounds like a word.
 * 14. Middle doubles: the E/O rule card and four boards —
 *    a middle E or O pinned green at one slot of a middle
 *    pair, its twin slot open; every pool completion of
 *    each board carries the same vowel doubled across a
 *    middle boundary.
 *
 * Each family is built by a builder function on [DeckBuild] in
 * its own file, adding notes to the shared sink; this object
 * only orchestrates them in order.
 *
 * Every drill card's answer is asserted against its board before
 * the deck is written — a card whose board does not yield its
 * answer fails loudly (DeckError, exit 1).
 */

/** A deck build failure: the message is the whole report. */
class DeckError(message: String) : Exception(message)

internal fun fail(message: String): Nothing = throw DeckError(message)

/** A Python-style list repr of uppercase words, for error messages. */
internal fun pyList(items: Collection<String>): String =
    items.joinToString("', '", "['", "']")

object DeckGenerator {

    fun build(repoRoot: Path): List<DeckNote> {
        val b = DeckBuild(repoRoot)
        b.buildMnemonic()
        b.buildChant()
        b.buildTable()
        b.buildApply()
        b.buildDoubles()
        b.buildMiddleDoubles()
        b.buildPairFrame()
        b.buildPairScan()
        b.buildPairDrills()
        b.buildPlacement()
        b.buildFrame()
        b.buildOneGap()
        b.buildY()
        b.buildPrinciple()
        b.buildTripleScan()

        // -------------------------------------------------------
        // Assemble.
        //
        // 138 cards: 13 mnemonic (12 ladder rungs + the full
        // text), 8 chant (7 ladder rungs + full recall), 12
        // guess-2 table, 17 chant drills, 5 doubles (the before-Y
        // rule card + 4 boards), 5 middle doubles (the E/O rule
        // card + 4 boards), 1 pair-frame drill, 16
        // ending-pair scan (3
        // first-letter chunk rungs + the first-letters recall +
        // 12 seconds cards), 24 ending-pair drills, 8 placement
        // drills, 1 frame drill, 1 one-gap drill, 6 words
        // ending in Y (the discovery rule card + 5 boards),
        // 1 principle drill, 20 triple
        // scans (10 ending ladder rungs + ending recite +
        // ending trigger, 6 opening ladder rungs + opening
        // recite + opening trigger).
        if (b.notes.size != 138) {
            fail("error: deck has ${b.notes.size} notes, expected 138")
        }
        return b.notes
    }
}
