package com.franklinharper.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** The house ruleset (`house:` in the shared detekt config). */
class HouseRuleSetProvider : RuleSetProvider {

    override val ruleSetId: String = "house"

    override fun instance(config: Config): RuleSet = RuleSet(
        ruleSetId,
        listOf(
            CancellationRethrowRule(config),
            CatchLogsOrRethrowsRule(config),
            TestLiteralTripwireRule(config),
            NoNonNullAssertionRule(config),
        ),
    )
}
