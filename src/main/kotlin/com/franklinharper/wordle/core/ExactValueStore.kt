package com.franklinharper.wordle.core

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Where [ExactValuer] memoizes its prices: a lookup
 * and a recording, nothing more. Keys are candidate
 * sets as sorted word lists — the valuer sorts before
 * it asks, as it did when the store was a plain map.
 */
interface ExactValueStore {
    fun get(key: List<Word>): Double?

    fun put(
        key: List<Word>,
        value: Double,
    )
}

/** The store as a plain map — tests and one-off runs. */
class InMemoryExactValueStore(
    private val map: MutableMap<List<Word>, Double> = mutableMapOf(),
) : ExactValueStore {
    override fun get(key: List<Word>): Double? = map[key]

    override fun put(
        key: List<Word>,
        value: Double,
    ) {
        map[key] = value
    }
}

// The on-disk store is sharded so a lookup loads only
// the shard that could hold the key, never the whole
// cache at startup: the single file this replaces held
// 1.86M values (85 MB) and loading it whole ran rank
// out of its 1 GB heap (2027-01-01). 1,024 shards over
// that population average ~1,800 lines a shard.
const val EXACT_VALUE_SHARD_COUNT = 1024

// Migration moves the legacy file in buffered flushes
// of this many lines, so it never holds the old cache
// in memory either.
private const val MIGRATION_FLUSH_LINES = 8192

/**
 * The production store: one directory of shard files,
 * each holding the values whose keys hash to it, in
 * the same line format the single file used (the
 * set's words, comma-joined, a tab, the value). A
 * shard is read whole on first touch and stays
 * loaded; a put appends its line to the owning
 * shard, so the file on disk is always the full
 * record.
 *
 * Loaded shards key their values by the canonical
 * string itself, not a word list: a list key carries
 * an object per word, and that weight — not the
 * values — is what made the resident cache too heavy
 * for the heap. An earlier version of this store
 * also evicted loaded shards under a cap; a rank's
 * working set sprawls across far more shards than
 * any small cap, so the store thrashed re-reading
 * files instead of pricing (2027-01-02). Shards now
 * load lazily and stay.
 *
 * A legacy single-file cache, when one is passed and
 * exists, is folded into the shards on open and then
 * deleted. The fold appends before it deletes, so an
 * interrupted fold simply runs again on the next
 * open — duplicate lines price identically and the
 * later one wins, exactly as the single file's own
 * reloads already behaved.
 */
class ShardedExactValueStore(
    private val dir: Path,
    private val legacyFile: Path? = null,
    private val shardCount: Int = EXACT_VALUE_SHARD_COUNT,
) : ExactValueStore {
    private val loaded = HashMap<Int, MutableMap<String, Double>>()

    init {
        Files.createDirectories(dir)
        if (legacyFile != null && Files.exists(legacyFile)) migrate(legacyFile)
    }

    @Synchronized
    override fun get(key: List<Word>): Double? {
        val canonical = canonicalOf(key)
        return shard(canonical)[canonical]
    }

    @Synchronized
    override fun put(
        key: List<Word>,
        value: Double,
    ) {
        val canonical = canonicalOf(key)
        val shard = shard(canonical)
        if (canonical !in shard) {
            appendLine(shardFile(shardIndex(canonical)), canonical + "\t" + value)
            shard[canonical] = value
        }
    }

    /** The shard a canonical key belongs to, loaded on first touch. */
    private fun shard(canonical: String): MutableMap<String, Double> {
        val index = shardIndex(canonical)
        return loaded.getOrPut(index) { readShard(shardFile(index)) }
    }

    internal fun shardIndex(key: List<Word>): Int = shardIndex(canonicalOf(key))

    private fun shardIndex(canonical: String): Int = Math.floorMod(canonical.hashCode(), shardCount)

    private fun canonicalOf(key: List<Word>): String = key.joinToString(",") { it.value }

    private fun shardFile(index: Int): Path {
        val name = "shard-" + index.toString().padStart(SHARD_INDEX_WIDTH, '0') + ".tsv"
        return dir.resolve(name)
    }

    private fun readShard(file: Path): MutableMap<String, Double> {
        val shard = mutableMapOf<String, Double>()
        if (Files.exists(file)) {
            Files.newBufferedReader(file).useLines { lines ->
                for (line in lines) {
                    if (line.isBlank()) continue
                    val tab = line.indexOf('\t')
                    require(tab > 0) {
                        "corrupt exact-value cache line in $file: '$line' — delete the file and re-run"
                    }
                    shard[line.substring(0, tab)] = line.substring(tab + 1).toDouble()
                }
            }
        }
        return shard
    }

    private fun migrate(legacy: Path) {
        val pending = HashMap<Int, MutableList<String>>()
        var pendingLines = 0
        Files.newBufferedReader(legacy).useLines { lines ->
            for (line in lines) {
                if (line.isBlank()) continue
                val tab = line.indexOf('\t')
                require(tab > 0) {
                    "corrupt exact-value cache line in $legacy: '$line' — delete the file and re-run"
                }
                val index = shardIndex(line.substring(0, tab))
                pending.getOrPut(index) { mutableListOf() }.add(line)
                pendingLines++
                if (pendingLines >= MIGRATION_FLUSH_LINES) {
                    flushMigration(pending)
                    pendingLines = 0
                }
            }
        }
        flushMigration(pending)
        Files.delete(legacy)
    }

    private fun flushMigration(pending: HashMap<Int, MutableList<String>>) {
        for ((index, lines) in pending) {
            Files.writeString(
                shardFile(index),
                lines.joinToString("") { it + "\n" },
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
            )
        }
        pending.clear()
    }

    private fun appendLine(
        file: Path,
        line: String,
    ) {
        Files.writeString(
            file,
            line + "\n",
            StandardOpenOption.CREATE,
            StandardOpenOption.APPEND,
        )
    }

    private companion object {
        // Shard file names zero-pad the index to this width.
        const val SHARD_INDEX_WIDTH = 4
    }
}
