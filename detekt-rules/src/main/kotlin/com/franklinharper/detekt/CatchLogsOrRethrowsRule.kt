package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtThrowExpression

/**
 * Stricter than detekt's `SwallowedException`: in production sources
 * every catch block must either rethrow or make a logging-shaped
 * call. A catch that quietly returns a default or null was the
 * largest single class in the review-findings retrospective
 * (silent failure, ~20% of ~292 findings). What counts as logging is
 * configurable (`loggingCallPatterns`, regexes matched against call
 * texts such as `DiagLog.add` or `logger.info`); the shared config
 * carries the house list. Test sources are exempt — a test may catch
 * to assert on the failure.
 */
class CatchLogsOrRethrowsRule(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "CatchLogsOrRethrows",
        severity = Severity.Defect,
        description = "A catch block must log or rethrow; silently recovering hides failures.",
        debt = Debt.TWENTY_MINS,
    )

    private val patterns: List<Regex> by lazy {
        valueOrDefault("loggingCallPatterns", DEFAULT_PATTERNS).map { Regex(it) }
    }

    override fun visitCatchSection(catchClause: KtCatchClause) {
        super.visitCatchSection(catchClause)
        if (isTestSource(sourcePath(catchClause.containingKtFile))) return
        val body = catchClause.catchBody ?: return
        if (collect(body) { it is KtThrowExpression }.isNotEmpty()) return
        val callTexts = collect(body) { it is KtDotQualifiedExpression || it is KtSimpleNameExpression }
            .map { element ->
                when (element) {
                    is KtDotQualifiedExpression -> element.text.substringBefore('(')
                    else -> element.text
                }
            }
        if (callTexts.any { text -> patterns.any { it.containsMatchIn(text) } }) return
        report(
            CodeSmell(
                issue,
                Entity.from(catchClause),
                "This catch block neither rethrows nor logs; the failure would be silent. " +
                    "Log it, rethrow it, or suppress this rule at the site with the reason.",
            ),
        )
    }

    private companion object {
        val DEFAULT_PATTERNS = listOf(".*[Ll]og.*")
    }
}
