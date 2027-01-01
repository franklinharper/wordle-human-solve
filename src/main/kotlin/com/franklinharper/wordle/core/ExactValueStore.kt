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
// cache: the single file this replaces held 1.86M
// values (85 MB) and loading it whole ran rank out of
// its 1 GB heap (2027-01-01). 1,024 shards over that
// population average ~1,800 lines a shard.
const val EXACT_VALUE_SHARD_COUNT = 1024

// How many loaded shards a store holds at once before
// evicting the least recently used. The heap a rank
// run spends on the cache is a function of this cap,
// not of how many values history has accumulated.
const val EXACT_VALUE_MAX_LOADED_SHARDS = 64

// Migration moves the legacy file in buffered flushes
// of this many lines, so it never holds the old cache
// in memory either.
private const val MIGRATION_FLUSH_LINES = 8192

/**
 * The production store: one directory of shard files,
 * each holding the values whose keys hash to it, in
 * the same line format the single file used (the
 * set's words, comma-joined, a tab, the value). A
 * shard is read whole on first touch and kept under
 * the loaded-shard cap; a put appends its line to the
 * owning shard, so the file on disk is always the
 * full record and memory is only a window onto it.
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
    private val maxLoadedShards: Int = EXACT_VALUE_MAX_LOADED_SHARDS,
) : ExactValueStore {
    // Access-ordered: the first key is always the
    // least recently touched shard, so eviction is
    // removing from the front.
    private val loaded =
        LinkedHashMap<Int, MutableMap<List<Word>, Double>>(
            INITIAL_CAPACITY,
            LOAD_FACTOR,
            true,
        )

    init {
        Files.createDirectories(dir)
        if (legacyFile != null && Files.exists(legacyFile)) migrate(legacyFile)
    }

    @Synchronized
    override fun get(key: List<Word>): Double? = shard(key)[key]

    @Synchronized
    override fun put(
        key: List<Word>,
        value: Double,
    ) {
        val shard = shard(key)
        if (key !in shard) {
            appendLine(shardFile(shardIndex(key)), formatLine(key, value))
            shard[key] = value
        }
    }

    /** The shard a key belongs to, loaded on first touch. */
    private fun shard(key: List<Word>): MutableMap<List<Word>, Double> {
        val index = shardIndex(key)
        val shard = loaded.getOrPut(index) { readShard(shardFile(index)) }
        while (loaded.size > maxLoadedShards) loaded.remove(loaded.keys.first())
        return shard
    }

    internal fun shardIndex(key: List<Word>): Int {
        val canonical = key.joinToString(",") { it.value }
        return Math.floorMod(canonical.hashCode(), shardCount)
    }

    private fun shardFile(index: Int): Path {
        val name = "shard-" + index.toString().padStart(SHARD_INDEX_WIDTH, '0') + ".tsv"
        return dir.resolve(name)
    }

    private fun readShard(file: Path): MutableMap<List<Word>, Double> {
        val shard = mutableMapOf<List<Word>, Double>()
        if (Files.exists(file)) {
            Files.newBufferedReader(file).useLines { lines ->
                for (line in lines) {
                    if (line.isBlank()) continue
                    val (key, value) = parseLine(line, file)
                    shard[key] = value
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
                val (key, _) = parseLine(line, legacy)
                pending.getOrPut(shardIndex(key)) { mutableListOf() }.add(line)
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

    private fun formatLine(
        key: List<Word>,
        value: Double,
    ): String = key.joinToString(",") { it.value } + "\t" + value

    private fun parseLine(
        line: String,
        file: Path,
    ): Pair<List<Word>, Double> {
        val parts = line.split('\t')
        require(parts.size == 2) {
            "corrupt exact-value cache line in $file: '$line' — delete the file and re-run"
        }
        return parts[0].split(',').map { Word(it) } to parts[1].toDouble()
    }

    private companion object {
        // Shard file names zero-pad the index to this width.
        const val SHARD_INDEX_WIDTH = 4

        // The loaded-shard map's sizing: it holds at
        // most EXACT_VALUE_MAX_LOADED_SHARDS entries, so
        // these only shape its early growth.
        const val INITIAL_CAPACITY = 16
        const val LOAD_FACTOR = 0.75f
    }
}
