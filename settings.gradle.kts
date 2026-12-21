pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}
rootProject.name = "wordle"

// Shared build inputs (the detekt config, the house detekt rules)
// are consumed from the shared-files clone at shared-files/ beside
// this file — never copied, never edited in the clone.
// scripts/build.sh and run.sh sync the clone to the newest release
// before building; a direct ./gradlew build uses the clone as it
// stands. The clone's resolved release is logged on every
// invocation.
val sharedFilesDir = java.io.File(rootDir, "shared-files")
if (!java.io.File(sharedFilesDir, ".git").exists()) {
    throw GradleException(
        "shared-files clone missing at ${sharedFilesDir.path}: run scripts/build.sh " +
            "(it clones and syncs), or clone https://github.com/franklinharper/shared-files.git " +
            "into shared-files/ manually.",
    )
}
val sharedFilesRelease =
    try {
        val resolved =
            ProcessBuilder(
                "sh",
                "-c",
                "git -C shared-files describe --tags --exact-match 2>/dev/null || " +
                    "git -C shared-files rev-parse --short HEAD",
            ).directory(rootDir).start().inputStream.bufferedReader().readText().trim()
        if (resolved.isEmpty()) {
            throw GradleException(
                "the shared-files clone at ${sharedFilesDir.path} could not be " +
                    "identified: git describe --tags --exact-match and git rev-parse " +
                    "--short HEAD both produced no output. The build consumes the " +
                    "clone's detekt config and rules, so an unidentifiable clone " +
                    "fails the build, as a missing one does above — there is no " +
                    "fallback version string (2026-12-21).",
            )
        }
        resolved
    } catch (e: java.io.IOException) {
        throw GradleException(
            "could not run git to identify the shared-files clone at " +
                "${sharedFilesDir.path}: ${e.javaClass.name}: ${e.message}",
            e,
        )
    }
// The settings script cannot call the app's log() (Log.kt is
// not loaded at settings time), so the line is stamped here
// with the same format: a UTC ISO-8601 instant at second
// precision (see AGENTS.md "Log lines carry their own
// timestamp").
val sharedFilesStamp =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
        .withZone(java.time.ZoneOffset.UTC)
        .format(java.time.Instant.now())
println("$sharedFilesStamp shared-files: $sharedFilesRelease")

// The house detekt rules live in the shared-files clone; the
// subproject is redirected there rather than carried in this repo.
include("detekt-rules")
project(":detekt-rules").projectDir = java.io.File(sharedFilesDir, "detekt-rules")
