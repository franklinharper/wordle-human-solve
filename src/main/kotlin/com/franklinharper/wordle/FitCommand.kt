package com.franklinharper.wordle

import com.franklinharper.wordle.core.EXACT_CELL_LIMIT
import com.franklinharper.wordle.core.ExactValueCache
import com.franklinharper.wordle.core.ExactValuer
import com.franklinharper.wordle.core.FITTED_VALUES_FILE
import com.franklinharper.wordle.core.RepoRoot
import com.franklinharper.wordle.core.Tile
import com.franklinharper.wordle.core.Word
import com.franklinharper.wordle.core.boardFits
import com.franklinharper.wordle.core.buildFittedTable
import com.franklinharper.wordle.core.computeFeedback
import com.franklinharper.wordle.core.loadCandidates
import com.franklinharper.wordle.core.loadWordLists
import com.franklinharper.wordle.core.partitionByFeedback
import com.franklinharper.wordle.core.poolAdjacentViolators
import com.franklinharper.wordle.deck.DeckBuild
import com.franklinharper.wordle.sim.Player
import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.Context
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.math.log2
import kotlin.math.max
import kotlin.random.Random

// How many harvested sets of each size get measured.
// More is smoother; the exact side's cost caps it.
private const val SAMPLES_PER_SIZE = 24

// Fixed seed: the committed table must be
// reproducible from the same pool.
private const val FIT_SEED = 20261228

// Monte Carlo games aim at this many targets per set
// while sets are small enough for it to be cheap.
private const val MC_TARGETS_FULL = 12

// Above these set sizes the Monte Carlo plays fewer
// targets per set — each greedy pick costs a full
// partition of the set.
private const val MC_TARGETS_MID_SIZE = 256
private const val MC_TARGETS_MID = 6
private const val MC_TARGETS_LARGE_SIZE = 1536
private const val MC_TARGETS_LARGE = 3

/**
 * Fit the cell prices the rank command uses beyond
 * the exact limit, and write them to
 * [FITTED_VALUES_FILE]. The measured sets are real
 * prefix sets — the candidate sets the strategy
 * simulator's own games actually reach, harvested over
 * the whole pool — because real sets are families and
 * price measurably above random sets of the same size
 * (grill Q2, 2026-12-28). Sizes up to the exact limit
 * are priced exactly; beyond it, an entropy-greedy
 * Monte Carlo supplies the increments, transferred
 * onto the exact level at the limit so the seam does
 * not step (grill Q4, 2026-12-28). Re-run whenever the
 * candidate pool changes.
 */
class FitCommand : SuspendingCliktCommand(name = "fit") {
    override fun help(context: Context): String = "Fit the cell prices rank uses beyond the " +
        "exact limit, from real prefix sets."

    override suspend fun run() {
        val repoRoot = RepoRoot.resolve()
        Freshness.ensureFresh(repoRoot)
        val lists = loadWordLists(repoRoot)
        val pool = loadCandidates(repoRoot)
        val build = DeckBuild(repoRoot)
        val player =
            Player(
                pool = pool,
                guesses = lists.guesses,
                table = build.table,
                chant = build.chant,
            )
        log("harvesting prefix sets from ${pool.size} simulated games...")
        val harvested = harvestSets(player, pool)
        val cacheFile = ExactValueCache.fileFor(repoRoot)
        val valuer =
            ExactValuer(
                lists.guesses,
                ExactValueCache.load(cacheFile),
                ExactValueCache.appender(cacheFile),
            )
        val measured = measureSets(harvested, valuer, lists.guesses)
        val anchors = anchorsFrom(measured)
        val table = buildFittedTable(anchors, pool.size)
        writeTable(repoRoot, table, harvested.size)
        printReport(harvested, measured, anchors)
    }
}

