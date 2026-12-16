# Testing strategy — Impostor

## Current test surface

- `shared/domain` has common tests for game rules, role/reveal logic, name encoding, trial/subscription rules, and validation.
- `shared/data` has common tests for locale/catalog behavior, prompt sync, subscriptions, trial state, and Firebase document mapping; seed parity has JVM tests.
- Compose tests are present in `composeApp/src/commonTest`.
- Passing verification command for the current implementation:

  ```sh
  JAVA_HOME="$(/usr/libexec/java_home -v 19)" ./gradlew :shared:domain:jvmTest :shared:data:jvmTest :composeApp:test :composeApp:assembleDebug :composeApp:linkDebugFrameworkIosSimulatorArm64 --no-daemon
  ```

- This command covers shared domain/data tests, Compose tests, Android debug assembly, and the iOS simulator framework link. It does not build the full iOS host app.

## Remaining verification

- No-configuration Firebase startup/gameplay on a device was not tested; remote/network failure behavior still needs runtime verification.
- A separate full iOS host app build was not performed.
- App Store Sandbox and Google Play sandbox/license-tester purchase, restore, renewal, cancellation, and revocation tests were not performed.
- No manual runtime testing is claimed. In particular, validate screen-reader behavior and reveal privacy through real interactions/lifecycle changes on devices.

The implemented local regression coverage includes same-locale/ID prompt replacement with bundled precedence, cached refresh fallback, category set migration/persistence and selection helpers, combined-category prompt selection, reveal visibility/accessibility helpers, and verified-only entitlement access/reconciliation/update propagation. Use fakes and deterministic inputs; do not make real network, Firebase, billing-store, or platform-preference calls in unit tests.
