package com.franklinharper.wordle

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// The house logging entry point: production code logs only through
// this function — catches above all — and never via println or
// printStackTrace, which do not count as logging (see the house
// CatchLogsOrRethrows rule in config/detekt/detekt.yml). Direct
// System.err writes and printStackTrace are banned in production
// sources by the house NoSystemErr rule.
//
// Every log line carries its own timestamp, in the declared format
// (a log format is behaviour, per the shared AGENTS.md): a UTC
// ISO-8601 instant at second precision, a space, then the message.
// Every line of a multi-line message is stamped, all lines of one
// call share the one instant captured at entry, and the whole block
// is emitted in a single write, so one call's lines cannot be split
// by another caller's lines (see AGENTS.md "Logging").
//
// The implementation behind log() is project-specific, by design:
// this template's writes to stderr, which is the journal under
// systemd. A project adopting the template replaces this file's
// body with its platform's logging path (on Android, the app's real
// logger) and changes nothing else — the call shape, and so the
// logging standard reviewers and detekt check, is the same in
// every project.
fun log(message: String) {
    val stamp = logTimestamp(Instant.now())
    val block = message.split('\n').joinToString(separator = "\n") { "$stamp $it" }
    System.err.print("$block\n")
}

// The declared format as a pure function of the instant, so the
// format is testable deterministically (LogTest); log() itself
// always stamps the current instant.
fun logTimestamp(instant: Instant): String = LOG_TIMESTAMP_FORMAT.format(instant)

// yyyy-MM-dd'T'HH:mm:ss'Z' in UTC: second precision, the fractional
// part truncated, the Z suffix a literal because the zone is
// always UTC.
private val LOG_TIMESTAMP_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)
