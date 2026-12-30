package com.franklinharper.wordle.fetch

import com.franklinharper.wordle.core.WORD_LENGTH
import com.franklinharper.wordle.log
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.nio.file.Path
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Fetch the Wordle word lists from the NYT (port of
 * fetch_wordle_words.py).
 *
 * The two lists come from two different NYT sources:
 *   valid guesses — extracted from the NYT Wordle JavaScript bundle;
 *   valid answers — collected forward from the NYT daily solution
 *   endpoint, one newly observed solution at a time.
 *
 * Update policy: fetched data is validated before anything is
 * written. The canonical files are only replaced when every check
 * passes; any failure keeps the old files byte-identical and throws.
 *
 * Environment overrides (mainly for testing): WORDLE_URL,
 * WORDLE_SOLUTION_URL (with {date}), WORDLE_BACKFILL_START.
 */

internal val wordleUrl: String =
    System.getenv("WORDLE_URL")
        ?: "https://www.nytimes.com/games/wordle/index.html"
private val solutionUrlTemplate: String =
    System.getenv("WORDLE_SOLUTION_URL")
        ?: "https://www.nytimes.com/svc/wordle/v2/{date}.json"
private val backfillStart: String =
    System.getenv("WORDLE_BACKFILL_START") ?: "2026-02-17"

private const val REQUEST_TIMEOUT_MS = 20_000L

// Seconds between daily-solution requests, as a polite rate limit.
private const val POLITE_DELAY_MS = 200L
private val LA_TZ: ZoneId = ZoneId.of("America/Los_Angeles")

// HTTP status codes the fetch checks against.
internal const val HTTP_OK = 200
private const val HTTP_NOT_FOUND = 404

private const val USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

const val GUESSES_FILE = "wordle_valid_guesses.json"
const val ANSWERS_FILE = "answers.txt"
const val OBSERVED_FILE = "answers_observed.json"
const val META_FILE = "wordlists.meta.json"

/** A refresh failure, with a one-line remediation hint. */
sealed class WordleRefreshError(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    open fun label(): String = "refresh failure"

    open val hint: String =
        "set WORDLE_STALE_OK=1 to proceed on stale data anyway."
}

class NetworkError(
    message: String,
    cause: Throwable? = null,
) : WordleRefreshError(message, cause) {
    override fun label(): String = "network failure"

    override val hint: String =
        "check the network/proxy, then retry; " +
            "or set WORDLE_STALE_OK=1 to proceed on stale data anyway."
}

class BundleFormatError(
    message: String,
) : WordleRefreshError(message) {
    override fun label(): String = "NYT bundle format change"

    override val hint: String =
        "the NYT changed their bundle format -- the guess-list " +
            "extractor in the fetch package needs updating; " +
            "or set WORDLE_STALE_OK=1 to proceed on stale data anyway."
}

class ValidationError(
    message: String,
) : WordleRefreshError(message) {
    override fun label(): String = "validation failure"

    override val hint: String =
        "fetched data failed sanity checks -- refusing to use it; " +
            "inspect the fetched data manually, " +
            "or set WORDLE_STALE_OK=1 to proceed on stale data anyway."
}

data class GuessesSummary(
    val added: List<String>,
    val removed: List<String>,
    val changed: Boolean,
    val count: Int,
)

data class AnswersSummary(
    val added: List<Pair<String, String>>,
    val checked: Int,
    val changed: Boolean,
    val count: Int,
)

data class RefreshSummary(
    val guesses: GuessesSummary,
    val answers: AnswersSummary,
    val changed: Boolean,
)

internal fun newClient(): HttpClient = HttpClient(CIO) {
    install(HttpTimeout) {
        requestTimeoutMillis = REQUEST_TIMEOUT_MS
        connectTimeoutMillis = REQUEST_TIMEOUT_MS
        socketTimeoutMillis = REQUEST_TIMEOUT_MS
    }
}

