package com.franklinharper.detekt

// detekt compiles and runs rules against the Kotlin compiler's
// embeddable jar, whose IntelliJ PSI classes are shaded under
// org.jetbrains.kotlin.com.intellij — that is the PsiElement a rule
// can reference (there is no unshaded com.intellij.psi on the
// detekt-api classpath).
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtFile

// Shared helpers for the house rules: a dependency-free PSI walk and
// the test-source classification two rules key on.

/** Every descendant of [root] (including itself) matching [predicate], in tree order. */
internal fun collect(root: PsiElement, predicate: (PsiElement) -> Boolean): List<PsiElement> {
    val out = ArrayList<PsiElement>()
    fun walk(element: PsiElement) {
        if (predicate(element)) out.add(element)
        var child = element.firstChild
        while (child != null) {
            walk(child)
            child = child.nextSibling
        }
    }
    walk(root)
    return out
}

/** The file path detekt compiled this element's file from (falls back to the file name). */
internal fun sourcePath(file: KtFile): String = file.virtualFile?.path ?: file.name

/**
 * True for unit/instrumented test sources: a `test` or `androidTest`
 * path segment, or a `*Test.kt` / `*Tests.kt` file name. Main sources
 * never match either in the house layout.
 */
internal fun isTestSource(path: String): Boolean {
    val normalized = path.replace('\\', '/')
    val segments = normalized.split('/')
    if (segments.any { it == "test" || it == "androidTest" }) return true
    return segments.last().matches(Regex(".*Tests?\\.kt"))
}
