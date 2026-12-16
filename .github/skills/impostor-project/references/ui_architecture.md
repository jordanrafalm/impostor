# UI architecture — Impostor

## Verified current structure

- Shared Compose app entry and the main routes/screens are in `composeApp/src/commonMain/kotlin/com/impostor/app/App.kt`.
- `ImpostorApp` owns navigation with a small `Route` sealed interface and `AnimatedContent`; route/game state uses Compose state and saveable state.
- Common UI uses Compose Multiplatform resources for localization; platform-specific adapters are placed in Android/iOS source sets.
- Responsive helpers include `hasTwoPanes`, `categoryColumnCount`, and `canShowRevealSecret` in `AdaptiveLayout.kt`.

## Implemented behavior

- Setup persists category selection as a set of IDs and reads the legacy single-ID preference as a migration fallback.
- Reveal supports hold interaction and an accessible show/hide button. Secret text is composed only while reveal is active, the app is resumed, and the identity overlay is dismissed; lifecycle interruption returns to the covered state.
- Subscription state comes from the shared data repository, which reconciles entitlement at app start and resume. Only active store-sourced entitlement unlocks premium categories.

Verify current Compose source before extending UI patterns.
