package com.franklinharper.wordle.core

/**
 * Word shapes in the shape alphabet settled in the
 * shape-redesign grill (Q2, Frank, 2026-12-07): a vowel
 * (A E I O U) is V; a Y in the last slot is its own
 * class, Y; a Y anywhere else counts as a consonant;
 * every other letter is C. So RENAL is CVCVC, RALLY is
 * CVCCY, and READY is CVVCY.
 */
fun shapeOf(word: Word): String {
    val value = word.value
    return buildString {
        for ((i, ch) in value.withIndex()) {
            append(
                when {
                    ch in "aeiou" -> 'V'
                    ch == 'y' && i == value.lastIndex -> 'Y'
                    else -> 'C'
                },
            )
        }
    }
}

/**
 * The shape census of [words]: each shape with its
 * count, most common first, ties broken by shape so
 * the order is deterministic.
 */
fun shapeCensus(words: List<Word>): List<Pair<String, Int>> = words
    .groupingBy { shapeOf(it) }
    .eachCount()
    .entries
    .sortedWith(
        compareByDescending<Map.Entry<String, Int>> { it.value }
            .thenBy { it.key },
    )
    .map { it.key to it.value }
