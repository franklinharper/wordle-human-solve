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

    /** One sentence group: its card name, the sentence, and the sentence's content words, in sentence order. */
    class Group(
        val name: String,
        val role: String,
        val sentence: String,
        val words: List<String>,
    )

    val GROUPS =
        listOf(
            Group(
                name = "Y endings",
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
                name = "Doubles and digraphs",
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
                name = "Blends",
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
                name = "Opening-only",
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
                "Closing pairs — ${group.name}. " +
                    "Recite the sentence and its words.",
            ),
        ),
        back = wrap(groupBack(group)),
    )

    private fun fullNote(): DeckNote = DeckNote(
        role = "pairs:full",
        front =
        wrap(
            bodyDiv(
                "Closing pairs — the whole list. " +
                    "Recite all four sentences.",
            ),
        ),
        back = wrap(GROUPS.joinToString("") { groupBack(it) }),
    )

    /**
     * One group's back: the sentence with its words
     * bolded, the words with both pairs marked, and
     * the pairs it carries.
     */
    private fun groupBack(group: Group): String {
        val bolded =
            group.words.fold(group.sentence) { acc, word ->
                acc.replace(Regex("(?i)\\b${Regex.escape(word)}\\b")) { match ->
                    "<b>${match.value.uppercase()}</b>"
                }
            }
        val marked =
            group.words.joinToString(" · ") { word ->
                val upper = word.uppercase()
                "<b>${upper.substring(0, 2)}</b>${upper[2]}<b>${upper.substring(3)}</b>"
            }
        // The pairs this group exists to carry: the closing
        // pairs for the three closing groups (in the scan's
        // read order), the opening pairs for the
        // opening-only group (alphabetical — no scan reads
        // them in an order).
        val pairs =
            if (group.role == "pairs:openings") {
                group.words.map { it.substring(0, 2) }.sorted()
            } else {
                Player.CLOSING_PAIRS.filter { pair ->
                    group.words.any { it.substring(3) == pair }
                }
            }
        return bodyDiv(bolded) +
            bodyDiv(marked) +
            bodyDiv("Pairs: " + pairs.joinToString(" ") { it.uppercase() })
    }
}
