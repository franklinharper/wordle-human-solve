package com.franklinharper.wordle.deck

import com.franklinharper.wordle.core.RepoRoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
        val value = JObj(
            listOf(
                "a" to JArr(listOf(JNum(1), JNum(2))),
                "b" to JStr("x\né"),
                "c" to JBool(true),
                "d" to JNull,
            )
        )
        // Python's json.dumps with ensure_ascii: the newline
        // renders as \n and the é as é, separators ", " / ": ".
        val expected =
            "{\"a\": [1, 2], \"b\": \"x\\n\\u00e9\", " +
                "\"c\": true, \"d\": null}"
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
    @Test
    fun buildsAllNotes() {
        val notes = DeckGenerator.build(RepoRoot.resolve())
        assertEquals(138, notes.size)
        assertEquals(138, notes.map { it.role }.toSet().size)
        val byRole = notes.associateBy { it.role }
        assertTrue(byRole.getValue("frame:truce").back.contains("TROPE"))
        assertTrue(byRole.getValue("principle:dicky").back.contains("DICKY"))
        assertTrue(byRole.getValue("pairframe:campy").back.contains("CAMPY"))
        assertTrue(byRole.getValue("onegap:clout").back.contains("CLOUT"))
        assertTrue(byRole.getValue("middle:breed").back.contains("BREED"))
        assertTrue(byRole.getValue("middle:breed").back.contains("PREED"))
        assertFalse(byRole.getValue("middle:breed").back.contains("ERRED"))
        assertTrue(byRole.getValue("middle:pooch").back.contains("POOCH"))
        assertTrue(byRole.getValue("y:rule").back.contains("Audition Y"))
        assertTrue(byRole.getValue("y:spicy").back.contains("SPICY"))
        assertTrue(byRole.getValue("y:essay").back.contains("ESSAY"))
        assertTrue(byRole.getValue("y:daisy").back.contains("DAISY"))
        assertTrue(byRole.getValue("y:fussy").back.contains("FUSSY"))
        assertTrue(byRole.getValue("pairs:th").back.contains("SMITH"))
        assertTrue(byRole.getValue("pairs:ng").back.contains("BEING"))
        assertTrue(
            byRole.getValue("pairs:rt").back
                .contains("R scan: T D N K")
        )
        assertTrue(
            byRole.getValue("pairs:th").back.contains("T scan: H")
        )
        assertTrue(
            byRole.getValue("pairs:ll").back
                .contains("L scan: L T D")
        )
        assertTrue(byRole.getValue("y:inlay").back.contains("INLAY"))
        // The legacy pair set is pinned exactly (review
        // F4, 2026-11-29): adding a pair weakens its
        // drill, so it must be a deliberate diff here.
        assertEquals(
            setOf(
                "CH", "CK", "NK", "LL", "LD",
                "MP", "WN", "FF", "HT", "GH",
            ),
            legacyPairs,
        )
        // Same pin for the S-pinned exception set
        // (review F2, 2026-11-30): adding a pair here
        // weakens its drill's cue standard, so it too
        // must be a deliberate diff. SS left the set on
        // 2026-11-30, becoming the any-ending drill.
        assertEquals(
            setOf("ST", "SH"),
            sPinnedPairs,
        )
        assertEquals(
            setOf("SS"),
            anyEndingPairs,
        )
        assertTrue(
            byRole.getValue("pairs:ss").back
                .contains("any SS ending")
        )
        assertTrue(
            byRole.getValue("pairs:ss").back.contains("BLESS")
        )
        assertFalse(byRole.containsKey("doubles:dizzy"))
        assertFalse(byRole.containsKey("doubles:happy"))
        assertTrue(byRole.getValue("placement:loamy").back.contains("LOAMY"))
        assertTrue(byRole.getValue("pairs:seconds:n").back.contains("G T K D"))
        assertTrue(notes.all { it.front.startsWith("<div") })
    }
}
