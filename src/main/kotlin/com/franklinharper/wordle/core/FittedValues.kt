package com.franklinharper.wordle.core

import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.log2

/** The generated table of fitted cell prices, by set size. */
const val FITTED_VALUES_FILE = "fitted-cell-values.tsv"

/**
 * Fitted prices for candidate sets too large to price
 * exactly: the expected guesses optimal play needs for
 * a set of that size, fitted on real prefix sets by
 * the fit command. The table covers every size up to
 * the pool it was fitted on; asking beyond it means
 * the pool changed without a re-fit, and fails loudly
 * rather than pricing from a stale curve.
 */
class FittedValues(
    private val table: Map<Int, Double>,
) {
    fun value(size: Int): Double {
        require(size >= 1) { "a cell holds at least one candidate: $size" }
        return table[size]
            ?: error(
                "no fitted price for a set of $size — " +
                    "the candidate pool changed since the last fit; run ./run.sh fit",
            )
    }

    companion object {
        fun load(repoRoot: Path): FittedValues {
            val file = repoRoot.resolve(FITTED_VALUES_FILE)
            require(Files.exists(file)) {
                "no fitted cell prices at $file — run ./run.sh fit to generate them"
            }
            val table = mutableMapOf<Int, Double>()
            for (line in Files.readAllLines(file)) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val parts = trimmed.split('\t')
                require(parts.size == 2) {
                    "corrupt fitted-values line in $file: '$line'"
                }
                table[parts[0].toInt()] = parts[1].toDouble()
            }
            require(table.isNotEmpty()) {
                "no fitted cell prices in $file — run ./run.sh fit to generate them"
            }
            return FittedValues(table)
        }
    }
}

/**
 * Weighted pool-adjacent-violators smoothing: the
 * non-decreasing sequence closest (least squares,
 * weighted) to [values]. Neighbouring sizes whose
 * measured means violate monotonicity are pooled into
 * their weighted average instead of letting one noisy
 * measurement raise — or pin — everything after it.
 * [weights] carries each value's sample count.
 */
fun poolAdjacentViolators(
    values: List<Double>,
    weights: List<Double>,
): List<Double> {
    require(values.size == weights.size) { "values and weights differ in length" }
    val blocks = mutableListOf<PavaBlock>()
    values.forEachIndexed { index, value ->
        blocks += PavaBlock(value * weights[index], weights[index], index, index)
        while (blocks.size >= 2 && blocks[blocks.size - 2].mean > blocks[blocks.size - 1].mean) {
            val last = blocks.removeAt(blocks.size - 1)
            blocks[blocks.size - 1].absorb(last)
        }
    }
    val smoothed = DoubleArray(values.size)
    for (block in blocks) {
        for (i in block.firstIndex..block.lastIndex) {
            smoothed[i] = block.mean
        }
    }
    return smoothed.toList()
}

/** One pooled run of neighbouring values in the smoothing above. */
private class PavaBlock(
    var weightedSum: Double,
    var weightSum: Double,
    val firstIndex: Int,
    var lastIndex: Int,
) {
    val mean: Double get() = weightedSum / weightSum

    fun absorb(other: PavaBlock) {
        weightedSum += other.weightedSum
        weightSum += other.weightSum
        lastIndex = other.lastIndex
    }
}

/**
 * Build the full price table for sizes 1..[maxSize]
 * from measured [anchors]. Between anchors the price
 * interpolates linearly in log2(size) — set sizes span
 * orders of magnitude, and the value grows with the
 * log. Beyond the largest anchor the price extends
 * with the last segment's slope. The result never
 * decreases: a larger set never costs less in
 * expectation, so sampling noise is ironed out by a
 * running maximum.
 */
fun buildFittedTable(
    anchors: Map<Int, Double>,
    maxSize: Int,
): Map<Int, Double> {
    require(anchors[1] == 1.0) {
        "the anchors must price a known word at exactly one guess: $anchors"
    }
    val points = anchors.toSortedMap().entries.toList()
    val table = mutableMapOf<Int, Double>()
    var runningMax = Double.NEGATIVE_INFINITY
    for (size in 1..maxSize) {
        val raw =
            when {
                anchors.containsKey(size) -> anchors.getValue(size)
                size < points.last().key -> interpolate(points, size)
                else -> extend(points, size)
            }
        runningMax = maxOf(runningMax, raw)
        table[size] = runningMax
    }
    return table
}

private fun interpolate(
    points: List<Map.Entry<Int, Double>>,
    size: Int,
): Double {
    val upper = points.first { it.key > size }
    val lower = points.last { it.key < size }
    val t =
        (log2(size.toDouble()) - log2(lower.key.toDouble())) /
            (log2(upper.key.toDouble()) - log2(lower.key.toDouble()))
    return lower.value + t * (upper.value - lower.value)
}

private fun extend(
    points: List<Map.Entry<Int, Double>>,
    size: Int,
): Double {
    val last = points.last()
    val previous = points[points.size - 2]
    val slope =
        (last.value - previous.value) /
            (log2(last.key.toDouble()) - log2(previous.key.toDouble()))
    return last.value + slope * (log2(size.toDouble()) - log2(last.key.toDouble()))
}
