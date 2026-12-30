package com.franklinharper.wordle.fetch

import com.franklinharper.wordle.core.WORD_LENGTH
import com.franklinharper.wordle.log
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import java.io.IOException
import java.nio.file.Path

// Smallest extracted word array worth treating as a word-list
// candidate (wordArrayRegex carries the same bound in its pattern).
private const val MIN_WORD_ARRAY_SIZE = 20

// Sanity floor for the guess list.
private const val MIN_GUESSES = 10_000

private val scriptSrcRegex =
    Regex("""<script[^>]*\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

private val wordArrayRegex =
    Regex("""\[("(?:[a-z]{5})",?\s*){20,}]""")
private val quotedWordRegex = Regex(""""([a-z]{5})"""")

/**
 * Search JS text for arrays of 5-letter lowercase words. Returns
 * unique word-list candidates, largest first.
 */
fun findWordArrays(jsText: String): List<List<String>> {
    val candidates = mutableListOf<List<String>>()
    for (match in wordArrayRegex.findAll(jsText)) {
        val words =
            quotedWordRegex
                .findAll(match.value)
                .map { it.groupValues[1] }
                .toList()
        if (words.size >= MIN_WORD_ARRAY_SIZE) {
            candidates.add(words.distinct())
        }
    }
    val seen = HashSet<Set<String>>()
    val uniqueLists = candidates.filter { seen.add(it.toSet()) }
    return uniqueLists.sortedByDescending { it.size }
}

/** The script URLs on the NYT Wordle page, made absolute. */
private suspend fun fetchScriptUrls(client: HttpClient): List<String> {
    val pageResp = fetchOrThrow(client, wordleUrl, wordleUrl)
    if (pageResp.status.value != HTTP_OK) {
        throw NetworkError("NYT Wordle page returned HTTP ${pageResp.status.value}")
    }
    val html = pageResp.bodyAsText()
    val base = "https://www.nytimes.com"
    val scriptUrls =
        scriptSrcRegex
            .findAll(html)
            .map { it.groupValues[1] }
            .filter { it.isNotEmpty() }
            .map { src ->
                if (src.startsWith("http://") || src.startsWith("https://") ||
                    src.startsWith("file://")
                ) {
                    src
                } else {
                    base + src
                }
            }.toList()
    if (scriptUrls.isEmpty()) {
        throw BundleFormatError(
            "no <script src=...> tags found on the NYT Wordle page; " +
                "the page structure may have changed",
        )
    }
    return scriptUrls
}

/**
 * The word-array candidates collected from every script on the
 * page. A script whose body cannot be read is an expected I/O
 * failure: it is logged with its cause and skipped. Anything
 * else — a non-200 status, cancellation, a format surprise —
 * fails the whole refresh loudly rather than silently degrading
 * to a partial candidate set. (CancellationException is not an
 * IOException, so it is never caught by the skip path.)
 */
private suspend fun collectCandidates(
    client: HttpClient,
    scriptUrls: List<String>,
): List<List<String>> {
    val candidates = mutableListOf<List<String>>()
    for (url in scriptUrls) {
        val resp = fetchOrThrow(client, url, url)
        if (resp.status.value != HTTP_OK) {
            throw NetworkError("script returned HTTP ${resp.status.value}")
        }
        val arrays =
            try {
                findWordArrays(resp.bodyAsText())
            } catch (e: IOException) {
                log(
                    "  (skipping script $url, read failed: " +
                        "${e::class.simpleName}: ${e.message})",
                )
                continue
            }
        candidates.addAll(arrays)
    }
    if (candidates.isEmpty()) {
        throw BundleFormatError(
            "could not identify the valid-guess word array in the " +
                "NYT bundle; the bundle format may have changed",
        )
    }
    return candidates
}

/** Re-download the valid-guess list from the NYT JS bundle. */
suspend fun refreshGuesses(repoRoot: Path): GuessesSummary {
    val client = newClient()
    try {
        val scriptUrls = fetchScriptUrls(client)
        val candidates = collectCandidates(client, scriptUrls)
        // collectCandidates throws on an empty candidate set, so a
        // largest candidate exists here.
        val guesses =
            requireNotNull(candidates.maxByOrNull { it.size }) {
                "no word-list candidates survived collection"
            }
        val okWords =
            guesses.all {
                it.length == WORD_LENGTH && it.all { c -> c.isLetter() } && it == it.lowercase()
            }
        if (!okWords) {
            throw ValidationError("guess list contains malformed words")
        }
        if (guesses.size < MIN_GUESSES) {
            throw ValidationError(
                "guess list has ${guesses.size} words, below sanity " +
                    "floor $MIN_GUESSES",
            )
        }
        val old = loadCurrent(repoRoot).guesses
        val added = (guesses.toSet() - old).sorted()
        val removed = (old - guesses.toSet()).sorted()
        val changed = added.isNotEmpty() || removed.isNotEmpty()
        if (changed) {
            val array =
                kotlinx.serialization.json.JsonArray(
                    guesses.sorted().map {
                        kotlinx.serialization.json.JsonPrimitive(it)
                    },
                )
            atomicWriteJson(repoRoot.resolve(GUESSES_FILE), array)
        }
        return GuessesSummary(added, removed, changed, guesses.size)
    } finally {
        client.close()
    }
}