/** The candidate sets the book's games reach, grouped by size, deduplicated. */
private fun harvestSets(
    player: Player,
    pool: List<Word>,
): Map<Int, List<List<Word>>> {
    val bySize = sortedMapOf<Int, LinkedHashMap<List<Word>, List<Word>>>()

    fun record(set: List<Word>) {
        val key = set.sortedBy { it.value }
        bySize.getOrPut(key.size) { LinkedHashMap() }.putIfAbsent(key, key)
    }

    for (answer in pool) {
        val result = player.play(answer)
        val playedGuesses = mutableListOf<Word>()
        val playedPatterns = mutableListOf<List<Tile>>()
        for (guess in result.line) {
            record(boardFits(playedGuesses, playedPatterns, pool))
            playedGuesses += guess
            playedPatterns += computeFeedback(guess, answer).tiles
        }
    }
    return bySize.mapValues { it.value.values.toList() }
}

private data class Measured(
    val exactMean: Double?,
    val mcMean: Double,
    val sampled: Int,
)

/**
 * Measure each size: exact prices where the size is
 * within the exact limit, and entropy-greedy Monte
 * Carlo averages everywhere (the seam calibration
 * needs the Monte Carlo level at the limit too).
 */
private fun measureSets(
    harvested: Map<Int, List<List<Word>>>,
    valuer: ExactValuer,
    guesses: List<Word>,
): Map<Int, Measured> {
    val rng = Random(FIT_SEED)
    val measured = sortedMapOf<Int, Measured>()
    for ((size, sets) in harvested) {
        val sampled = sets.shuffled(rng).take(SAMPLES_PER_SIZE)
        val mcMean =
            sampled
                .map { monteCarloAverage(it, guesses, rng) }
                .average()
        val exactMean =
            if (size <= EXACT_CELL_LIMIT) {
                sampled.map { valuer.value(it) }.average()
            } else {
                null
            }
        measured[size] =
            Measured(exactMean = exactMean, mcMean = mcMean, sampled = sampled.size)
        log("size $size: ${sets.size} harvested, ${sampled.size} measured")
    }
    return measured
}

/**
 * The anchor points of the fitted curve: exact means
 * up to the exact limit; beyond it, the exact level at
 * the limit plus the Monte Carlo increments — the
 * Monte Carlo supplies only the tail's shape, never
 * its level (grill Q4, 2026-12-28).
 */
private fun anchorsFrom(measured: Map<Int, Measured>): Map<Int, Double> {
    val anchors = sortedMapOf<Int, Double>()
    // A known word costs exactly the guess that plays it.
    anchors[1] = 1.0
    for ((size, m) in measured) {
        if (m.exactMean != null) anchors[size] = m.exactMean
    }
    val atLimit =
        requireNotNull(measured[EXACT_CELL_LIMIT]?.exactMean) {
            "no harvested sets of size $EXACT_CELL_LIMIT to anchor the fit"
        }
    val mcAtLimit = measured.getValue(EXACT_CELL_LIMIT).mcMean
    for ((size, m) in measured) {
        if (size > EXACT_CELL_LIMIT) {
            anchors[size] = atLimit + (m.mcMean - mcAtLimit)
        }
    }
    smoothTail(anchors, measured)
    return anchors
}

/**
 * Pool the transferred anchors into a non-decreasing
 * sequence, weighted by the sets sampled at each
 * size, floored at the exact price at the limit.
 * Beyond the seam each mean rests on a handful of
 * sets, and one hard family must not pin the price
 * for every larger size.
 */
private fun smoothTail(
    anchors: MutableMap<Int, Double>,
    measured: Map<Int, Measured>,
) {
    val tailSizes = anchors.keys.filter { it > EXACT_CELL_LIMIT }.sorted()
    val smoothed =
        poolAdjacentViolators(
            tailSizes.map { anchors.getValue(it) },
            tailSizes.map { measured.getValue(it).sampled.toDouble() },
        )
    var floor = anchors.getValue(EXACT_CELL_LIMIT)
    tailSizes.forEachIndexed { index, size ->
        floor = max(floor, smoothed[index])
        anchors[size] = floor
    }
}

