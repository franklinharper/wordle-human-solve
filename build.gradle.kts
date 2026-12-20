plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
    application
}

group = "com.franklinharper"
version = "0.1.0"

dependencies {
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.clikt)
    implementation(libs.sqlite.jdbc)
    // Ktor logs via SLF4J; nop binding silences its "no provider" stderr noise.
    runtimeOnly(libs.slf4j.nop)
    detektPlugins(project(":detekt-rules"))
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

application {
    mainClass = "com.franklinharper.wordle.MainKt"
}

tasks.test {
    useJUnitPlatform()
    // Tests and commands read the word lists from the repo root, which is
    // the Gradle project directory — make that explicit rather than
    // inheriting whatever directory the test JVM happens to start in.
    workingDir = rootProject.projectDir
}

// --- House lint setup (vps-kotlin-template standard) ----------------
// Compiler warnings are errors; detekt runs with type resolution in
// `check` against the shared config (the shared-files clone's
// config/detekt/detekt.yml — a delta over detekt's defaults,
// changed in shared-files and released, never per project);
// Spotless/ktlint own formatting only. The per-task baselines stay
// in this repo, under config/detekt/.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    config.setFrom("shared-files/config/detekt/detekt.yml")
    buildUponDefaultConfig = true
    parallel = true
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "21"
}

// Per-task baselines, set explicitly on the typed tasks (the detekt
// extension's single `baseline` setting is only a path template from
// which the plugin derives these names — the file it names is never
// read). detektMain reads baseline-main.xml, detektTest baseline-test.xml.
tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detektMain") {
    baseline.set(file("config/detekt/baseline-main.xml"))
}

tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detektTest") {
    baseline.set(file("config/detekt/baseline-test.xml"))
}

// The plugin's plain `detekt` task analyses without type resolution;
// the typed tasks are the standard, so the plain one is disabled.
tasks.named("detekt") {
    enabled = false
}

tasks.named("check") {
    dependsOn("detektMain", "detektTest")
}

spotless {
    kotlin {
        target("src/**/*.kt")
        // The overrides are the house comment/line-length policy:
        // file-overview KDocs and a // note under a KDoc are house
        // style (ktlint's kdoc and no-consecutive-comments rules
        // outlaw both), and line length is detekt's rule, not
        // ktlint's — one enforcer, one number.
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(
            mapOf(
                "ktlint_standard_kdoc" to "disabled",
                "ktlint_standard_no-consecutive-comments" to "disabled",
                "ktlint_standard_filename" to "disabled",
                "max_line_length" to "off",
            )
        )
    }
}
