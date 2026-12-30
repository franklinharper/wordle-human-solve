package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.sim.Player
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// house-allow: literal-assertions (the GUID strings are
// the genanki library's own test vectors; byte-exact
// agreement with genanki is the contract under test)
class GuidTest {
    @Test
    fun guidForMatchesGenanki() {
        // Vectors produced by the Python genanki library itself.
        assertEquals("NH23#kXToz", guidFor("wordle:mnemonic:ladder:1"))
        assertEquals("gqPp~IY7)H", guidFor("wordle:chant:full"))
        assertEquals("l~;[1G75mz", guidFor("wordle:pairs:seconds:n"))
        assertEquals("B0{y<>Ao?", guidFor("wordle:placement:loamy"))
    }

    @Test
    fun jsonDumpMatchesPython() {
        val value =
            JObj(
                listOf(
                    "a" to JArr(listOf(JNum(1), JNum(2))),
                    "b" to JStr("x\né"),
                    "c" to JBool(true),
                    "d" to JNull,
                ),
            )
        // Python's json.dumps with ensure_ascii: the newline
        // renders as \n and the é as é, separators ", " / ": ".
        val expected = """{"a": [1, 2], "b": "x\n\u00e9", "c": true, "d": null}"""
        assertEquals(expected, dumpJson(value))
    }
}

class KnowledgeTest {
    @Test
    fun loamyBoardState() {
        // The 2026-11-09 LOAMY board after RAISE + FLOAT: A, L, O
        // yellow; ALOHA parks L and O in banned slots (illegal),
        // while LOAMY, COALY, KOALA are legal.
        val state = knowledge("loamy", listOf("raise", "float"))
        assertTrue(legal("loamy", state))
        assertTrue(legal("coaly", state))
        assertTrue(legal("koala", state))
        assertFalse(legal("aloha", state))
        // FLOAT itself replays F, T — both capped at zero by the board.
        assertFalse(legal("float", state))
    }

    @Test
    fun prateBoardPinsGreens() {
        val state = knowledge("prate", listOf("raise"))
        assertEquals(mapOf(4 to 'e'), state.greens)
        assertTrue(legal("orate", state))
        assertFalse(legal("irate", state)) // I is capped at zero
    }
}

class DeckGeneratorTest {
    private val notes = DeckGenerator.build(RepoRoot.resolve())
    private val roles = notes.map { it.role }
    private val byRole = notes.associateBy { it.role }

    private fun rolesWith(prefix: String): Set<String> = roles.filter { it.startsWith(prefix) }.toSet()

    @Test
    fun buildsAllNotes() {
        assertEquals(DeckGenerator.EXPECTED_COUNT, notes.size)
        assertEquals(DeckGenerator.EXPECTED_COUNT, roles.toSet().size)
        assertTrue(notes.all { it.front.isNotBlank() })
        assertTrue(notes.all { it.back.isNotBlank() })
        // GUIDs derive from roles; distinct roles must give
        // distinct GUIDs or Anki would merge notes.
        assertEquals(
            DeckGenerator.EXPECTED_COUNT,
            notes.map { guidFor("wordle:${it.role}") }.toSet().size,
        )
    }

    @Test
    fun markdownListsEveryCard() {
        val md = deckMarkdown(notes)
        // Every card is listed under its deck-order
        // number, each entry naming its card's role: the
        // numbers run 1..EXPECTED_COUNT, no gaps, no
        // duplicates. (The listing groups by family, so
        // the numbers are not in page order; the HTML
        // page is the one in deck order. Counting
        // entries, not heading chrome — review F2.)
        val entryNumbers =
            md.lines().mapNotNull { line ->
                val number =
                    line
                        .trimStart('#', ' ')
                        .substringBefore(' ')
                        .toIntOrNull()
                number?.takeIf {
                    notes.any { note -> line.endsWith(note.role) }
                }
            }
        assertEquals(
            (1..DeckGenerator.EXPECTED_COUNT).toList(),
            entryNumbers.sorted(),
        )
        // The listing is text: no card HTML survives it.
        assertTrue(!md.contains("<div"))
        assertTrue(!md.contains("<span"))
    }

