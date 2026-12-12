package com.franklinharper.wordle.core

import java.awt.image.BufferedImage
import kotlin.math.sqrt

/**
 * Reads a Wordle board screenshot by pixel sampling — the
 * board of record for game analysis (Frank, 2026-11-30,
 * after a tile color was misread from the rendered image
 * and a wrong game was logged). The tile grid is detected
 * from the image's own white gap lines, each tile is
 * classified by sampling its corners (never the letter)
 * against the three known tile colors, and anything that
 * cannot be classified confidently is an error, not a
 * guess. Letters are NOT read — the caller supplies the
 * guesses; colors are what get misread, so colors are
 * what this verifies.
 */

private data class Rgb(
    val r: Double,
    val g: Double,
    val b: Double,
) {
    fun distanceTo(other: Rgb): Double {
        val dr = r - other.r
        val dg = g - other.g
        val db = b - other.b
        return sqrt(dr * dr + dg * dg + db * db)
    }
}

private val tileColors: List<Pair<Tile, Rgb>> =
    listOf(
        Tile.GREEN to Rgb(119.0, 170.0, 104.0),
        Tile.YELLOW to Rgb(198.0, 181.0, 102.0),
        Tile.GRAY to Rgb(120.0, 124.0, 127.0),
    )

/** Beyond this distance from every known tile color, a
 *  sample is reported as unreadable rather than forced. */
private const val MAX_COLOR_DISTANCE = 55.0

/** Maximal runs of indices whose white fraction is at or
 *  below [gapThreshold] — the tile bands between the
 *  board's white gap lines. */
private fun bands(
    whiteFraction: DoubleArray,
    gapThreshold: Double,
): List<IntRange> {
    val out = mutableListOf<IntRange>()
    var start: Int? = null
    for (i in whiteFraction.indices) {
        if (whiteFraction[i] <= gapThreshold && start == null) {
            start = i
        }
        if (whiteFraction[i] > gapThreshold && start != null) {
            out.add(start..(i - 1))
            start = null
        }
    }
    if (start != null) out.add(start..whiteFraction.lastIndex)
    return out
}

fun readBoard(image: BufferedImage): List<List<Tile>> {
    val width = image.width
    val height = image.height
    val brightness =
        Array(height) { y ->
            DoubleArray(width) { x ->
                val px = image.getRGB(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                (r + g + b) / 3.0
            }
        }

    // 240.0: a pixel counts as gap-white above this average
    // brightness — tile faces, the gray ones included, stay
    // well below it; the gaps between tiles sit above it.
    fun whiteFractionColumn(x: Int): Double = brightness.count { it[x] > 240.0 }.toDouble() / height

    fun whiteFractionRow(y: Int): Double = brightness[y].count { it > 240.0 }.toDouble() / width

    // 0.9 (both bands calls): a line counts as a gap line
    // when at least 90% of it is white — tolerates stray
    // dark pixels (letters, compression noise) in a gap.
    val colBands =
        bands(
            DoubleArray(width) { whiteFractionColumn(it) },
            0.9,
        ).sortedByDescending { it.last - it.first }
            .take(5)
            .sortedBy { it.first }
    if (colBands.size != 5) {
        error(
            "board reader: found ${colBands.size} tile " +
                "columns, expected 5",
        )
    }
    val rowBandsAll =
        bands(
            DoubleArray(height) { whiteFractionRow(it) },
            0.9,
        )
    if (rowBandsAll.isEmpty()) {
        error("board reader: found no tile rows")
    }
    val tallest = rowBandsAll.maxOf { it.last - it.first }
    // 0.4: bands shorter than 40% of the tallest are
    // slivers (image edges, the keyboard boundary), not
    // tile rows. The tallest band always passes, so the
    // filtered list cannot be empty (review F3, 2026-12-01:
    // the second emptiness guard that stood here was
    // unreachable and is deleted).
    val rowBands =
        rowBandsAll
            .filter { it.last - it.first >= 0.4 * tallest }
            .take(6)

    fun classify(
        x0: Int,
        x1: Int,
        y0: Int,
        y1: Int,
    ): Tile {
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var n = 0
        // 0.22 / 0.78: sample the tile's four inset points —
        // far enough from the edges to miss the border and
        // the centered letter, close enough to stay on the
        // tile face if the band edges are a pixel off.
        for (fx in listOf(0.22, 0.78)) {
            for (fy in listOf(0.22, 0.78)) {
                val x = (x0 + fx * (x1 - x0)).toInt()
                val y = (y0 + fy * (y1 - y0)).toInt()
                val px = image.getRGB(x, y)
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b += px and 0xFF
                n++
            }
        }
        val sample = Rgb(r / n, g / n, b / n)
        val (tile, ref) =
            tileColors.minByOrNull {
                sample.distanceTo(it.second)
            }!!
        val distance = sample.distanceTo(ref)
        if (distance > MAX_COLOR_DISTANCE) {
            error(
                "board reader: tile sample " +
                    "(${sample.r.toInt()}, ${sample.g.toInt()}, " +
                    "${sample.b.toInt()}) is $distance from " +
                    "the nearest tile color ($tile) — refusing " +
                    "to guess",
            )
        }
        return tile
    }

    return rowBands.map { row ->
        colBands.map { col ->
            classify(col.first, col.last, row.first, row.last)
        }
    }
}

/**
 * The candidates consistent with every row of a sampled
 * board — the consistency tripwire: a real board always
 * has at least one fit (the answer). An empty result
 * means the read is wrong somewhere.
 */
fun boardFits(
    guesses: List<Word>,
    rows: List<List<Tile>>,
    candidates: List<Word>,
): List<Word> {
    require(guesses.size == rows.size) {
        "guesses (${guesses.size}) and board rows " +
            "(${rows.size}) differ"
    }
    return candidates.filter { candidate ->
        guesses.indices.all { i ->
            computeFeedback(guesses[i], candidate).tiles ==
                rows[i]
        }
    }
}
