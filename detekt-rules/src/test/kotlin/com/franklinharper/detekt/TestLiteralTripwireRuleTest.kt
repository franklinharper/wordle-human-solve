package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.test.TestConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class TestLiteralTripwireRuleTest {

    private val rule = TestLiteralTripwireRule(TestConfig("active" to true))

    @Test
    fun `string literal in assertEquals is flagged`() {
        val code = """
            fun t() { assertEquals("hello", greeting()) }
        """.trimIndent()
        assertEquals(1, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `float literal in assertEquals is flagged`() {
        val code = """
            fun t() { assertEquals(1.5, reading()) }
        """.trimIndent()
        assertEquals(1, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `string equality inside assertTrue is flagged`() {
        val code = """
            fun t() { assertTrue(label() == "Outdoor") }
        """.trimIndent()
        assertEquals(1, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `int literal is not flagged`() {
        val code = """
            fun t() { assertEquals(42, count()) }
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `variable expectation is not flagged`() {
        val code = """
            fun t(expected: String) { assertEquals(expected, greeting()) }
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `interpolated string is not flagged`() {
        val code = """
            fun t(n: Int) { assertEquals("count=${'$'}n", label()) }
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `marker comment exempts the file`() {
        val code = """
            // house-allow: literal-assertions (the CSV line format is a data format)
            fun t() { assertEquals("a,b,c", csv()) }
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, TEST_PATH).size)
    }

    @Test
    fun `production sources are out of scope`() {
        val code = """
            fun t() { assertEquals("hello", greeting()) }
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, MAIN_PATH).size)
    }
}
