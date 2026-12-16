# Testing conventions — Impostor

- Current shared domain/data tests live under `shared/domain/src/commonTest` and `shared/data/src/commonTest`; JVM-specific catalog tests also live under `shared/data/src/jvmTest`.
- Use `kotlin.test` assertions. Coroutine tests use `runTest`.
- Prefer deterministic `RandomSource` implementations and in-memory fake repositories/stores over real platform APIs or network access.
- Domain tests cover setup validation, role assignment, prompt reveal rules, trial and entitlement decisions, and the Cryo reveal reducer.
- Data tests cover bundled catalog parsing/locales, cached prompt sync, cancellation/failure behavior, and subscription repository decisions.
- No unit test should call Firebase, a store SDK, or platform preferences directly.
- Match nearby test style; the suite uses both descriptive backtick names and descriptive camel-case names.
