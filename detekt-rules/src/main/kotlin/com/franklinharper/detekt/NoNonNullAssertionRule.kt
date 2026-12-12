package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtPostfixExpression

/**
 * No `!!` in production sources. The two `!!` findings in the review
 * corpus were both places where the honest fix was restructuring
 * (read the value once, bind it once); the rule forces that
 * restructure at write time instead of at review time. Test sources
 * are exempt — a `!!` in a test fails the test, loudly, which is the
 * house failure mode anyway.
 */
class NoNonNullAssertionRule(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "NoNonNullAssertion",
        severity = Severity.CodeSmell,
        description = "Do not use !! in production sources; restructure so the value is bound once.",
        debt = Debt.FIVE_MINS,
    )

    override fun visitPostfixExpression(expression: KtPostfixExpression) {
        super.visitPostfixExpression(expression)
        if (expression.operationReference.text != "!!") return
        if (isTestSource(sourcePath(expression.containingKtFile))) return
        report(
            CodeSmell(
                issue,
                Entity.from(expression),
                "!! on a nullable value: restructure so the value is read and bound once " +
                    "(a local val, requireNotNull with a message, or an explicit branch).",
            ),
        )
    }
}
