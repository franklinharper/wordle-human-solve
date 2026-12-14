package com.franklinharper.wordle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// house-allow: literal-assertions (a word's shape string is a
// data format — the shape alphabet itself — asserted exactly)
class ShapeCommandTest {
    @Test
    fun `VISTA is CVCCV`() {
        assertEquals(listOf("VISTA CVCCV"), shapeLines(listOf("VISTA")))
    }

    @Test
    fun `input is normalised and order is kept`() {
        assertEquals(
            listOf("VISAS CVCVC", "RALLY CVCCY", "RENAL CVCVC"),
            shapeLines(listOf("visas", "RALLY", "renal")),
        )
    }
}
