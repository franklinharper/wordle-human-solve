package com.franklinharper.wordle

import com.franklinharper.wordle.fetch.META_FILE
import com.franklinharper.wordle.fetch.RefreshOutcome
import com.franklinharper.wordle.fetch.attemptRefresh
import com.github.ajalt.clikt.core.ProgramResult
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * The word-list freshness gate (port of analysis.py's
 * ensure_wordlists_fresh). Runs at most once per process. On
 * refresh failure the error is loud and the process exits
 * non-zero — analysis never runs silently on stale data.
 * WORDLE_STALE_OK=1 bypasses with a visible warning;
 * WORDLE_MAX_STALE_HOURS sets the threshold (default 24).
 */
object Freshness {
    // Default staleness threshold when WORDLE_MAX_STALE_HOURS is unset.
    private const val DEFAULT_MAX_STALE_HOURS = 24.0

    private var checked = false

    private fun staleOk(): Boolean = System.getenv("WORDLE_STALE_OK") == "1"

    private fun maxStaleHours(): Double {
        val override = System.getenv("WORDLE_MAX_STALE_HOURS")?.toDoubleOrNull()
        return override ?: DEFAULT_MAX_STALE_HOURS
    }

    /**
     * Whether the word lists need a refresh: no meta file, a meta
     * file older than the threshold, or an unreadable meta file
     * all count as stale. An unreadable meta file is logged with
     * its cause at each catch site.
     */
    private fun listsAreStale(repoRoot: Path): Boolean {
        val metaPath = repoRoot.resolve(META_FILE)
        if (!Files.exists(metaPath)) return true
        return try {
            val meta =
                Json.parseToJsonElement(Files.readString(metaPath)).jsonObject
            val fetched =
                OffsetDateTime.parse(meta.getValue("fetched_at").jsonPrimitive.content)
            val ageHours =
                Duration
                    .between(
                        fetched,
                        OffsetDateTime.now(fetched.offset),
                    ).seconds / 3600.0
            ageHours > maxStaleHours()
        } catch (e: IOException) {
            log(
                "wordlists.meta.json unreadable " +
                    "(${e::class.simpleName}: ${e.message}) -- " +
                    "treating the word lists as stale.",
            )
            true
        } catch (e: SerializationException) {
            log(
                "wordlists.meta.json unreadable " +
                    "(${e::class.simpleName}: ${e.message}) -- " +
                    "treating the word lists as stale.",
            )
            true
        } catch (e: DateTimeParseException) {
            log(
                "wordlists.meta.json unreadable " +
                    "(${e::class.simpleName}: ${e.message}) -- " +
                    "treating the word lists as stale.",
            )
            true
        } catch (e: NoSuchElementException) {
            log(
                "wordlists.meta.json unreadable " +
                    "(${e::class.simpleName}: ${e.message}) -- " +
                    "treating the word lists as stale.",
            )
            true
        }
    }

    private fun loudFail(
        label: String,
        detail: String?,
        hint: String,
    ): Nothing {
        log("ERROR: Wordle word-list refresh failed ($label): $detail")
        log("  The local word lists may be stale; refusing to run analysis on them.")
        log("  Hint: $hint")
        throw ProgramResult(1)
    }

    suspend fun ensureFresh(repoRoot: Path) {
        if (checked) return
        checked = true

        when {
            !listsAreStale(repoRoot) -> Unit

            staleOk() -> {
                log(
                    "WARNING: WORDLE_STALE_OK=1 -- skipping word-list refresh; " +
                        "analysis is running on possibly-stale data.",
                )
            }

            else -> {
                // The refresh hits the network and can take ~20s (NYT page +
                // JS bundles + daily-solution endpoint). Say so on stderr --
                // otherwise a simple patterns query looks hung while it works.
                log(
                    "word lists are stale (>%.0fh old) -- ".format(Locale.US, maxStaleHours()) +
                        "refreshing from NYT (takes ~20s)...",
                )
                val summary =
                    when (val outcome = attemptRefresh(repoRoot)) {
                        is RefreshOutcome.Ok -> {
                            outcome.summary
                        }

                        is RefreshOutcome.Failed -> {
                            loudFail(outcome.label, outcome.detail, outcome.hint)
                        }
                    }
                if (summary.changed) {
                    log("word lists updated -- consider committing.")
                } else {
                    log("word lists refreshed -- no changes.")
                }
            }
        }
    }
}
