# DD-044 One best-score repository with explicit states

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-026](../requirements/P-026-saved-best-scores.md) and [T-026](../requirements/T-026-saved-best-scores.md)

## Question

Who owns the stored scores, and what do screens show before they load or when storage fails?

## Options considered

| Option | For | Against |
|---|---|---|
| A. `MainApplication` owns one repository. Its state is Loading, Unavailable or Ready. | One DataStore per process. Survives screen changes. Screens can tell "not yet" from "failed". | Adds an application class |
| B. A top-level `Context.dataStore` read by each ViewModel | Less code | Storage types leak out. A write can be cancelled when a screen closes. |
| C. A dependency-injection library | Standard in large apps | Not needed for one object. Excluded by the project rules. |

## Decision

A. The navigation host takes the repository as a parameter. Its default is the application's instance, so tests can pass a fake.

| State | Home | Modes, Classic header, results |
|---|---|---|
| Loading | Blank number, same panel size | Dash |
| Unavailable: the file could not be read | Dash | Dash |
| Ready | Number, 0 on first launch | Number |

Failure rules:

- **Damaged file:** replace it with an empty one. Scores restart at 0.
- **Unreadable file:** never overwrite it. Retry after 1, 5 and 30 seconds, then at the next new high score of this run.
- **Failed write:** keep the new best in memory, so screens still show it. Retry on the same schedule.
- Failures go to the log. There is no error message for the player.

A save compares with the stored value inside DataStore's own transaction, so an older or lower value can never win.

## Why

DataStore allows only one instance per file in a process. The application object lives exactly that long. Only Home has a blank state because it is the only screen visible while the file loads.

## Consequences

- `MainApplication` is the single place that builds storage. Settings can reuse the same DataStore later.
- A player whose storage keeps failing sees a normal best score until the app closes, then loses it.
