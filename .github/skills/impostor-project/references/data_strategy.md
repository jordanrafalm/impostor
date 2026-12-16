# Data strategy — Impostor

## Verified sources and boundaries

- Bundled prompt catalogs are `shared/data/src/commonMain/resources/seed/prompts-pl.json` and `prompts-en.json`.
- `SeedCatalogRepository` reads bundled content, exposes active categories, and builds domain `Category`/`Prompt` models.
- `shared:domain` owns the `CatalogRepository` contract and game models.
- `shared:data` contains `SyncedCatalogRepository`, `FirestorePromptSource`, and `PromptSnapshotStore` abstractions. Android/iOS/JVM have platform snapshot-store implementations.
- Prompt snapshots are serialized locally; platform stores are implemented in Android `SharedPreferences`, iOS `NSUserDefaults`, and a JVM test store.
- `SubscriptionRepositoryImpl` wraps a store billing client and local entitlement store. Android has Play Billing code; iOS invokes the Swift StoreKit bridge.

## Current integration status

`ImpostorApp` uses `syncedCatalogRepository()`. The repository loads its persisted remote snapshot into the initial catalog view, while app startup launches `refresh()` in a coroutine separate from local play. Refresh failures are logged; bundled and cached data remain usable.

Incoming valid remote records replace cached remote records for the same `(locale, id)`. Bundled IDs stay authoritative, and cached locale variants remain distinct. Category IDs are selected and persisted as a set; legacy single-ID preferences are read when no set is present.

## Implemented invariants

- Offline play retains the bundled catalog without Firebase.
- Cached additions are available before background refresh; latest valid same-locale/same-ID remote content replaces the older remote version, while bundle IDs are authoritative.
- Remote refresh failure preserves local content and does not block starting or playing a game.
- Premium unlock requires an active `STORE` entitlement; `LOCAL_CACHE` alone does not grant category access.

See ADR-0006 for catalog details and `testing_strategy.md` for test evidence and remaining runtime verification.