    @Test
    fun htmlRendersEveryCardVerbatim() {
        val html = deckHtml(notes)
        // Every card is rendered: its role is named and
        // its front and back appear byte-for-byte.
        assertTrue(notes.all { html.contains(it.role) })
        assertTrue(
            notes.all {
                html.contains(it.front) && html.contains(it.back)
            },
        )
    }

    @Test
    fun knowledgeFamilies() {
        assertTrue(byRole.containsKey("opener"))
        assertEquals(
            setOf("sentence:1", "sentence:2", "sentence:3"),
            rolesWith("sentence:"),
        )
        assertEquals(
            (1..6).map { "chant:ladder:$it" }.toSet() +
                setOf("chant:first", "chant:full"),
            rolesWith("chant:"),
        )
        val build = DeckBuild(RepoRoot.resolve())
        assertEquals(
            build.tableRows.map { "guess2:${it.first}" }.toSet() +
                "guess2:untabled",
            rolesWith("guess2:"),
        )
        assertEquals(
            setOf(
                "doublesfacts:middle",
                "doublesfacts:split",
                "doublesfacts:cap",
            ),
            rolesWith("doublesfacts:"),
        )
        assertEquals(
            setOf("facts:scanorder"),
            rolesWith("facts:"),
        )
    }

    @Test
    fun preScanFamily() {
        assertEquals(
            setOf("prescan:radar", "prescan:cinch", "prescan:bison"),
            rolesWith("prescan:"),
        )
        // The plays the scan produces on the three
        // boards (the fill alone would say RATTY, NINNY
        // and SILLY — that disagreement is the lesson).
        assertTrue(byRole.getValue("prescan:radar").back.contains("RANCH"))
        assertTrue(byRole.getValue("prescan:cinch").back.contains("CINCH"))
        assertTrue(byRole.getValue("prescan:bison").back.contains("SIGHT"))
    }

    @Test
    fun pairMemoryCoversTheDrilledHeads() {
        val build = DeckBuild(RepoRoot.resolve())
        val heads = build.drilledHeads()
        assertEquals(22, heads.size)
        assertEquals(
            heads.map { "pairmem:$it" }.toSet(),
            rolesWith("pairmem:"),
        )
        // Ladder cards exist exactly for the heads whose
        // seconds run to 16+, one per chunk boundary.
        val expectedLadders = mutableSetOf<String>()
        for (head in heads) {
            val seconds = Player.PAIR_TABLE.getValue(head)
            if (seconds.length >= 16) {
                for (k in 1 until pairChunks.getValue(head).size) {
                    expectedLadders += "pairladder:$head:$k"
                }
            }
        }
        assertEquals(24, expectedLadders.size)
        assertEquals(expectedLadders, rolesWith("pairladder:"))
        // Each ladder head also gets a first-chunk card
        // (Frank, 2026-12-05).
        val expectedFirsts =
            heads
                .filter { Player.PAIR_TABLE.getValue(it).length >= 16 }
                .map { "pairfirst:$it" }
                .toSet()
        assertEquals(6, expectedFirsts.size)
        assertEquals(expectedFirsts, rolesWith("pairfirst:"))
    }

    @Test
    fun memoryOrder() {
        // Frank, 2026-12-05: a list's first chunk is
        // drilled cold before its ladder, and a head's
        // complete pair scan comes after its ladders.
        fun indexOf(role: String) = notes.indexOfFirst { it.role == role }
        assertTrue(indexOf("chant:first") < indexOf("chant:ladder:1"))
        assertTrue(
            indexOf("triplemem:endings:first") <
                indexOf("triplemem:endings:ladder:1"),
        )
        assertTrue(
            indexOf("triplemem:openings:first") <
                indexOf("triplemem:openings:ladder:1"),
        )
        assertTrue(
            indexOf("pairfirst:e") < indexOf("pairladder:e:1"),
        )
        for (k in 1..4) {
            assertTrue(
                indexOf("pairladder:e:$k") < indexOf("pairmem:e"),
                "pairladder:e:$k should precede pairmem:e",
            )
        }
    }

