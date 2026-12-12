package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class CancellationRethrowRuleTest {

    private val rule = CancellationRethrowRule(TestConfig("active" to true))

    @Test
    fun `broad catch that only recovers is flagged`() {
        val findings = rule.lint(
            """
            fun f() {
                try { work() } catch (e: Exception) { recover() }
            }
            """.trimIndent(),
        )
        assertEquals(1, findings.size)
    }

    @Test
    fun `cancellation catch that only recovers is flagged`() {
        val findings = rule.lint(
            """
            import kotlin.coroutines.cancellation.CancellationException
            fun f() {
                try { work() } catch (e: CancellationException) { recover() }
            }
            """.trimIndent(),
        )
        assertEquals(1, findings.size)
    }

    @Test
    fun `throwing a different exception does not satisfy the rule`() {
        val findings = rule.lint(
            """
            fun f() {
                try { work() } catch (e: Throwable) { throw RuntimeException(e) }
            }
            """.trimIndent(),
        )
        assertEquals(1, findings.size)
    }

    @Test
    fun `guarded rethrow passes`() {
        val findings = rule.lint(
            """
            import kotlin.coroutines.cancellation.CancellationException
            fun f() {
                try { work() } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    recover()
                }
            }
            """.trimIndent(),
        )
        assertEquals(0, findings.size)
    }

    @Test
    fun `plain rethrow passes`() {
        val findings = rule.lint(
            """
            fun f() {
                try { work() } catch (e: Exception) { println(e); throw e }
            }
            """.trimIndent(),
        )
        assertEquals(0, findings.size)
    }

    @Test
    fun `narrow catch is out of scope`() {
        val findings = rule.lint(
            """
            import java.io.IOException
            fun f() {
                try { work() } catch (e: IOException) { recover() }
            }
            """.trimIndent(),
        )
        assertEquals(0, findings.size)
    }
}
