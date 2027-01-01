package com.franklinharper.wordle.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * The sharded on-disk exact-value store: values put
 * in one instance are read back by the next, a value
 * survives its shard being evicted from memory, a
 * repeated put writes no second line, and a legacy
 * single-file cache folds into the shards on open.
 */
// house-allow: literal-assertions (stored values are
// written and read back verbatim; the literals are
// the fixtures, not expectations computed from them)
class ExactValueStoreTest {
    @TempDir
    lateinit var tempDir: Path

    private fun key(vararg words: String): List<Word> = words.map { Word(it) }.sortedBy { it.value }

    @Test
    fun `values persist across store instances`() {
        val dir = tempDir.resolve("cache")
        val first = ShardedExactValueStore(dir, shardCount = TEST_SHARDS)
        first.put(key("ethyl"), 1.0)
        first.put(key("humid", "ethyl"), 1.5)
        val second = ShardedExactValueStore(dir, shardCount = TEST_SHARDS)
        assertEquals(1.0, second.get(key("ethyl")))
        assertEquals(1.5, second.get(key("humid", "ethyl")))
        assertNull(second.get(key("zebra")))
    }

    @Test
    fun `a value survives eviction of its shard`() {
        val dir = tempDir.resolve("cache")
        val store =
            ShardedExactValueStore(dir, shardCount = TEST_SHARDS, maxLoadedShards = 1)
        // One key per shard, cycled so each put evicts
        // the shard loaded before it.
        val keys =
            generateSequence(0) { it + 1 }
                .map { key(fakeWord(it)) }
                .distinctBy { store.shardIndex(it) }
                .take(TEST_SHARDS)
                .toList()
        assertEquals(TEST_SHARDS, keys.size)
        for ((index, k) in keys.withIndex()) store.put(k, index.toDouble())
        for ((index, k) in keys.withIndex()) {
            assertEquals(index.toDouble(), store.get(k), "value for $k")
        }
    }

    @Test
    fun `a repeated put writes no second line`() {
        val dir = tempDir.resolve("cache")
        val store = ShardedExactValueStore(dir, shardCount = TEST_SHARDS)
        val k = key("ethyl")
        store.put(k, 1.0)
        store.put(k, 1.0)
        val shardLines =
            Files.list(dir).use { files ->
                files.flatMap { Files.lines(it) }.count()
            }
        assertEquals(1L, shardLines)
    }

    @Test
    fun `a legacy single file folds into the shards on open`() {
        val dir = tempDir.resolve("cache")
        val legacy = tempDir.resolve("legacy.tsv")
        val legacyText =
            buildString {
                append("ethyl").append('\t').appendLine("1.0")
                append("ethyl,humid").append('\t').appendLine("1.5")
            }
        Files.writeString(legacy, legacyText)
        val store =
            ShardedExactValueStore(dir, legacyFile = legacy, shardCount = TEST_SHARDS)
        assertEquals(1.0, store.get(key("ethyl")))
        assertEquals(1.5, store.get(key("humid", "ethyl")))
        assertFalse(Files.exists(legacy))
        // And the folded values outlive the instance.
        val reopened = ShardedExactValueStore(dir, shardCount = TEST_SHARDS)
        assertEquals(1.5, reopened.get(key("humid", "ethyl")))
    }

    @Test
    fun `every key routes to exactly one shard file`() {
        val dir = tempDir.resolve("cache")
        val store = ShardedExactValueStore(dir, shardCount = TEST_SHARDS)
        repeat(200) { store.put(key(fakeWord(it)), 1.0) }
        val shardFiles = Files.list(dir).use { it.count() }
        assertTrue(shardFiles in 1..TEST_SHARDS.toLong())
        val totalLines =
            Files.list(dir).use { files -> files.flatMap { Files.lines(it) }.count() }
        assertEquals(200L, totalLines)
    }

    /** The [index]-th fake word: five letters, base-26. */
    private fun fakeWord(index: Int): String {
        var rest = index
        val letters = CharArray(WORD_LENGTH)
        for (slot in letters.indices) {
            letters[slot] = 'a' + (rest % LETTERS_IN_ALPHABET)
            rest /= LETTERS_IN_ALPHABET
        }
        return String(letters)
    }

    private companion object {
        // Few enough shards that tests can fill them all.
        const val TEST_SHARDS = 8

        // A wordle word's length; fake words are built to it.
        const val WORD_LENGTH = 5

        const val LETTERS_IN_ALPHABET = 26
    }
}