/**
 * GET [url] for [what]. Transport problems are logged with
 * their type and message, then wrapped in [NetworkError];
 * anything unexpected propagates. The one fetch wrapper —
 * every GET in this package goes through it, so the log format
 * cannot drift between call sites (review F1, 2026-11-15).
 */
internal suspend fun fetchOrThrow(
    client: HttpClient,
    url: String,
    what: String,
): HttpResponse = try {
    client.get(url) { header("User-Agent", USER_AGENT) }
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    log(
        "  (fetch of $what failed: " +
            "${e::class.simpleName}: ${e.message})",
    )
    throw NetworkError("could not fetch $what: ${e.message}", e)
}

private data class Solution(
    val word: String?,
    val daysSinceLaunch: Int?,
)

/** One day's solution, or null when not published yet (HTTP 404). */
private suspend fun fetchSolution(
    client: HttpClient,
    dateIso: String,
): Solution? {
    val url = solutionUrlTemplate.replace("{date}", dateIso)
    val resp = fetchOrThrow(client, url, "solution for $dateIso")
    if (resp.status.value == HTTP_NOT_FOUND) return null
    if (resp.status.value != HTTP_OK) {
        throw NetworkError("solution endpoint returned HTTP ${resp.status.value} for $dateIso")
    }
    val data = Json.parseToJsonElement(resp.bodyAsText()).jsonObject
    return Solution(
        data["solution"]?.jsonPrimitive?.content,
        data["days_since_launch"]?.jsonPrimitive?.content?.toIntOrNull(),
    )
}

/**
 * Forward-collect daily solutions from the NYT solution endpoint,
 * walking every date from (last recorded date + 1) through today
 * (America/Los_Angeles), so missed days self-heal.
 */
suspend fun refreshAnswers(repoRoot: Path): AnswersSummary {
    val current = loadCurrent(repoRoot)
    val answers = current.answers.toMutableSet()
    val observed = current.observed.toMutableMap()

    val start: LocalDate =
        if (observed.isNotEmpty()) {
            // The map was just checked non-empty, so a latest
            // observation date exists.
            LocalDate.parse(
                requireNotNull(observed.values.maxOrNull()) {
                    "observed solutions checked non-empty"
                },
            ).plusDays(1)
        } else {
            LocalDate.parse(backfillStart)
        }
    val today = LocalDate.now(LA_TZ)

    val added = mutableListOf<Pair<String, String>>()
    var checked = 0
    var expectedN: Int? = null
    val client = newClient()
    try {
        var date = start
        while (!date.isAfter(today)) {
            val dateIso = date.toString()
            val solution = fetchSolution(client, dateIso)
            if (solution == null) {
                log("  (no solution published yet for $dateIso; skipping)")
                date = date.plusDays(1)
                continue
            }
            checked++
            val word = validSolutionWord(dateIso, solution)
            val n = solution.daysSinceLaunch
            if (expectedN != null && n != expectedN) {
                throw ValidationError(
                    "days_since_launch discontinuity at $dateIso: " +
                        "got $n, expected $expectedN",
                )
            }
            expectedN = n?.plus(1)
            if (word !in answers) {
                answers.add(word)
                observed[word] = dateIso
                added.add(word to dateIso)
            }
            delay(POLITE_DELAY_MS)
            date = date.plusDays(1)
        }
    } finally {
        client.close()
    }

    val changed = added.isNotEmpty()
    if (changed) {
        writeRefreshedAnswers(repoRoot, answers, observed)
    }
    return AnswersSummary(added, checked, changed, answers.size)
}

/**
 * The day's solution word, validated: present, exactly
 * [WORD_LENGTH] letters, all letters, all lowercase — anything
 * else is a [ValidationError] naming the day and the raw value.
 */
