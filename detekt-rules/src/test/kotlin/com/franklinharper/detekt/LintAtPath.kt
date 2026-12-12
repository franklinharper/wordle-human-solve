package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.Finding
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.test.lint
import java.nio.file.Files

/**
 * Lints [content] as if it lived at [path], for the rules whose
 * behaviour depends on the source path (test vs production). The
 * plain `lint` extension compiles under a fixed test file name,
 * which cannot express a production path, so the snippet is written
 * to a real file under a temp directory at the same relative path.
 */
internal fun Rule.lintAtPath(content: String, path: String): List<Finding> {
    val root = Files.createTempDirectory("detekt-rule-test")
    val file = root.resolve(path.removePrefix("/"))
    Files.createDirectories(file.parent)
    Files.writeString(file, content)
    return lint(file)
}

internal const val MAIN_PATH = "/repo/src/main/kotlin/app/Sample.kt"
internal const val TEST_PATH = "/repo/src/test/kotlin/app/SampleTest.kt"
