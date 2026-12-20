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
        ProcessBuilder(
            "sh",
            "-c",
            "git -C shared-files describe --tags --exact-match 2>/dev/null || " +
                "git -C shared-files rev-parse --short HEAD",
        ).directory(rootDir).start().inputStream.bufferedReader().readText().trim()
            .ifEmpty { "unknown" }
    } catch (e: Exception) {
        // The clone exists (checked above); if git cannot describe
        // it, the build still proceeds — the version is a log line,
        // not a gate.
        "unknown"
    }
println("shared-files: $sharedFilesRelease")

// The house detekt rules live in the shared-files clone; the
// subproject is redirected there rather than carried in this repo.
include("detekt-rules")
project(":detekt-rules").projectDir = java.io.File(sharedFilesDir, "detekt-rules")