private fun validSolutionWord(
    dateIso: String,
    solution: Solution,
): String {
    val word = solution.word
    if (word == null) {
        throw ValidationError("solution for $dateIso is malformed: $word")
    }
    val malformed =
        word.length != WORD_LENGTH ||
            !word.all { it.isLetter() } ||
            word != word.lowercase()
    if (malformed) {
        throw ValidationError("solution for $dateIso is malformed: $word")
    }
    return word
}

/** Persist the grown answer list and the observation map. */
private fun writeRefreshedAnswers(
    repoRoot: Path,
    answers: Set<String>,
    observed: Map<String, String>,
) {
    atomicWrite(
        repoRoot.resolve(ANSWERS_FILE),
        answers.sorted().joinToString("") { "$it\n" },
    )
    val obj =
        JsonObject(
            observed.toSortedMap().mapValues {
                kotlinx.serialization.json.JsonPrimitive(it.value)
            },
        )
    atomicWriteJson(repoRoot.resolve(OBSERVED_FILE), obj)
}

fun writeMeta(repoRoot: Path) {
    val fetchedAt =
        OffsetDateTime
            .now(ZoneOffset.UTC)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    val meta =
        JsonObject(
            mapOf(
                "fetched_at" to kotlinx.serialization.json.JsonPrimitive(fetchedAt),
                "sources" to
                    JsonObject(
                        mapOf(
                            "guesses" to kotlinx.serialization.json.JsonPrimitive(wordleUrl),
                            "answers" to
                                kotlinx.serialization.json.JsonPrimitive(solutionUrlTemplate),
                        ),
                    ),
            ),
        )
    atomicWriteJson(repoRoot.resolve(META_FILE), meta)
}

/** Run both refresh paths; write the meta file on success. */
suspend fun refreshAll(repoRoot: Path): RefreshSummary {
    val guesses = refreshGuesses(repoRoot)
    val answers = refreshAnswers(repoRoot)
    writeMeta(repoRoot)
    return RefreshSummary(guesses, answers, guesses.changed || answers.changed)
}

/** A refresh attempt's outcome, classified for loud reporting. */
sealed interface RefreshOutcome {
    data class Ok(
        val summary: RefreshSummary,
    ) : RefreshOutcome

    data class Failed(
        val label: String,
        val detail: String?,
        val hint: String,
    ) : RefreshOutcome
}

/**
 * Run the refresh and classify any failure for the caller to
 * report: a [WordleRefreshError] keeps its label and hint,
 * anything else is an unexpected error. Either way the
 * exception's type and message are logged to stderr here,
 * before the caller fails. Cancellation is never classified —
 * it propagates.
 */
suspend fun attemptRefresh(repoRoot: Path): RefreshOutcome = try {
    RefreshOutcome.Ok(refreshAll(repoRoot))
} catch (e: CancellationException) {
    throw e
} catch (e: WordleRefreshError) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    RefreshOutcome.Failed(e.label(), e.message, e.hint)
} catch (e: IOException) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    unexpectedOutcome(e)
} catch (e: SerializationException) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    unexpectedOutcome(e)
} catch (e: IllegalStateException) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    unexpectedOutcome(e)
} catch (e: IllegalArgumentException) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    unexpectedOutcome(e)
} catch (e: DateTimeParseException) {
    log("refresh failed: ${e::class.simpleName}: ${e.message}")
    unexpectedOutcome(e)
}

/**
 * Classify a failure from outside the refresh error taxonomy —
 * the concrete ways the fetch/parse/write path can break (I/O,
 * JSON decoding, malformed JSON shapes, bad arguments, bad
 * dates) — as an unexpected error; the catch sites log its type
 * and message before delegating here.
 */
private fun unexpectedOutcome(e: Exception): RefreshOutcome.Failed = RefreshOutcome.Failed(
    "unexpected error",
    "${e::class.simpleName}: ${e.message}",
    "set WORDLE_STALE_OK=1 to proceed on stale data anyway.",
)
