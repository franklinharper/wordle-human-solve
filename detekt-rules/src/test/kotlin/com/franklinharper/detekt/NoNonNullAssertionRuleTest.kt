package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.test.TestConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class NoNonNullAssertionRuleTest {

    private val rule = NoNonNullAssertionRule(TestConfig("active" to true))

    @Test
    fun `bang in production is flagged`() {
        val code = """
            fun f(x: String?): String = x!!
        """.trimIndent()
        assertEquals(1, rule.lintAtPath(code, MAIN_PATH).size)
    }

    @Test
    fun `no bang passes`() {
        val code = """
            fun f(x: String?): String = x ?: "fallback"
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, MAIN_PATH).size)
    }

    @Test
    fun `bang in tests is exempt`() {
        val code = """
            fun f(x: String?): String = x!!
        """.trimIndent()
        assertEquals(0, rule.lintAtPath(code, TEST_PATH).size)
    }
}
