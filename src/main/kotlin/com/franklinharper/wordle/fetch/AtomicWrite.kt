package com.franklinharper.wordle.fetch

import kotlinx.serialization.json.Json
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

private val jsonPretty =
    Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

/**
 * Replace [path] with [content] atomically: write a temp file in
 * the same directory, then move it over the target, so a crash
 * mid-write never leaves a torn canonical file. On an I/O failure
 * the temp file is removed and the failure rethrown.
 */
internal fun atomicWrite(
    path: Path,
    content: String,
) {
    val tmp =
        Files.createTempFile(path.parent ?: Path.of("."), ".tmp-", null)
    try {
        Files.writeString(tmp, content)
        Files.move(
            tmp,
            path,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    } catch (e: IOException) {
        Files.deleteIfExists(tmp)
        throw e
    }
}

internal fun atomicWriteJson(
    path: Path,
    element: kotlinx.serialization.json.JsonElement,
) {
    atomicWrite(
        path,
        jsonPretty.encodeToString(
            kotlinx.serialization.json.JsonElement
                .serializer(),
            element,
        ) + "\n",
    )
}
