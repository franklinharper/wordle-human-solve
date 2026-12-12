# Detekt baseline burn-down note (2026-12-12)

The detekt baseline adopted with the house lint tooling (baseline-main.xml:
211 suppressed issues; baseline-test.xml alongside) is an adoption
mechanism, not a settled state. The baseline only ever shrinks: new issues
fail the gate, and existing entries are worked down deliberately.

Triage order — the hard-rule categories first (shared AGENTS.md v48
magic-values rule; the fail-loudly / narrow-catch rules):

1. Exception handling: Refresh.kt's SwallowedException and
   TooGenericExceptionCaught entries.
2. NoNonNullAssertion: 10 entries in baseline-main.xml.
3. MagicNumber: 109 entries in baseline-main.xml.

Recorded 2026-12-12 on Frank's agreement to nightly-review finding F2
(round 6d6c1a3…0c1d2fd).
