package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.image.BufferedImage

class BoardReaderTest {
    private val green = Color(119, 170, 104)
    private val gold = Color(198, 181, 102)
    private val gray = Color(120, 124, 127)

    /** A synthetic 2-row board in the reference colors. */
    private fun syntheticBoard(): BufferedImage {
        val image =
            BufferedImage(
                530,
                230,
                BufferedImage.TYPE_INT_RGB,
            )
        val g = image.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, 530, 230)
        val rows =
            listOf(
                listOf(gold, gray, gray, gray, gray),
                listOf(gray, green, gray, gold, gold),
            )
        for ((r, row) in rows.withIndex()) {
            for ((c, color) in row.withIndex()) {
                g.color = color
                g.fillRect(10 + c * 100, 10 + r * 110, 90, 90)
            }
        }
        g.dispose()
        return image
    }

    @Test
    fun `classifies every tile of a synthetic board`() {
        val rows = readBoard(syntheticBoard())
        assertEquals(
            listOf(
                listOf(
                    Tile.YELLOW,
                    Tile.GRAY,
                    Tile.GRAY,
                    Tile.GRAY,
                    Tile.GRAY,
                ),
                listOf(
                    Tile.GRAY,
                    Tile.GREEN,
                    Tile.GRAY,
                    Tile.YELLOW,
                    Tile.YELLOW,
                ),
            ),
            rows,
        )
    }

    @Test
    fun `board fits keeps only jointly consistent words`() {
        val rows = readBoard(syntheticBoard())
        val guesses = listOf(Word("raise"), Word("court"))
        val candidates =
            listOf(
                "worth",
                "forth",
                "north",
                "motor",
                "court",
                "raise",
                "bliss",
            ).map { Word(it) }
        val fits = boardFits(guesses, rows, candidates)
        assertEquals(
            setOf("worth", "forth", "north", "motor"),
            fits.map { it.value }.toSet(),
        )
    }

    @Test
    fun `a contradictory board has no fits`() {
        val guesses = listOf(Word("raise"))
        val rows =
            listOf(
                listOf(
                    Tile.YELLOW,
                    Tile.GRAY,
                    Tile.GRAY,
                    Tile.GRAY,
                    Tile.GRAY,
                ),
            )
        val fits =
            boardFits(
                guesses,
                rows,
                listOf(Word("raise")),
            )
        assertTrue(fits.isEmpty())
    }
}
