# ADR-0013: System back navigation

## Status

Accepted

## Context

The shared Compose app keeps the active route and its history in `ImpostorApp`. Android's system back gesture is handled by the activity unless Compose registers a back callback, so the existing route history alone does not prevent the activity from closing.

## Decision

- Handle system back on Android with `androidx.activity.compose.BackHandler` and the existing shared `navigateBack` action.
- Enable the handler on non-root routes; leave it disabled at Home so Android keeps its normal app-exit behavior.
- Keep route ownership and history in shared Compose code. Do not register a system back callback on iOS.

## Consequences

Android's system back gesture returns to the preceding in-app route instead of immediately exiting. The same back-stack logic is used by in-app back and close controls.
