package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.loadCandidates
import java.nio.file.Path

/**
 * The guess-2 table deck: a separate deck carrying the
 * extended guess-2 table — the twelve tabled patterns
 * of strategy.md and the thirty most frequent untabled
 * RAISE patterns, each with the word the procedure
 * plays for it (Frank, 2026-12-31: extending the table
 * beats pair-search memorisation at guess 2; the words
 * are the procedure's own, so the table changes speed,
 * never the line). 42 patterns in nine sentences.
 * Families, in the pairs deck's format:
 *
 * - one ladder per sentence (phrase chunks, house
 *   ladder shape), each ladder immediately followed
 *   by its sentence's list card, then one full-list
 *   card;
 * - pattern drills: the RAISE board on the front, the
 *   table word on the back — the lookup itself.
 *
 * The build asserts every pattern is one the pool
 * actually deals and every word is in the pool, so
 * the deck cannot silently drift from the game.
 */
object Guess2Deck {
    /** The deck's expected size — the single place the number lives. */
    const val EXPECTED_COUNT = 74

    /** The full-list card's role — the single place the string lives. */
    const val FULL_ROLE = "guess2:full"

    /** One table entry: a RAISE pattern and its word. */
    class Entry(
        val pattern: String,
        val word: String,
    )

    /**
     * One sentence group: its role, the sentence, the
     * group's table entries in sentence order, and the
     * sentence's phrase chunks — the chunks joined by
     * single spaces are the sentence.
     */
    class Group(
        val role: String,
        val sentence: String,
        val entries: List<Entry>,
        val chunks: List<String>,
    ) {
        val words: List<String> get() = entries.map { it.word }
    }

    val GROUPS =
        listOf(
            Group(
                role = "guess2:table-1",
                sentence = "The tangy olden cloth stunk.",
                entries =
                listOf(
                    Entry("02000", "tangy"),
                    Entry("00001", "olden"),
                    Entry("00000", "cloth"),
                    Entry("00010", "stunk"),
                ),
                chunks = listOf("The tangy olden", "cloth stunk."),
            ),
            Group(
                role = "guess2:table-2",
                sentence = "The court pilot's cleats glint and float.",
                entries =
                listOf(
                    Entry("10000", "court"),
                    Entry("00100", "pilot"),
                    Entry("01001", "cleat"),
                    Entry("00200", "glint"),
                    Entry("01000", "float"),
                ),
                chunks = listOf("The court pilot's cleats", "glint and float."),
            ),
            Group(
                role = "guess2:table-3",
                sentence = "Adorn it, deter it, lunge!",
                entries =
                listOf(
                    Entry("11000", "adorn"),
                    Entry("10001", "deter"),
                    Entry("00002", "lunge"),
                ),
                chunks = listOf("Adorn it,", "deter it, lunge!"),
            ),
            Group(
                role = "guess2:extra-1",
                sentence = "The inept had eaten the setup: an ascot can't atone.",
                entries =
                listOf(
                    Entry("00101", "inept"),
                    Entry("02001", "eaten"),
                    Entry("00011", "setup"),
                    Entry("01010", "ascot"),
                    Entry("01002", "atone"),
                ),
                chunks =
                listOf(
                    "The inept had eaten the setup:",
                    "an ascot can't atone.",
                ),
            ),
            Group(
                role = "guess2:extra-2",
                sentence = "A trope-filled arena irked the attic's early risers.",
                entries =
                listOf(
                    Entry("10002", "trope"),
                    Entry("11001", "arena"),
                    Entry("10101", "irked"),
                    Entry("01100", "attic"),
                    Entry("12001", "early"),
                ),
                chunks =
                listOf(
                    "A trope-filled arena",
                    "irked the attic's",
                    "early risers.",
                ),
            ),
            Group(
                role = "guess2:extra-3",
                sentence = "The tardy, grimy, spiky taupe indie band.",
                entries =
                listOf(
                    Entry("12000", "tardy"),
                    Entry("10200", "grimy"),
                    Entry("00210", "spiky"),
                    Entry("02002", "taupe"),
                    Entry("00102", "indie"),
                ),
                chunks =
                listOf(
                    "The tardy, grimy,",
                    "spiky taupe",
                    "indie band.",
                ),
            ),
            Group(
                role = "guess2:extra-4",
                sentence = "Argue the irony and retch, surly Sally.",
                entries =
                listOf(
                    Entry("11002", "argue"),
                    Entry("10100", "irony"),
                    Entry("20001", "retch"),
                    Entry("10010", "surly"),
                    Entry("02010", "sally"),
                ),
                chunks =
                listOf(
                    "Argue the irony",
                    "and retch,",
                    "surly Sally.",
                ),
            ),
            Group(
                role = "guess2:extra-5",
                sentence = "An olive at first sight: antsy arson, then serum.",
                entries =
                listOf(
                    Entry("00202", "olive"),
                    Entry("00110", "sight"),
                    Entry("01020", "antsy"),
                    Entry("11010", "arson"),
                    Entry("10011", "serum"),
                ),
                chunks =
                listOf(
                    "An olive at first sight:",
                    "antsy arson,",
                    "then serum.",
                ),
            ),
            Group(
                role = "guess2:extra-6",
                sentence = "The state of the obese trait is an asset gone lousy.",
                entries =
                listOf(
                    Entry("01012", "state"),
                    Entry("00022", "obese"),
                    Entry("11100", "trait"),
                    Entry("01011", "asset"),
                    Entry("00020", "lousy"),
                ),
                chunks =
                listOf(
                    "The state of the obese trait",
                    "is an asset gone lousy.",
                ),
            ),
        )

    /** Every table entry, in group (frequency) order. */
    val ENTRIES: List<Entry> = GROUPS.flatMap { it.entries }

