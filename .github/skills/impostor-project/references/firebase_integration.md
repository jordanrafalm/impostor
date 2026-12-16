# Firebase integration — Impostor

## Verified code locations

- Firebase adapters are in `shared/data`; common code includes Firestore prompt and promo-code sources plus an analytics service.
- The app root requests analytics through `analyticsService()` and uses `syncedCatalogRepository()` for cached-first prompt data and background refresh.
- Android applies the Google Services Gradle plugin only if `composeApp/google-services.json` exists.
- `iosApp/project.yml` copies `GoogleService-Info.plist` into the app bundle only if the local file exists; `iosApp/iosApp.swift` configures Firebase only when that bundled plist is present.
- Firebase configuration files are local/ignored setup inputs; do not print or commit their contents.

## Optionality and remaining verification

The host build/configuration path is conditional, but configuration-free on-device startup and gameplay have not been tested. A separate full iOS host app build was also not performed. Verify no-config Firebase startup and offline gameplay on device; remote refresh failures must not block local play. Prompt refresh status and implementation details are recorded in ADR-0006.

Premium entitlement must come from verified store state, not Firebase; start/resume reconciliation and iOS verified-update propagation are implemented in the shared flow (ADR-0003). Do not expose configuration contents in logs or documentation.
