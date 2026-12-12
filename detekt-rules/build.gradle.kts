plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.spotless)
}

// The house detekt rules, packaged as a detekt plugin. Adopting
// projects carry this module verbatim (like config/detekt/detekt.yml,
// it is changed here in the template, never per project) and wire it
// with `detektPlugins(project(":detekt-rules"))`.
dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

tasks.test {
    useJUnitPlatform()
}

// Same house rule as the root project: warnings are errors.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

// Formatting only, with the same overrides as the root project.
spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(
            mapOf(
                "ktlint_standard_kdoc" to "disabled",
                "ktlint_standard_no-consecutive-comments" to "disabled",
                "ktlint_standard_filename" to "disabled",
                "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
                "max_line_length" to "off",
            )
        )
    }
}
