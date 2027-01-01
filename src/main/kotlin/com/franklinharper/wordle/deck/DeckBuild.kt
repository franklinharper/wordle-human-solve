package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.WORD_LENGTH
import com.franklinharper.wordle.core.loadAllGuesses
import com.franklinharper.wordle.core.loadCandidates
import java.nio.file.Files
import java.nio.file.Path

// Letters in the alphabet the chant must cover, each
// exactly once.
private const val ALPHABET_SIZE = 26

/**
 * The state one deck build accumulates into: the notes sink
 * every card family adds to, the shared data the families
 * consult (the answer list and candidate pool, the guess-2
 * table, the after-RAISE chant), and the board checks they
 * share. Each card family is a builder function on this class
 * in its own file; [DeckGenerator] orchestrates them.
 */
internal class DeckBuild(
    val repoRoot: Path,
) {
    val notes = mutableListOf<DeckNote>()

    fun add(
        role: String,
        front: String,
        back: String,
    ) {
        notes.add(DeckNote(role, front, back))
    }

    val answers: Set<String> by lazy {
        val loaded =
            Files
                .readAllLines(repoRoot.resolve("answers.txt"))
                .map { it.trim() }
                .filter { it.length == 5 }
                .toSet()
        if (loaded.isEmpty()) {
            fail(
                "error: answers.txt contains no five-letter words " +
                    "-- run this from the wordle-human-solve repo root",
            )
        }
        loaded
    }

    // The candidate pool for the drill assertions, from
    // the one candidate loader (WordLists.loadCandidates:
    // answers.txt plus extra-candidates.txt) — the same
    // set the simulator and the rank command use, so the
    // deck cannot silently diverge from it. A malformed
    // entry fails the load loudly, as it does everywhere.
    val pool: Set<String> by lazy {
        loadCandidates(repoRoot).map { it.value }.toSet()
    }

    // Every word the game accepts as a guess, from the
    // fetched guess list: the list the game itself enforces
    // at entry, so it — unlike the answer list — is
    // authoritative for what can be played (Frank,
    // 2026-11-16).
    val allGuesses: Set<String> by lazy {
        loadAllGuesses(repoRoot).map { it.value }.toSet()
    }

    val tableRows =
        listOf(
            Triple("00000", "cloth", "C, L, O, T, H"),
            Triple("00001", "olden", "O, L, D, N"),
            Triple("00100", "pilot", "P, L, O, T"),
            Triple("10000", "court", "C, O, U, T"),
            Triple("10001", "deter", "D, T"),
            Triple("01000", "float", "F, L, O, T"),
            Triple("02000", "tangy", "T, N, G, Y"),
            Triple("00010", "stunk", "T, U, N, K"),
            Triple("11000", "adorn", "D, O, N"),
            Triple("01001", "cleat", "C, L, T"),
            Triple("00002", "lunge", "L, U, N, G"),
            Triple("00200", "glint", "G, L, N, T"),
            // The extension (Frank, 2026-12-31): the
            // thirty most frequent untabled patterns,
            // each with the word the Guesses 3–6
            // procedure itself plays for that pattern —
            // the table changes speed, never the line.
            // In corpus frequency order.
            Triple("00101", "inept", "N, P, T"),
            Triple("02001", "eaten", "T, N"),
            Triple("00011", "setup", "T, U, P"),
            Triple("01010", "ascot", "C, O, T"),
            Triple("01002", "atone", "T, O, N"),
            Triple("10002", "trope", "T, O, P"),
            Triple("11001", "arena", "N"),
            Triple("10101", "irked", "K, D"),
            Triple("01100", "attic", "T, C"),
            Triple("12001", "early", "L, Y"),
            Triple("12000", "tardy", "T, D, Y"),
            Triple("10200", "grimy", "G, M, Y"),
            Triple("00210", "spiky", "P, K, Y"),
            Triple("02002", "taupe", "T, U, P"),
            Triple("00102", "indie", "N, D"),
            Triple("11002", "argue", "G, U"),
            Triple("10100", "irony", "O, N, Y"),
            Triple("20001", "retch", "T, C, H"),
            Triple("10010", "surly", "U, L, Y"),
            Triple("02010", "sally", "L, Y"),
            Triple("00202", "olive", "O, L, V"),
            Triple("00110", "sight", "G, H, T"),
            Triple("01020", "antsy", "N, T, Y"),
            Triple("11010", "arson", "O, N"),
            Triple("10011", "serum", "U, M"),
            Triple("01012", "state", "T"),
            Triple("00022", "obese", "O, B"),
            Triple("11100", "trait", "T"),
            Triple("01011", "asset", "T"),
            Triple("00020", "lousy", "L, O, U, Y"),
        )

    val table: Map<String, String> =
        tableRows.associate { (pattern, word, _) -> pattern to word }

    // The chant is every letter, ranked by how many answers
    // contain it (Frank's F3 grill, 2026-11-20): RAISE's five
    // sit at their frequency places — E, A, R up front, I and
    // S mid-chant — because a scan that cannot name a letter
    // can never propose it as a double. One order serves
    // every scan; what varies is the filter (hunts skip
    // tested letters, the one-gap scan skips only dead ones).
    // CHANT_TEXT is an independent literal; the equality
    // check ties it to CHANT_CHUNKS, so editing either one
    // alone fails loudly.
    val chantChunks = listOf("EARO", "TILS", "NUCY", "HDPM", "GBF", "KWV", "ZXQJ")
    val chantText = "EARO – TILS – NUCY – HDPM – GBF – KWV – ZXQJ"

    init {
        if (chantText != chantChunks.joinToString(SEPARATOR)) {
            fail(
                "error: chant text '$chantText' does not match its " +
                    "chunks $chantChunks",
            )
        }
        // The chant is all 26 letters, each exactly once
        // (review F3, 2026-11-21, adopted as a build
        // requirement of the 2026-12-02 deck rebuild):
        // tying the two literals to each other is not
        // enough — a consistent edit that duplicated or
        // dropped a letter would pass that check and
        // silently break every scan built on the chant.
        val joined = chantChunks.joinToString("")
        if (joined.length != ALPHABET_SIZE ||
            joined.toSet() != ('A'..'Z').toSet()
        ) {
            fail(
                "error: the chant must be all 26 letters " +
                    "exactly once, got '$joined'",
            )
        }
    }

    val chant: String = chantChunks.joinToString("")

    /**
     * The chant with tested letters removed — the hunt
     * filter (Step 3's fill, the first-untested question).
     * One shared implementation (review F4, 2026-11-21,
     * adopted as a build requirement of the 2026-12-02
     * deck rebuild): a filter-semantics change lands
     * here, not at each call site.
     */
    fun chantSkippingTested(tested: Set<Char>): String {
        val up = tested.map { it.uppercaseChar() }.toSet()
        return chant.filter { it !in up }
    }

    /**
     * The chant with only dead letters removed — the
     * one-gap scan's filter, which never skips a letter
     * for already being on the board, because the gap
     * may be its double. Shares [chantSkippingTested]'s
     * implementation site for the same reason.
     */
    fun chantSkippingDead(dead: Set<Char>): String {
        val up = dead.map { it.uppercaseChar() }.toSet()
        return chant.filter { it !in up }
    }

    /** Step 2's count: letters of the word not yet seen
     * green or yellow — 5 minus the known copies. */
    fun unknownCount(state: KnowledgeState): Int = WORD_LENGTH - state.minCounts.values.sum()

    /** The pool words that fit a board state, sorted. */
    fun poolFits(state: KnowledgeState): List<String> = pool.filter { legal(it, state) }.sorted()

    /**
     * One ladder rung for a chunked text (the chant, the pair
     * scan's first letters): the front shows the chunks before
     * chunk k, then the blank, then the question — no header
     * (Frank's rule, 2026-11-07). The back shows only chunk k,
     * bolded — the one thing to add (Frank's rule, 2026-11-09).
     */
    fun ladderPair(
        chunks: List<String>,
        k: Int,
        question: String,
        backSuffix: String = "",
    ): Pair<String, String> {
        val front =
            wrap(
                bodyDiv(
                    (chunks.take(k) + BLANK).joinToString(SEPARATOR),
                ) + bodyDiv(question),
            )
        val back = wrap(bodyDiv("<b>${chunks[k]}</b>") + backSuffix)
        return front to back
    }

    /**
     * The board checks every drill line shares: the answer
     * and every guess are answer-list words, and every
     * guess after the first is a legal hard-mode guess
     * given the ones before it.
     */
    fun validateLine(
        role: String,
        answer: String,
        guesses: List<String>,
    ) {
        if (answer !in answers) {
            fail("error: $role: '$answer' is not an answer")
        }
        for ((i, g) in guesses.withIndex()) {
            if (g !in answers) {
                fail("error: $role: '$g' is not an answer")
            }
            if (i > 0 && !legal(g, knowledge(answer, guesses.take(i)))) {
                fail(
                    "error: $role: guess ${i + 1} (${g.uppercase()}) " +
                        "is not a legal hard-mode guess on this board",
                )
            }
        }
    }
}
