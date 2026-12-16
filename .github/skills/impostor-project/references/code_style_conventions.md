# Code conventions — Impostor

- Current Kotlin package roots are `com.impostor.app`, `com.impostor.domain`, and `com.impostor.data`.
- Shared code belongs in `commonMain` unless it needs platform APIs; Android, iOS, and JVM adapters use their corresponding source sets.
- Prefer pure domain rules and small data/platform boundaries. Keep navigation state-based unless repository evidence and an ADR justify a change.
- Tests use `kotlin.test`; coroutine tests use `kotlinx.coroutines.test.runTest`. Existing tests use readable backtick names where appropriate and in-memory fakes.
- Keep secrets, Firebase configuration contents, player names, roles, and prompt content out of logs and analytics.
- Use the existing Compose resources for localized UI strings. Keep player/category IDs stable across locales.

These are current project conventions; consult nearby code before choosing a more specific style.
