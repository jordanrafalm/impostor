# Useful commands — Impostor

Run from the repository root:

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
```

The first command runs current JVM tests for domain and data. Android packaging and iOS framework linking are separate checks. An Xcode app build requires a generated host project; see `iosApp/README.md`.

Do not assume generic tasks such as `detekt`, `ktlintCheck`, `:shared:domain:test`, or `:shared:data:test` are configured; use the tasks documented in the root README and module build files.
