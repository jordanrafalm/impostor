# Task completion checklist — Impostor

- Keep changes in the correct module/source set: game rules in `shared:domain`, storage/service adapters in `shared:data`, shared UI in `composeApp/commonMain`, native glue in platform source sets or the iOS host.
- Preserve offline play: bundled catalog and an active local round must not require Firebase, a network, or a store response.
- Protect reveal privacy across release, backgrounding, player changes, and adaptive layouts; verify accessibility without exposing hidden role/prompt content.
- Treat store state as entitlement authority. Reconcile with the store on app start/resume and propagate StoreKit updates before claiming the lifecycle requirement is complete.
- For prompt sync, test cache-first startup, background refresh, fallback/cancellation, locale separation, bundle precedence, and latest same-ID remote replacement.
- For multi-category selection, verify selected-set persistence, combined prompt selection, trial/premium gates, and empty-selection validation.
- Use the repository's current test tasks: `./gradlew :shared:domain:jvmTest :shared:data:jvmTest`; run Android assemble/iOS framework link when impacted.
- Do not log or commit Firebase configuration contents, player names, role assignments, prompt contents, or store transaction payloads.
- For documentation-only changes, inspect `git diff` and ensure runtime Kotlin/Swift/Gradle files were not changed.
