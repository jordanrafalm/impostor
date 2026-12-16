# Impostor — project overview

Impostor is an offline-first mobile pass-and-play social deduction game. Players share one device: agents see a shared prompt, while the impostor sees only the impostor label or an optional hint. There is no account requirement for basic gameplay.

## Modules and main responsibilities

- `composeApp`: shared Compose UI and app flow, primarily `src/commonMain/kotlin/com/impostor/app/App.kt`.
- `shared:domain`: pure Kotlin game setup/validation, role assignment, reveal rules, trial/subscription entitlement decisions.
- `shared:data`: bundled prompt catalogs, local snapshot/preferences stores, Firebase adapters, and store billing orchestration.
- `iosApp`: SwiftUI host and StoreKit bridge.

The bundled prompt resources are localized Polish and English catalogs. Player names and selected-category preferences are stored locally. The domain keeps category IDs and prompt/role models independent from Compose and platform services.

## Current status notes

- Android applies the Google Services plugin only when `composeApp/google-services.json` exists. The iOS host copies `GoogleService-Info.plist` when available and calls `FirebaseApp.configure()` only when the bundled plist exists. Configuration-free on-device startup/gameplay remains unverified.
- `ImpostorApp` uses `syncedCatalogRepository()`: bundled and cached data are available before the background refresh. A valid remote record replaces the prior remote record for the same locale and ID; bundled IDs remain authoritative. Refresh failures are logged and do not block play.
- Category selection is a persisted set; the reader migrates the legacy single-category ID when no set value is stored.
- The reveal screen has an accessible show/hide button and composes the secret only while reveal is active.
- Subscription entitlement is reconciled on app start/resume. Only an active `STORE` entitlement unlocks premium categories; verified iOS StoreKit updates are propagated into shared entitlement state.
- Verification evidence and unverified platform behavior are recorded in `testing_strategy.md`; no manual runtime testing is claimed.

See README and `docs/architecture.md` for user-facing setup and module diagrams; ADRs 0002, 0003, and 0006 record the corresponding requirements/status.
