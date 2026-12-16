# UI guidelines — Impostor

## Current visual implementation

- Shared UI is in `composeApp/src/commonMain/kotlin/com/impostor/app/App.kt`.
- The current visual language is dark navy/ice/glass with cyan accents (`Ink`, `Navy`, `Cyan`, `Frost` in `App.kt`).
- Most screens use scrollable layouts. The app uses `hasTwoPanes()` and `categoryColumnCount()` for responsive arrangements.
- Shared text is localized through Compose Multiplatform resources (`Res.string.*`).

## Keep these qualities

- Keep the reveal role/prompt covered unless the current player explicitly reveals it.
- Return to a covered reveal state on release, loss of foreground, viewport change, or player change.
- Ensure the reveal interaction and its hidden/revealed semantics remain usable with assistive technology; never expose hidden content early.
- Support selecting multiple categories as required by ADR-0006; this is not yet implemented by the current category button handler.
- Prefer adaptive widths and scrollable content over fixed screen dimensions. Preserve readable text and adequate touch targets across window sizes.

The current UI is a monolithic shared Compose file; do not assume an established reusable component library or Material theme token system that is not present in the source.
