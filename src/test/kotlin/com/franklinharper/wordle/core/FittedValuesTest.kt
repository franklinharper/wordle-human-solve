package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * The fitted cell prices: the table's construction
 * (interpolation between measured anchors, extension
 * beyond them, never decreasing) and its loading.
 */
// house-allow: literal-assertions (the anchors are the
// test's inputs and the table's values at them are
// computed constants, asserted exactly)
class FittedValuesTest {
    @Test
    fun `the table hits its anchors and never decreases`() {
        val table =
            buildFittedTable(
                mapOf(1 to 1.0, 2 to 1.5, 4 to 1.75),
                maxSize = 8,
            )
        assertEquals(1.0, table[1])
        assertEquals(1.5, table[2])
        assertEquals(1.75, table[4])
        // Between anchors the price lies between them.
        assertTrue(table.getValue(3) in 1.5..1.75)
        // Beyond the last anchor the price keeps
        // growing with the last segment's slope.
        assertTrue(table.getValue(8) > 1.75)
        assertTrue((1..7).all { table.getValue(it) <= table.getValue(it + 1) })
    }

    @Test
    fun `pool adjacent violators pools a violating pair into its weighted mean`() {
        // 3.0 (one set) then 2.0 (three sets): the pair
        // pools to (3 + 6) / 4 = 2.25 at both sizes, and
        // the monotone tail after them is untouched.
        val smoothed =
            poolAdjacentViolators(
                listOf(2.0, 3.0, 2.0, 2.5),
                listOf(1.0, 1.0, 3.0, 1.0),
            )
        assertEquals(listOf(2.0, 2.25, 2.25, 2.5), smoothed)
    }

    @Test
    fun `a size the table does not cover fails loudly`() {
        val fitted = FittedValues(mapOf(1 to 1.0, 2 to 1.5))
        assertEquals(1.5, fitted.value(2))
        assertThrows(IllegalStateException::class.java) { fitted.value(3) }
        assertThrows(IllegalArgumentException::class.java) { fitted.value(0) }
    }

    @Test
    fun `the table loads from the repo file, comments and all`(
        @TempDir dir: Path,
    ) {
        Files.write(
            dir.resolve(FITTED_VALUES_FILE),
            listOf("# a comment", "1\t1.0000", "2\t1.5000"),
        )
        val fitted = FittedValues.load(dir)
        assertEquals(1.0, fitted.value(1))
        assertEquals(1.5, fitted.value(2))
    }

    @Test
    fun `a missing table file fails loudly`(
        @TempDir dir: Path,
    ) {
        assertThrows(IllegalArgumentException::class.java) {
            FittedValues.load(dir)
        }
    }
}
