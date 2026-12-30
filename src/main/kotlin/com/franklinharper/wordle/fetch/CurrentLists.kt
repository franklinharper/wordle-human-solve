package com.franklinharper.wordle.fetch

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path

internal data class CurrentLists(
    val guesses: Set<String>,
    val answers: Set<String>,
    val observed: Map<String, String>,
)

/** Load the current canonical files; missing files -> empty. */
internal fun loadCurrent(repoRoot: Path): CurrentLists {
    val guessesPath = repoRoot.resolve(GUESSES_FILE)
    val answersPath = repoRoot.resolve(ANSWERS_FILE)
    val observedPath = repoRoot.resolve(OBSERVED_FILE)
    val guesses =
        if (Files.exists(guessesPath)) {
            Json
                .parseToJsonElement(Files.readString(guessesPath))
                .jsonArray
                .map { it.jsonPrimitive.content }
                .toSet()
        } else {
            emptySet()
        }
    val answers =
        if (Files.exists(answersPath)) {
            Files
                .readAllLines(answersPath)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        } else {
            emptySet()
        }
    val observed =
        if (Files.exists(observedPath)) {
            Json
                .parseToJsonElement(Files.readString(observedPath))
                .jsonObject
                .mapValues { it.value.jsonPrimitive.content }
        } else {
            emptyMap()
        }
    return CurrentLists(guesses, answers, observed)
}
