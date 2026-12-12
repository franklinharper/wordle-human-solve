package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiComment
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/**
 * Tripwire for the most-repeated finding in the review corpus: tests
 * asserting exact display wording or concrete values. In test
 * sources, an `assertEquals`/`assertNotEquals` argument, or an
 * equality inside `assertTrue`/`assertFalse`, that is a string
 * literal or a floating-point literal is flagged. Tests should assert
 * structure and substituted facts, not wording or numbers.
 *
 * Exemptions are human judgements and stay visible: a file whose
 * comments contain the marker `house-allow: literal-assertions` is
 * skipped (log, diagnostic and data formats are exempt by house rule
 * and may be asserted exactly — the marker comment is where the
 * exemption is declared), and file names matching
 * `exemptFileNamePatterns` in the shared config are skipped.
 */
class TestLiteralTripwireRule(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "TestLiteralTripwire",
        severity = Severity.CodeSmell,
        description = "Tests must not assert exact wording or concrete float values; assert structure and substituted facts.",
        debt = Debt.TEN_MINS,
    )

    private val exemptNamePatterns: List<Regex> by lazy {
        valueOrDefault("exemptFileNamePatterns", emptyList<String>()).map { Regex(it) }
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val file = expression.containingKtFile
        val path = sourcePath(file)
        if (!isTestSource(path)) return
        if (exemptNamePatterns.any { it.containsMatchIn(path.substringAfterLast('/')) }) return
        if (collect(file) { it is PsiComment }.any { it.text.contains(ALLOW_MARKER) }) return
        val callee = expression.calleeExpression?.text?.substringAfterLast('.') ?: return
        val arguments = expression.valueArguments.mapNotNull { it.getArgumentExpression() }
        val flagged = when (callee) {
            "assertEquals", "assertNotEquals" -> arguments.any { isFlaggedLiteral(it) }

            "assertTrue", "assertFalse" -> arguments.any { argument ->
                collect(argument) { it is KtBinaryExpression }.any { element ->
                    val binary = element as KtBinaryExpression
                    (binary.operationToken == KtTokens.EQEQ || binary.operationToken == KtTokens.EXCLEQ) &&
                        (
                            binary.left?.let { isFlaggedLiteral(it) } == true ||
                                binary.right?.let { isFlaggedLiteral(it) } == true
                            )
                }
            }

            else -> false
        }
        if (flagged) {
            report(
                CodeSmell(
                    issue,
                    Entity.from(expression),
                    "This assertion compares against a string or floating-point literal. " +
                        "Assert the structure and the substituted facts instead; if this is an exempt " +
                        "log/data format, declare it with a '$ALLOW_MARKER' comment in the file.",
                ),
            )
        }
    }

    /** A pure string literal (no interpolation) or a floating-point literal. */
    private fun isFlaggedLiteral(expression: KtExpression): Boolean = when (expression) {
        // A plain literal is one literal entry; interpolation adds
        // expression entries, which take the string out of scope.
        is KtStringTemplateExpression -> expression.entries.all { it is KtLiteralStringTemplateEntry }

        is KtConstantExpression -> FLOAT_LITERAL.matches(expression.text)

        else -> false
    }

    private companion object {
        const val ALLOW_MARKER = "house-allow: literal-assertions"
        val FLOAT_LITERAL = Regex("-?(\\d+\\.\\d*|\\d*\\.\\d+)([eE][+-]?\\d+)?[fF]?|-?\\d+[fF]")
    }
}