    fun build(repoRoot: Path): List<DeckNote> {
        val pool = loadCandidates(repoRoot).map { it.value }.toSet()
        val patterns = ENTRIES.map { it.pattern }
        if (patterns.toSet().size != patterns.size) {
            fail("error: duplicate patterns in the guess-2 table")
        }
        for (entry in ENTRIES) {
            if (entry.word !in pool) {
                fail("error: guess-2 word '${entry.word}' is not in the candidate pool")
            }
            if (pool.none { feedbackString("raise", it) == entry.pattern }) {
                fail("error: no pool word gives RAISE pattern ${entry.pattern}")
            }
        }
        for (group in GROUPS) {
            for (word in group.words) {
                if (!group.sentence.lowercase().contains(word)) {
                    fail("error: sentence '${group.sentence}' does not contain '$word'")
                }
            }
            if (group.chunks.joinToString(" ") != group.sentence) {
                fail("error: chunks of '${group.role}' do not join to its sentence")
            }
            for (chunk in group.chunks) {
                if (chunk.isBlank()) {
                    fail("error: blank chunk in '${group.role}'")
                }
            }
        }
        val notes =
            GROUPS.flatMap { group -> ladderNotes(group) + groupNote(group) } +
                fullNote() +
                drillNotes()
        if (notes.size != EXPECTED_COUNT) {
            fail("error: guess-2 deck has ${notes.size} notes, expected $EXPECTED_COUNT")
        }
        if (notes.map { it.role }.toSet().size != notes.size) {
            fail("error: duplicate roles in the guess-2 deck")
        }
        return notes
    }

    /**
     * One group's ladder, house shape: the first card
     * asks for chunk 1 cold (the front names the
     * sentence by its start, as the list card does);
     * rung k shows chunks 1..k−1 and the blank, and
     * asks for the next chunk. Backs show the chunk
     * alone, its table words bolded.
     */
    private fun ladderNotes(group: Group): List<DeckNote> = group.chunks.indices.map { k ->
        if (k == 0) {
            DeckNote(
                role = ladderRole(group, k),
                front =
                wrap(
                    bodyDiv(
                        "Recite the sentence that starts with " +
                            "\"${promptPrefix(group)}...\"",
                    ) +
                        bodyDiv("What's the first chunk?"),
                ),
                back = wrap(bodyDiv(boldWords(group.chunks[0], group.words))),
            )
        } else {
            DeckNote(
                role = ladderRole(group, k),
                front =
                wrap(
                    bodyDiv(
                        (group.chunks.take(k).map { boldWords(it, group.words) } + BLANK)
                            .joinToString(SEPARATOR),
                    ) +
                        bodyDiv("What's the next chunk?"),
                ),
                back = wrap(bodyDiv(boldWords(group.chunks[k], group.words))),
            )
        }
    }

    private fun ladderRole(
        group: Group,
        chunkIndex: Int,
    ): String = "guess2:ladder:${group.role.removePrefix("guess2:")}:${chunkIndex + 1}"

    /**
     * Pattern drills: the RAISE board the pattern makes
     * on the front — the board is what the game hands
     * the player — and the table word on the back, with
     * the fresh letters it tests.
     */
    private fun drillNotes(): List<DeckNote> = ENTRIES.map { entry ->
        DeckNote(
            role = "guess2:drill:${entry.pattern}",
            front =
            wrap(
                """<div style="margin: 6px 0;">""" +
                    tileRow("raise", entry.pattern.map { it.digitToInt() }) +
                    "</div>" +
                    bodyDiv("What's the guess-2 word?"),
            ),
            back =
            wrap(
                bodyDiv("<b>${entry.word.uppercase()}</b>") +
                    promptDiv("Tests ${freshLetters(entry.word)}"),
            ),
        )
    }

    /** The word's letters RAISE has not tested, in word order — what the word buys. */
    private fun freshLetters(word: String): String = word
        .toList()
        .distinct()
        .filter { it !in "raise" }
        .joinToString(", ") { it.uppercase() }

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
     * up to and including its first table word,
     * uppercased — the ellipsis falls right after the
     * first word to be memorised, so the prompt gives
     * the start and nothing more.
     */
    private fun promptPrefix(group: Group): String {
        val first = group.words.first()
        val tokens = group.sentence.split(" ")
        val upto =
            tokens.indexOfFirst {
                it.trimEnd(',', ';', ':', '.', '!')
                    .split("-")
                    .first()
                    .equals(first, ignoreCase = true)
            }
        if (upto < 0) {
            fail("error: sentence '${group.sentence}' does not open with '$first'")
        }
        return tokens.subList(0, upto + 1)
            .joinToString(" ") { it.trimEnd(',', ';', ':', '.', '!') }
            .uppercase()
    }

    private fun fullNote(): DeckNote = DeckNote(
        role = FULL_ROLE,
        front = wrap(bodyDiv("Recite all nine sentences.")),
        back = wrap(GROUPS.joinToString("") { groupBack(it) }),
    )

    /**
     * One group's back: the sentence alone, its table
     * words bolded — nothing else on the card.
     */
    private fun groupBack(group: Group): String = bodyDiv(boldWords(group.sentence, group.words))

    /**
     * [text] with each of [words] bolded and uppercased
     * where it appears as a whole word — a trailing
     * plural s rides along (the second sentence's
     * "cleats" carries CLEAT).
     */
    private fun boldWords(
        text: String,
        words: List<String>,
    ): String = words.fold(text) { acc, word ->
        acc.replace(Regex("(?i)\\b${Regex.escape(word)}s?\\b")) { match ->
            "<b>${match.value.uppercase()}</b>"
        }
    }
}