/**
 * The Monte Carlo policy: entropy-greedy play (the
 * split with the most bits, a possible answer winning
 * ties), averaged over sampled targets in [set]. It
 * prices the tail's shape; the exact side has already
 * fixed the level it is transferred onto.
 */
private fun monteCarloAverage(
    set: List<Word>,
    guesses: List<Word>,
    rng: Random,
): Double {
    val targetCount =
        when {
            set.size <= MC_TARGETS_MID_SIZE -> MC_TARGETS_FULL
            set.size <= MC_TARGETS_LARGE_SIZE -> MC_TARGETS_MID
            else -> MC_TARGETS_LARGE
        }
    val targets = set.shuffled(rng).take(minOf(targetCount, set.size))
    var total = 0
    for (target in targets) {
        var candidates = set
        var played = 0
        while (true) {
            val guess = entropyPick(candidates, guesses)
            played++
            if (guess == target) break
            val pattern = computeFeedback(guess, target)
            candidates =
                candidates.filter { computeFeedback(guess, it) == pattern }
            check(candidates.isNotEmpty() && played < set.size + MC_TARGETS_FULL) {
                "entropy-greedy play failed to converge on ${set.map { it.value }}"
            }
        }
        total += played
    }
    return total.toDouble() / targets.size
}

private fun entropyPick(
    set: List<Word>,
    guesses: List<Word>,
): Word {
    val members = set.toSet()
    var bestWord = set[0]
    var bestInfo = -1.0
    for (guess in guesses) {
        val cells = partitionByFeedback(guess, set)
        if (cells.size == 1 && set.size > 1) continue
        var info = 0.0
        for (cell in cells.values) {
            val p = cell.size.toDouble() / set.size
            info -= p * log2(p)
        }
        val isBetter =
            info > bestInfo + ENTROPY_TIE_EPSILON ||
                (
                    kotlin.math.abs(info - bestInfo) <= ENTROPY_TIE_EPSILON &&
                        guess in members &&
                        bestWord !in members
                    )
        if (isBetter) {
            bestInfo = info
            bestWord = guess
        }
    }
    return bestWord
}

// Two splits whose information differs by less than
// this are the same split for tie-break purposes.
private const val ENTROPY_TIE_EPSILON = 1e-12

private fun writeTable(
    repoRoot: Path,
    table: Map<Int, Double>,
    harvestedSizes: Int,
) {
    val lines = mutableListOf<String>()
    lines += "# Fitted cell prices: expected guesses to solve a candidate set of each size."
    lines += "# Exact optimal prices up to $EXACT_CELL_LIMIT, measured on real prefix sets"
    lines += "# harvested from simulated games; beyond it, entropy-greedy Monte Carlo"
    lines += "# increments transferred onto the exact level at $EXACT_CELL_LIMIT."
    lines += "# Regenerate with ./run.sh fit when the candidate pool changes."
    for ((size, value) in table.toSortedMap()) {
        lines += "%d\t%.4f".format(Locale.US, size, value)
    }
    Files.write(repoRoot.resolve(FITTED_VALUES_FILE), lines)
    log("wrote $FITTED_VALUES_FILE: ${table.size} sizes, $harvestedSizes harvested sizes")
}

private fun printReport(
    harvested: Map<Int, List<List<Word>>>,
    measured: Map<Int, Measured>,
    anchors: Map<Int, Double>,
) {
    println("  %6s %10s %10s %10s %8s".format("Size", "Exact", "MC", "Anchor", "Sets"))
    for ((size, m) in measured) {
        println(
            "  %6d %10s %10.4f %10.4f %8d".format(
                Locale.US,
                size,
                m.exactMean?.let { "%.4f".format(Locale.US, it) } ?: "—",
                m.mcMean,
                anchors[size] ?: Double.NaN,
                harvested.getValue(size).size,
            ),
        )
    }
}
