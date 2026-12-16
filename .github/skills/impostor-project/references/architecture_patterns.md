# Architecture patterns — Impostor

## Verified structure

- Product: offline-first, local pass-and-play social deduction game for Android and iOS.
- Gradle modules: `:composeApp`, `:shared:domain`, `:shared:data`.
- Shared Compose UI and app flow are primarily in `composeApp/src/commonMain/kotlin/com/impostor/app/App.kt`.
- `shared:domain` contains pure Kotlin game models and rules (`GameDomain.kt`, `CryoReducer.kt`, subscriptions/trial rules).
- `shared:data` implements catalog, preferences-backed snapshots, trial/subscription repositories, and Firebase adapters.
- `iosApp/iosApp.swift` hosts Compose and contains the Swift StoreKit bridge.
- Dependencies are intended to remain one-way: app/UI may use domain and data; data uses domain; domain has no platform, Compose, or Firebase dependency.

## Current app pattern

`ImpostorApp` owns state-based routes and setup state directly with Compose state/saveable state. Keep game rules in `shared:domain`; keep Compose rendering and navigation in `composeApp`; keep store, catalog persistence, and Firebase adapters behind `shared:data`.

## Implemented integrations

- The app root uses `syncedCatalogRepository()` with cached catalog data and a background refresh; valid latest remote content replaces an older record with the same locale and ID, while bundle IDs win.
- Android Google Services plugin use is conditional on `composeApp/google-services.json`; iOS configuration copying and Firebase initialization are conditional on the plist being present. Configuration-free device behavior is still unverified.
- Category selection persists a set and reads the legacy single-ID preference as a migration fallback.
- Subscription reconciliation runs at start/resume. Cache-only entitlement never unlocks premium; verified iOS StoreKit updates flow into shared entitlement state.
- The reveal screen has an accessible show/hide control and composes the secret only during active reveal.

See `docs/architecture.md` and ADRs 0001–0006 for the current boundaries and decisions.
