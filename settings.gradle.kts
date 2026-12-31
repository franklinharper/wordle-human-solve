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
// this file — never copied, never edited in the clone. The build
// is bound to the release recorded in shared.lock (the rollout
// process, 2026-12-31): the entry points sync the clone to the
// recorded release before building, and this block consumes the
// record. It runs no git — the recorded release and commit are
// read from shared.lock, and the clone's HEAD is read from its
// .git files — which is also what the configuration cache
// requires. A state that cannot be verified fails the build, as
// a missing clone does: there is no fallback version string
// (ruled 2026-12-21). The recorded release is logged on every
// invocation.
val sharedFilesDir = java.io.File(rootDir, "shared-files")
if (!java.io.File(sharedFilesDir, ".git").exists()) {
    throw GradleException(
        "shared-files clone missing at ${sharedFilesDir.path}: run scripts/build.sh " +
            "(it clones and syncs).",
    )
}
val sharedLockFile = java.io.File(rootDir, "shared.lock")
if (!sharedLockFile.exists()) {
    throw GradleException(
        "shared.lock missing at ${sharedLockFile.path}: the tracked declaration that " +
            "records the shared-files release this build is bound to; restore it.",
    )
}
val sharedLockLines = sharedLockFile.readLines()
val sharedLockValue: (String) -> String? = { key ->
    sharedLockLines.firstOrNull { it.startsWith("$key:") }
        ?.substringAfter(":")?.trim()?.takeIf { it.isNotEmpty() }
}
val sharedFilesRelease =
    sharedLockValue("resolved-tag")?.takeIf { it != "none" }
        ?: throw GradleException(
            "shared.lock records no shared-files release: run scripts/build.sh " +
                "(its gate records the release it verified).",
        )
val sharedFilesCommit =
    sharedLockValue("resolved-commit")
        ?: throw GradleException(
            "shared.lock records no shared-files commit: run scripts/build.sh " +
                "(its gate records the release it verified).",
        )
val sharedGitDir = java.io.File(sharedFilesDir, ".git")
val sharedHead = java.io.File(sharedGitDir, "HEAD").readText().trim()
val sharedCloneCommit =
    if (sharedHead.startsWith("ref:")) {
        val ref = sharedHead.removePrefix("ref:").trim()
        val refFile = java.io.File(sharedGitDir, ref)
        if (refFile.exists()) {
            refFile.readText().trim()
        } else {
            java.io.File(sharedGitDir, "packed-refs").readLines()
                .firstOrNull { it.endsWith(" $ref") }?.substringBefore(" ")
                ?: throw GradleException(
                    "the shared-files clone at ${sharedFilesDir.path} cannot be identified: " +
                        "its HEAD ref $ref resolves nowhere; run scripts/build.sh (it re-syncs the clone).",
                )
        }
    } else {
        sharedHead
    }
if (sharedCloneCommit != sharedFilesCommit) {
    throw GradleException(
        "the shared-files clone at ${sharedFilesDir.path} stands at $sharedCloneCommit, " +
            "not at the release shared.lock records ($sharedFilesRelease, $sharedFilesCommit); " +
            "run scripts/build.sh (it syncs the clone to the recorded release).",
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
