# Modular architecture — Impostor

The repository includes exactly these Gradle modules (`settings.gradle.kts`):

- `:composeApp` — shared Compose UI/app flow plus Android/iOS hosts and platform glue.
- `:shared:domain` — pure game, catalog, trial, and subscription models/rules/contracts.
- `:shared:data` — bundled catalog readers, local stores, Firebase adapters, and store repository orchestration.

Dependency direction: `composeApp` depends on `shared:domain` and `shared:data`; `shared:data` depends on `shared:domain`; `shared:domain` remains infrastructure-free. There is no `shared:presentation` or feature-module hierarchy.

Use `commonMain` for shared Kotlin/Compose logic and platform source sets for unavoidable native APIs. The iOS StoreKit implementation is split between shared Kotlin interop and `iosApp/iosApp.swift`.

