# DD-045 Use Preferences DataStore 1.2.1

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-026](../requirements/P-026-saved-best-scores.md) and [T-026](../requirements/T-026-saved-best-scores.md)

## Question

Which DataStore version fits the project?

## Options considered

Minimum Android versions were read from the published Android packages on 2026-12-23. Release dates come from the [release notes](https://developer.android.com/jetpack/androidx/releases/datastore).

| Option | For | Against |
|---|---|---|
| 1.3.0, stable since October 2026 | Newest | Needs API 24. The project supports API 23 ([DD-002](DD-002-minimum-android-version.md)). |
| 1.2.1, March 2026 | Supports API 23. Newest stable release that does. | Needs coroutines 1.9.0. The project uses 1.8.1. |
| 1.1.7, May 2025 | No coroutines change | Older, and misses the 1.2 fixes |

## Decision

Use `androidx.datastore:datastore-preferences:1.2.1`. Raise the project's `coroutines` version from 1.8.1 to 1.9.0.

## Why

DD-002 forbids raising the Android floor just to satisfy a library. DataStore would pull coroutines core up to 1.9.0 anyway. Raising the catalog entry keeps the test library on the same version.

## Consequences

- Lint may suggest 1.3.0. Ignore that while API 23 is supported.
- The game loop runs on coroutines, so the full JVM suite must pass after the change.
- If Dev later drops Android 6, move to 1.3.0 or newer.
