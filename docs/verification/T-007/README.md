# T-007 Classic engine verification

Date: 2026-11-28. Scope: [T-007](../../requirements/T-007-classic-game-engine.md),
[P-007](../../requirements/P-007-classic-game-engine.md), and
[DD-015](../../decisions/DD-015-classic-spawning-without-relocation.md).
Pure Kotlin engine only; existing gameplay destinations remain placeholders.

**Latest:** [Final publication review and fresh verification](publication/README.md)
confirm 38 passing JVM tests, assembly/lint success and zero actionable findings
on either review axis. The original 37-test receipts below are historical;
[review follow-up](review-followup/README.md) contains the added queue test.

## Build and JVM results

- **Latest — user review follow-up:** [Changes and receipts](review-followup/README.md).
  Assembly, **38 JVM tests** (32 new + 6 inherited), and lint passed; zero test
  failures, zero lint errors / 20 unchanged warnings. This adds the missing
  active-plan-versus-committed-heading queue case and the requested documentation
  and naming/fixture cleanups. The 37-test reports below preserve initial completion.
- Baseline `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --max-workers=1`
  passed in 3m 2s on the existing `e05b4b6` toolchain: six existing JVM tests,
  lint zero errors / 20 warnings. The first restricted attempt could not create
  the wrapper lock under `C:\.gradle`; the elevated retry passed without build changes.
  [Baseline lint XML](baseline-lint.xml) is archived; baseline console output was
  inspected in this session, not saved as a complete log.
- [Initial completion command log](final-suite.log): same command passed in 40s, **37 JVM tests,
  zero failures/errors**, lint **zero errors / 20 warnings**.
  [Final lint XML](final-lint.xml) records the warnings. No new lint warnings
  were introduced; these remain existing tooling/version, resource and icon notices.
- Archived JUnit XML: [engine, 18 tests](TEST-com.acp.snakemath.core.game.ClassicEngineTest.xml),
  [spawner, 5](TEST-com.acp.snakemath.core.game.ClassicAppleSpawnerTest.xml),
  [board, 4](TEST-com.acp.snakemath.core.model.BoardSizeTest.xml),
  [configuration, 4](TEST-com.acp.snakemath.core.model.ClassicConfigTest.xml),
  [entry config, 4](TEST-com.acp.snakemath.core.model.GameEntryConfigTest.xml),
  [restoration policy, 2](TEST-com.acp.snakemath.app.navigation.ShellRestorationPolicyTest.xml).

## Test-first receipts

| Slice | Observed RED | GREEN |
|---|---|---|
| Grid/configuration | [Missing models](02-models-missing.log), then [2/8 assertion failures](02-models-validation-red.log) for missing validation | [8 passed](02-models-green.log) |
| Spawning/creation/ownership | [Missing capability](03-create-red.log), then [4/7 assertion failures](03-choice-red.log) for omitted chooser use/validation | [7 passed](03-create-green.log) |
| Input/stable plans/ordinary movement | [Missing transitions](04-movement-missing.log), then [6/9 assertion failures](04-movement-red.log) against no-op transitions | [9 passed](04-movement-green.log) |
| Collection/collision/completion | [Missing collision helper](05-outcomes-missing.log), then [8/18 engine assertion failures](05-outcomes-red.log) before outcome implementation | [23 engine/spawner tests passed](05-outcomes-green.log) |

The final suite includes all earlier slices. Tests use real engine transitions and
deterministic choosers, including throwing choosers wherever no apple selection is
allowed. Both production profiles exercise wrapping, corner turns, wrapped apple/
body/tail outcomes and finite scripted growth/wrap/collision rounds. Small validated
fixtures exercise blocked paths, interior tail entry and final full-board completion.
Assertion expectations come from fixed coordinates and scores, not engine plans.

## Boundaries

New production imports were inspected with
`rg -n '^import ' app/src/main/java/com/acp/snakemath/core/model app/src/main/java/com/acp/snakemath/core/game`.
They contain only domain imports; no Android, Compose, persistence, UI, coroutine,
clock or random-generator dependency was added. Randomness is a bounded index
callback owned by the caller. No dependency/build/navigation/assets file changed.

[Fresh read-only review](review.md) found no Critical/Important issues; one minor
constructor/precondition clarification is deferred. Final whitespace/link and
source-integrity checks are recorded in [record checks](record-checks.txt).
Log text was saved as UTF-8 and line-end padding removed; results were preserved.
No emulator, device, Studio, gameplay rendering or lifecycle validation was
performed or claimed. Inherited ISS-006/ISS-009 remain open.
