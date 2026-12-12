package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.test.TestConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class CatchLogsOrRethrowsRuleTest {

    private val config = TestConfig(
        "active" to true,
        "loggingCallPatterns" to listOf(".*[Ll]og.*", ".*reportError.*"),
    )

    private val silentCatch = """
        import java.io.IOException
        fun f(): String? {
            return try { work() } catch (e: IOException) { null }
        }
    """.trimIndent()

    @Test
    fun `silent catch in production is flagged`() {
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(silentCatch, MAIN_PATH)
        assertEquals(1, findings.size)
    }

    @Test
    fun `silent catch in tests is exempt`() {
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(silentCatch, TEST_PATH)
        assertEquals(0, findings.size)
    }

    @Test
    fun `catch that logs passes`() {
        val code = """
            import java.io.IOException
            fun f() {
                try { work() } catch (e: IOException) { DiagLog.add("failed") }
            }
        """.trimIndent()
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(code, MAIN_PATH)
        assertEquals(0, findings.size)
    }

    @Test
    fun `catch that calls a configured reporting entry point passes`() {
        val code = """
            import java.io.IOException
            fun f() {
                try { work() } catch (e: IOException) { reportError(e) }
            }
        """.trimIndent()
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(code, MAIN_PATH)
        assertEquals(0, findings.size)
    }

    @Test
    fun `println and printStackTrace do not count as logging`() {
        val code = """
            import java.io.IOException
            fun f() {
                try { work() } catch (e: IOException) { println("failed"); e.printStackTrace() }
            }
        """.trimIndent()
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(code, MAIN_PATH)
        assertEquals(1, findings.size)
    }

    @Test
    fun `catch that rethrows passes`() {
        val code = """
            import java.io.IOException
            fun f() {
                try { work() } catch (e: IOException) { throw e }
            }
        """.trimIndent()
        val findings = CatchLogsOrRethrowsRule(config).lintAtPath(code, MAIN_PATH)
        assertEquals(0, findings.size)
    }
}
