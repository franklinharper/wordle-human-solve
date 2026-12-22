package com.franklinharper.wordle

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// house-allow: literal-assertions — the log-line format is declared
// behaviour (Log.kt), and an exact-string assertion is the
// natural test of a declared format (shared AGENTS.md).
class LogTest {
    @Test
    fun timestampIsUtcIso8601AtSecondPrecision() {
        assertEquals("2026-12-21T04:05:00Z", logTimestamp(Instant.parse("2026-12-21T04:05:00.999Z")))
        assertEquals("2026-01-02T03:04:05Z", logTimestamp(Instant.parse("2026-01-02T03:04:05Z")))
    }

    @Test
    fun logStampsEveryLineOfAMultiLineMessageWithOneInstant() {
        val captured = ByteArrayOutputStream()
        val capture = PrintStream(captured, true)
        val originalErr = System.err
        System.setErr(capture)
        try {
            log("first line\nsecond line")
        } finally {
            System.setErr(originalErr)
        }
        capture.flush()
        val lines = captured.toString().trimEnd('\n').split('\n')
        assertEquals(2, lines.size)
        val stamp = Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z""")
        val stamps = lines.map { stamp.find(it)?.value }
        assertTrue(stamps.all { it != null }, "every line carries the declared timestamp: $lines")
        assertEquals(stamps[0], stamps[1], "one call, one instant: $lines")
        assertTrue(lines[0].endsWith(" first line"), "message text preserved: $lines")
        assertTrue(lines[1].endsWith(" second line"), "message text preserved: $lines")
    }

    @Test
    fun logStampsASingleLineMessage() {
        val captured = ByteArrayOutputStream()
        val capture = PrintStream(captured, true)
        val originalErr = System.err
        System.setErr(capture)
        try {
            log("only line")
        } finally {
            System.setErr(originalErr)
        }
        capture.flush()
        val line = captured.toString().trimEnd('\n')
        assertTrue(
            Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z only line$""").matches(line),
            "single line carries the declared timestamp: $line",
        )
    }
}
