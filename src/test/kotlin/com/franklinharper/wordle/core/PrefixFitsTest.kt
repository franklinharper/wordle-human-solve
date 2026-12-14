package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Game #2003 (Frank, 2026-12-13): the fits at each
 * prefix are computed from that prefix's rows only.
 * A later row must never leak into an earlier prefix's
 * fits — the leak this pins is the #2003 analysis
 * error, where the fits of RAISE alone (A@3-heavy) were
 * quoted as the shape distribution of the board RENAL
 * created (11 of its 13 fits CVCVC).
 */
class PrefixFitsTest {
    private val guesses =
        listOf("raise", "renal", "retag", "recap")
            .map { Word(it) }
    private val rows =
        listOf("21001", "22020", "22020", "22022")
            .map { pattern ->
                pattern.map {
                    Tile.fromDigit(it.digitToInt())
                }
            }
    private val candidates =
        listOf(
            "rebab", "rebar", "recap", "reeaf", "regar",
            "rehab", "remap", "repat", "repay", "retag",
            "retam", "retax", "rewax", "reach", "rearm",
            "regal", "smoky",
        ).map { Word(it) }

    private fun fitsAt(upTo: Int): List<String> = boardFits(
        guesses.take(upTo),
        rows.take(upTo),
        candidates,
    ).map { it.value }

    @Test
    fun `before any guess every candidate fits`() {
        assertEquals(candidates.map { it.value }, fitsAt(0))
    }

    @Test
    fun `after RAISE the words later rows eliminate still fit`() {
        assertEquals(
            listOf(
                "rebab", "rebar", "recap", "reeaf", "regar",
                "rehab", "remap", "repat", "repay", "retag",
                "retam", "retax", "rewax", "reach", "rearm",
                "regal",
            ),
            fitsAt(1),
        )
    }

    @Test
    fun `after RENAL thirteen fits remain`() {
        assertEquals(
            listOf(
                "rebab", "rebar", "recap", "reeaf", "regar",
                "rehab", "remap", "repat", "repay", "retag",
                "retam", "retax", "rewax",
            ),
            fitsAt(2),
        )
    }

    @Test
    fun `after RETAG eight fits remain`() {
        assertEquals(
            listOf(
                "rebab",
                "rebar",
                "recap",
                "reeaf",
                "rehab",
                "remap",
                "repay",
                "rewax",
            ),
            fitsAt(3),
        )
    }

    @Test
    fun `after RECAP only REMAP fits`() {
        assertEquals(listOf("remap"), fitsAt(4))
    }

    @Test
    fun `the shape census after RENAL is CVCVC-heavy`() {
        val fits =
            boardFits(
                guesses.take(2),
                rows.take(2),
                candidates,
            )
        assertEquals(
            listOf(
                "CVCVC" to 11,
                "CVCVY" to 1,
                "CVVVC" to 1,
            ),
            shapeCensus(fits),
        )
    }
}
