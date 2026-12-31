package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.sim.Player
import java.nio.file.Path

/**
 * The closing-pair deck: a separate, small deck holding
 * only the closing-pair word list of strategy.md (the
 * Closing-pair scan section) — one list card per
 * sentence group, plus one full-list card. The list is
 * 33 words in four sentences; the words carry the 30
 * closing pairs of Player.CLOSING_PAIRS between them
 * and, as a by-product, the 30 most frequent opening
 * pairs. The build asserts both coverages against the
 * candidate pool, so the deck cannot silently drift
 * from the pool or the scan's inventory.
 */
object PairsDeck {
    /** The deck's expected size — the single place the number lives. */
    const val EXPECTED_COUNT = 5

    /** One sentence group: its role, the sentence, and the sentence's content words, in sentence order. */
    class Group(
        val role: String,
        val sentence: String,
        val words: List<String>,
    )

    val GROUPS =
        listOf(
            Group(
                role = "pairs:y-finals",
                sentence =
                "In a dingy lobby, a shaky bunny with a raspy voice madly begged " +
                    "for a tasty pansy; the balmy story wasn't ready.",
                words =
                listOf(
                    "dingy", "lobby", "shaky", "bunny", "raspy", "madly",
                    "tasty", "pansy", "balmy", "story", "ready",
                ),
            ),
            Group(
                role = "pairs:doubles-digraphs",
                sentence =
                "A gruff chill on the couch: no floss, no brush — " +
                    "just slang, depth and one trick.",
                words =
                listOf(
                    "gruff",
                    "chill",
                    "couch",
                    "floss",
                    "brush",
                    "slang",
                    "depth",
                    "trick",
                ),
            ),
            Group(
                role = "pairs:blends",
                sentence =
                "The saint turned the crank, on alert for the beast; don't drown " +
                    "the board, don't blend the clamp — spelt it right by the cairn.",
                words =
                listOf(
                    "saint", "crank", "alert", "beast", "drown", "board",
                    "blend", "clamp", "spelt", "right", "cairn",
                ),
            ),
            Group(
                role = "pairs:openings",
                sentence = "A scary, toxic, mossy trio.",
                words = listOf("scary", "toxic", "mossy"),
            ),
        )

    fun build(repoRoot: Path): List<DeckNote> {
        val pool = loadCandidates(repoRoot).map { it.value }.toSet()
        for (group in GROUPS) {
            for (word in group.words) {
                if (word !in pool) {
                    fail("error: pairs word '$word' is not in the candidate pool")
                }
                if (!group.sentence.lowercase().contains(word)) {
                    fail("error: sentence '${group.sentence}' does not contain '$word'")
                }
            }
        }
        // The closing coverage is the three closing
        // groups' business; the opening-only group's
        // words close incidentally and are not counted.
        val closingCarried =
            GROUPS
                .filter { it.role != "pairs:openings" }
                .flatMap { it.words }
                .map { it.substring(3) }
                .toSet()
        val closingListed = Player.CLOSING_PAIRS.toSet()
        if (closingCarried != closingListed) {
            fail(
                "error: the word list carries closing pairs " +
                    "${(closingCarried - closingListed).sorted()} extra and " +
                    "${(closingListed - closingCarried).sorted()} missing " +
                    "against Player.CLOSING_PAIRS",
            )
        }
        val notes = GROUPS.map { groupNote(it) } + fullNote()
        if (notes.size != EXPECTED_COUNT) {
            fail("error: pairs deck has ${notes.size} notes, expected $EXPECTED_COUNT")
        }
        if (notes.map { it.role }.toSet().size != notes.size) {
            fail("error: duplicate roles in the pairs deck")
        }
        return notes
    }

    private fun groupNote(group: Group): DeckNote = DeckNote(
        role = group.role,
        front =
        wrap(
            bodyDiv(
                "Recite the sentence that starts with " +
                    "\"${promptPrefix(group)}...\"",
            ),
        ),
        back = wrap(groupBack(group)),
    )

    /**
     * The front's prompt: the sentence's opening words
     * up to and including its first list word,
     * uppercased — the ellipsis falls right after the
     * first word to be memorised, so the prompt gives
     * the start and nothing more. The list words carry
     * opening pairs as well as closing ones, so the
     * prompt names neither.
     */
    private fun promptPrefix(group: Group): String {
        val first = group.words.first()
        val tokens = group.sentence.split(" ")
        val upto =
            tokens.indexOfFirst {
                it.trimEnd(',', ';', ':', '.').equals(first, ignoreCase = true)
            }
        if (upto < 0) {
            fail("error: sentence '${group.sentence}' does not open with '$first'")
        }
        return tokens.subList(0, upto + 1)
            .joinToString(" ") { it.trimEnd(',', ';', ':', '.') }
            .uppercase()
    }

    private fun fullNote(): DeckNote = DeckNote(
        role = "pairs:full",
        front = wrap(bodyDiv("Recite all four sentences.")),
        back = wrap(GROUPS.joinToString("") { groupBack(it) }),
    )

    /**
     * One group's back: the sentence alone, its list
     * words bolded — nothing else on the card.
     */
    private fun groupBack(group: Group): String {
        val bolded =
            group.words.fold(group.sentence) { acc, word ->
                acc.replace(Regex("(?i)\\b${Regex.escape(word)}\\b")) { match ->
                    "<b>${match.value.uppercase()}</b>"
                }
            }
        return bodyDiv(bolded)
    }
}