    @Test
    fun tripleMemoryAndDrillsCoverTheInventories() {
        assertEquals(
            setOf(
                "triplemem:endings:first",
                "triplemem:endings:ladder:1",
                "triplemem:endings:ladder:2",
                "triplemem:endings:ladder:3",
                "triplemem:endings:full",
                "triplemem:openings:first",
                "triplemem:openings:ladder:1",
                "triplemem:openings:full",
            ),
            rolesWith("triplemem:"),
        )
        val triples = Player.TRIPLES_ENDINGS + Player.TRIPLES_OPENINGS
        assertEquals(16, triples.size)
        assertEquals(
            triples.map { "tripledrill:$it" }.toSet(),
            rolesWith("tripledrill:"),
        )
    }

    @Test
    fun boardFamilies() {
        assertEquals(
            setOf("abled", "adage", "aging", "aglow", "after", "amply")
                .map { "seat:$it" }
                .toSet(),
            rolesWith("seat:"),
        )
        assertEquals(9, rolesWith("phase:").size)
        assertEquals(
            setOf("aback", "abbey", "adage", "alarm", "album", "agape")
                .map { "fill:$it" }
                .toSet(),
            rolesWith("fill:"),
        )
        assertEquals(
            setOf("bleed", "booth", "brood", "abide", "abode")
                .map { "middle:$it" }
                .toSet(),
            rolesWith("middle:"),
        )
        assertEquals(
            setOf("abhor", "about", "baste", "botch")
                .map { "onegap:$it" }
                .toSet(),
            rolesWith("onegap:"),
        )
        assertEquals(
            setOf("boney", "bliss", "badly", "epoxy", "actor")
                .map { "y:$it" }
                .toSet(),
            rolesWith("y:"),
        )
        assertEquals(
            setOf("adage", "arbor", "abuse", "erect")
                .map { "completions:$it" }
                .toSet(),
            rolesWith("completions:"),
        )
        assertEquals(
            setOf("sprobe:st", "sprobe:sh", "sprobe:ss"),
            rolesWith("sprobe:"),
        )
    }

    @Test
    fun fillWordsAreTheProceduresOutput() {
        // The Step 3 fill's output word on each fill board
        // is the card's datum (not its wording): the
        // builder recomputes it, and these pins catch a
        // mirror change that alters what the fill yields.
        val expected =
            mapOf(
                "fillword:abbey" to "ANNEX",
                "fillword:abyss" to "AMASS",
                "fillword:adage" to "ALGAE",
                "fillword:affix" to "AUDIO",
            )
        assertEquals(expected.keys, rolesWith("fillword:"))
        for ((role, word) in expected) {
            assertTrue(
                byRole.getValue(role).back.contains(word),
                "$role should name the filled word $word",
            )
        }
    }

    @Test
    fun sProbeWords() {
        // The probe each S-ending card teaches is data:
        // the word the standing fact names for that ending.
        assertTrue(byRole.getValue("sprobe:st").back.contains("BLAST"))
        assertTrue(byRole.getValue("sprobe:sh").back.contains("STASH"))
        assertTrue(byRole.getValue("sprobe:ss").back.contains("AMASS"))
    }

    @Test
    fun retiredDesignStaysOut() {
        assertFalse(byRole.containsKey("doubles:happy"))
        assertFalse(byRole.containsKey("doubles:dizzy"))
        for (prefix in listOf(
            "mnemonic:",
            "apply:",
            "placement:",
            "frame:",
            "principle:",
            "pairframe:",
            "pairs:",
            "doubles:",
        )) {
            assertTrue(
                rolesWith(prefix).isEmpty(),
                "retired family $prefix reappeared",
            )
        }
    }
}
