package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtThrowExpression

/**
 * A catch of `CancellationException`, `Exception` or `Throwable` must
 * rethrow the caught exception (`throw e`, including under a guard
 * such as `if (e is CancellationException) throw e`). A broad catch
 * that completes normally swallows coroutine cancellation along with
 * everything else; two review findings in the corpus were exactly
 * that. Throwing a *different* exception does not satisfy the rule —
 * the cancellation is still converted into something else.
 */
class CancellationRethrowRule(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "CancellationRethrow",
        severity = Severity.Defect,
        description = "A broad catch must rethrow the caught exception so cancellation is never swallowed.",
        debt = Debt.TWENTY_MINS,
    )

    override fun visitCatchSection(catchClause: KtCatchClause) {
        super.visitCatchSection(catchClause)
        val parameter = catchClause.catchParameter ?: return
        val typeName = parameter.typeReference?.text
            ?.substringBefore('<')?.trim()?.substringAfterLast('.') ?: return
        if (typeName !in BROAD_TYPES) return
        val body = catchClause.catchBody ?: return
        val name = parameter.name ?: return
        val rethrown = collect(body) { it is KtThrowExpression }.any { element ->
            var thrown = (element as KtThrowExpression).thrownExpression
            while (thrown is KtParenthesizedExpression) thrown = thrown.expression
            thrown is KtNameReferenceExpression && thrown.getReferencedName() == name
        }
        if (!rethrown) {
            report(
                CodeSmell(
                    issue,
                    Entity.from(catchClause),
                    "This catch of $typeName never rethrows the caught exception; " +
                        "a CancellationException caught here would be swallowed. " +
                        "Rethrow it (throw $name), at least under an is-CancellationException guard.",
                ),
            )
        }
    }

    private companion object {
        val BROAD_TYPES = setOf("CancellationException", "Exception", "Throwable")
    }
}
