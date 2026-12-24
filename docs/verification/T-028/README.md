# T-028 Keep the snake's pace

2026-12-24, `emulator-5554`. The pacing build with the default renderer, Classic, unless a section says otherwise.

**Result: the snake keeps much more of its pace, and the 95% target is missed.** Over the eight required runs it went from 83.9% to 93.1% of its moves. All eight still miss 95%. The Task 1 gate failed, and the controller chose to go on.

[Task](../../requirements/T-028-move-timing.md) · [DD-049](../../decisions/DD-049-absorb-short-move-delays.md)

## Before and after

Both builds were timed in one session, alternating: repeat 1 old then new, repeat 2 new then old. Each value reads **before → after**. `moves` is `moves ÷ expected_moves`, in percent. Rows marked "again" are the reruns that Task 3 Step 4 asks for after a miss. Each rerun was paired with an old-build run.

| Run | moves % | fps | gaps over 100 / 250 ms | shortest gap between moves, ms | missed limits |
|---|---|---|---|---|---|
| interior 3, r1 | 85.6 → 92.5 | 31.5 → 29.6 | 1 / 0 → 2 / 0 | 241 → 195 | moves → fps, moves |
| wrap 32, r1 | 84.2 → 92.2 | 30.6 → 28.9 | 1 / 0 → 4 / 0 | 243 → 199 | moves → fps, moves |
| interior 96, r1 | 82.0 → 94.5 | 27.8 → 29.1 | 1 / 0 → 2 / 0 | 243 → 193 | fps, moves → fps, moves |
| wrap 96, r1 | 84.2 → 91.0 | 29.2 → 26.9 | 1 / 0 → 9 / 0 | 241 → 192 | fps, moves → fps, over100, moves |
| interior 3, r2 | 84.2 → 93.0 | 33.8 → 31.9 | 0 / 0 → 0 / 0 | 243 → 182 | moves → moves |
| wrap 32, r2 | 84.2 → 93.9 | 29.7 → 30.2 | 1 / 0 → 1 / 0 | 242 → 197 | fps, moves → moves |
| interior 96, r2 | 84.2 → 93.1 | 31.1 → 30.2 | 1 / 0 → 1 / 0 | 241 → 200 | moves → moves |
| wrap 96, r2 | 82.1 → 94.6 | 28.3 → 29.6 | 5 / 0 → 0 / 0 | 246 → 193 | fps, moves → fps, moves |
| interior 3, r1 again | 82.1 → 95.8 | 30.3 → 31.8 | 9 / 1 → 1 / 0 | 244 → 192 | over100, over250, moves → pass |
| wrap 32, r1 again | 82.2 → 89.7 | 28.5 → 27.4 | 5 / 0 → 10 / 0 | 246 → 203 | fps, moves → fps, over100, moves |
| interior 96, r1 again | 82.8 → 93.2 | 27.4 → 27.4 | 2 / 0 → 11 / 0 | 243 → 200 | fps, moves → fps, over100, moves |
| wrap 96, r1 again | 84.2 → 90.4 | 29.3 → 26.1 | 1 / 0 → 4 / 0 | 241 → 191 | fps, moves → fps, moves |
| interior 3, r2 again | 84.9 → 91.1 | 31.4 → 29.9 | 2 / 0 → 2 / 0 | 242 → 198 | moves → fps, moves |
| wrap 32, r2 again | 82.8 → 91.8 | 28.8 → 28.8 | 3 / 0 → 6 / 0 | 241 → 199 | fps, moves → fps, moves |
| interior 96, r2 again | 84.9 → 93.7 | 28.8 → 28.5 | 1 / 0 → 2 / 0 | 244 → 195 | fps, moves → fps, moves |
| wrap 96, r2 again | 83.6 → 92.5 | 27.5 → 28.0 | 4 / 0 → 0 / 0 | 241 → 194 | fps, moves → fps, moves |

| Mean | Eight required runs | All 16 runs |
|---|---|---|
| Moves % | 83.9 → 93.1 | 83.6 → 92.7 |
| `pace_pct` (240 ms ÷ mean time per move) | 85.2 → 94.4 | 85.0 → 94.3 |
| fps | 30.3 → 29.5 | 29.6 → 29.0 |
| Runs that miss moves | 8 → 8 | 16 → 15 |
| Runs under 30 fps | 4 → 5 | 10 → 12 |
| Runs with over 1% of gaps over 100 ms | 0 → 1 | 1 → 3 |
| Runs with a gap over 250 ms | 0 → 0 | 1 → 0 |

- **Target missed.** All eight required runs miss 95% moves (91.0 to 94.6). On rerun, seven of the eight cases miss again (89.7 to 93.7). Interior 3, r1 passed (95.8).
- **No gap between moves is under 180 ms** in any recorded Classic run. The shortest is 182 ms. After a delay over 60 ms, the shortest gap to the next move is 242 ms.

## Where the time goes

Times are ms per move as **late / tick / rest**: waiting to wake up, game rules, and history until the commit.

| Run | before | after | moves over 60 ms late | `pace_pct` |
|---|---|---|---|---|
| interior 3, r1 | 37.4 / 1.3 / 0.3 | 44.1 / 1.8 / 0.6 | 14 → 27 | 86.3 → 92.9 |
| wrap 32, r1 | 41.4 / 1.3 / 0.6 | 45.9 / 1.3 / 0.6 | 19 → 23 | 84.9 → 94.5 |
| interior 96, r1 | 48.2 / 2.0 / 0.3 | 41.3 / 1.5 / 0.5 | 18 → 17 | 84.0 → 95.9 |
| wrap 96, r1 | 41.0 / 1.4 / 0.9 | 46.7 / 1.5 / 0.5 | 18 → 33 | 85.6 → 91.8 |
| interior 3, r2 | 43.2 / 1.5 / 0.4 | 42.2 / 1.2 / 0.5 | 19 → 20 | 85.3 → 94.7 |
| wrap 32, r2 | 42.1 / 1.7 / 0.4 | 40.9 / 1.5 / 0.5 | 21 → 23 | 86.0 → 94.9 |
| interior 96, r2 | 40.5 / 2.1 / 1.0 | 44.0 / 1.3 / 0.7 | 15 → 22 | 86.4 → 94.0 |
| wrap 96, r2 | 48.3 / 1.9 / 0.8 | 40.6 / 1.7 / 0.3 | 22 → 15 | 83.1 → 96.2 |
| interior 3, r1 again | 48.9 / 1.3 / 0.7 | 37.2 / 1.3 / 0.9 | 21 → 13 | 83.9 → 97.1 |
| wrap 32, r1 again | 47.0 / 2.9 / 0.5 | 49.1 / 1.7 / 0.5 | 18 → 32 | 84.7 → 91.1 |
| interior 96, r1 again | 45.5 / 2.9 / 0.7 | 45.0 / 1.5 / 0.9 | 21 → 21 | 84.5 → 94.1 |
| wrap 96, r1 again | 41.4 / 1.2 / 0.5 | 48.1 / 2.1 / 0.5 | 21 → 29 | 85.4 → 92.4 |
| interior 3, r2 again | 39.1 / 1.1 / 1.1 | 45.7 / 1.2 / 0.7 | 17 → 20 | 86.0 → 94.2 |
| wrap 32, r2 again | 46.8 / 2.1 / 0.7 | 44.6 / 1.7 / 0.8 | 25 → 23 | 84.0 → 94.5 |
| interior 96, r2 again | 39.5 / 1.9 / 0.4 | 41.4 / 1.6 / 0.6 | 18 → 17 | 85.5 → 95.9 |
| wrap 96, r2 again | 43.7 / 1.5 / 0.4 | 45.6 / 1.7 / 0.6 | 28 → 21 | 84.1 → 94.7 |

| All 16 runs | before | after |
|---|---|---|
| late, ms and share of delay | 43.3 (94.9%) | 43.8 (95.4%) |
| tick | 1.7 (3.8%) | 1.5 (3.3%) |
| rest | 0.6 (1.3%) | 0.6 (1.3%) |
| whole delay | 45.7 | 46.0 |
| Moves over 60 ms late | 315 of 1,955 (16.1%) | 356 of 2,167 (16.4%) |

The delays themselves did not change. The moves still lost are the ones more than 60 ms late. Their mean delay after is 109 ms.

## Frame rate, and the plan's undo rule

- Across the 16 pairs the new build drew 0.6 fps less on average: lower in 9, higher in 5, equal in 2. With a spread of 1.4 fps between pairs, the 95% range is about 1.4 lower to 0.2 higher.
- Gaps over 100 ms went from 38 to 55, of about 11,800 gaps in each build.
- The old build itself was under 30 fps in 10 of its 16 runs.
- Task 3 Step 4 says to recommend undoing if another limit that passed before is missed twice. By the letter, wrap 32 r1 meets it: 28.9 and 27.4 fps, against 30.6 before. Its old-build rerun also missed (28.5).
- **Implementer's view: keep the change.** The gain in pace is about 9 points. The frame difference is small against the run-to-run spread. A loss of up to about 1.4 fps is not ruled out.

## Extra runs

No limit applies to these. MDAS has no per-move split.

| Case | Old build: fps, moves % | New build: fps, moves % |
|---|---|---|
| MDAS interior 64 | 26.2, 80.1 | 27.6, 92.5 and 26.4, 90.4 |
| MDAS wrap 64 | 25.0, 81.6 | 20.0, 86.9 and 26.2, 92.4 |
| Debug interior 96, pair 1 (old, new) | 9.9, 68.3 | 11.3, 69.0 |
| Debug interior 96, pair 2 (new, old) | 22.2, 80.7 | 22.3, 90.3 |

The debug build was also timed once before those pairs, as Task 3 Step 3 asks: 19.8 fps, 90.2%.

- All these runs miss at least one limit, in both builds.
- The old-build MDAS and debug runs are not in the plan. They were added because 20.0 and 19.8 fps could not be read without them.
- The 20.0 fps run did not repeat.
- In debug pair 1 both builds drew about 10 fps, and the change gained almost nothing, since more delays pass 60 ms. The run rule still counted those runs as clean. The cause is not known.
- The debug build, which Dev plays, drew about 22 fps at 96 cells in pair 2, with or without the change.

Rows: [mdas-before.csv](receipts/extra/mdas-before.csv), [mdas.csv](receipts/extra/mdas.csv), [debug-before.csv](receipts/extra/debug-before.csv), [debug.csv](receipts/extra/debug.csv).

## Tests and builds

- **Red:** first the missing `nextStartAt` stopped compilation. With a stub returning `committedAtMillis`, six tests failed on their values: `shortDelayIsAbsorbed`, `resumedMoveUsesItsOwnDueTime`, `shortDelaysDoNotAddUp`, `slowRulesCountAsDelay`, `motionFollowsRealTime`, `pauseAfterAShortDelayKeepsTime`. **Green:** all pass, older tests unedited.
- **Break 1,** `committedAt` for `activeMillisAtSegmentStart` only: `shortDelaysDoNotAddUp` and `pauseAfterAShortDelayKeepsTime` failed. Restored.
- **Break 2,** `due` for every delay: `movesNeverRush` failed ("Gap before move 2 is 0 ms"), as did three older owner tests and two interval tests. Restored.
- Debug, debug test, release, pacing and pacing test builds succeed. 254 debug and 211 pacing unit tests, 0 failures. Lint 0 errors, 36 warnings.
- On the new debug pair: `ClassicGameLifecycleTest` and `ClassicGestureTest`, 18 tests OK. `ClassicCricketScreenTest` and `MdasGameLifecycleTest`, 10 tests OK.
- Not run: the rest of the device suite, including the known failures ISS-029 and ISS-030.

## Conditions of the paired session

- Base revision `8e9118cca89bad370c984a51160347b264ce4cf4`, branch `feature/m7-move-timing`, uncommitted changes. "Before" is the pacing pair built before the product change.
- Run rule, written before the first run: [run-notes.txt](receipts/paired/run-notes.txt). **No run was disturbed**, so none was replaced.
- Roblox used 7.5% to 9.1% of all cores with a visible window. No other program passed 2.7%. Free memory 1.13 to 2.50 GB. The emulator itself used 10.3% to 21.4%.
- No build ran while timing. One run at a time.

| APK | sha256 |
|---|---|
| pacing app, before | `0835e5ce26bad684e7ece4411cc2fd3826fd0019c09e05a40de806d6596c5e7a` |
| pacing app, after | `a20c3e1e05d093f3bb5e3f2b42a5805bae75d339d35f457d3c0172a90ccf8c8c` |
| pacing test, both | `ffec1c2e2dc2137afb5f8845e1c29a16a1fe8d86d66f44d98d4ed220e3a99ec2` |
| debug app, before | `c23cbf8eedb98d3f691c915c5ee26a5e38837c269a88dca190c52628d1ae759c` |
| debug app, after | `2711756f01597d1335b17c8eafeb3db9dfe47882ecb126e061214b18fd34e055` |
| debug test, both | `7d707317bd747aa0da423d4cc7d099081799e40989ae931edae2cb77f5d68c09` |

The APKs are in `build/t028/before` and `build/t028/after`, which Git ignores. To build the old debug app, the two product files were set to their committed versions for one build, then restored and compared byte for byte.

**Left installed:** the new debug app and test APK (the last two "after" rows), and the new pacing pair.

## Task 1: the gate, recorded as failed

This came first, on the unchanged game, in an earlier part of the session. Eight runs and eight replacements. Full rows: [before.csv](receipts/before.csv) and [before-pace.csv](receipts/before-pace.csv).

| Question | Answer | Figures |
|---|---|---|
| 1. `carried_pct` at least 96 in all eight runs | **No** | First eight runs: 92.0 to 96.0, and only one reaches 96. Replacements: 92.6 to 96.9, and only one reaches 96. |
| 2. `pace_pct` at least 2 points below `carried_pct` in the four 96-cell runs | Yes | First: 9.0, 7.9, 8.9, 10.2 points. Replacements: 7.0, 9.4, 9.9, 9.9. |
| 3. `pace_pct` within 2 points of `moves ÷ expected_moves` in every run | Yes | Largest difference 1.5 points, in all 16 runs. |

- Delay over those 16 runs: 41.7 ms per move. Late 39.9 (95.6%), tick 1.3 (3.0%), rest 0.6 (1.4%).
- Delays over 60 ms: 231 of 1,983 moves, holding 30.8% of all delay.
- The delay is about the same at 3 cells (37.8 to 43.3 ms) as at 96 (40.2 to 47.7 ms). Why the loop wakes late was not measured.
- A 3-cell snake drew 31.2 to 33.8 fps, against 55.9 and 58.0 in [T-024's rows](../T-024/receipts/default.csv). DD-049 used delays of 6 to 38 ms from that session.
- Those runs used the older rule that a visible Roblox window marks a run. That is why they have replacements.
- The controller then decided to go on. The decision is written above Task 2 in the task file.

## Rerun

```bash
./gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain
adb -s emulator-5554 install -r app/build/outputs/apk/pacing/app-pacing.apk
adb -s emulator-5554 install -r -t app/build/outputs/apk/androidTest/pacing/app-pacing-androidTest.apk
export RECEIPTS="$PWD/docs/verification/T-028/receipts/paired/after" CSV=after.csv
bash docs/verification/T-024/measure.sh pacing default wrap 96 1
# Offline, from the saved dumps:
bash docs/verification/T-028/pace.sh docs/verification/T-028/receipts/paired/after/raw/pacing-default-*.txt
```

`pace.sh docs/verification/T-028/receipts/pace-check.txt` must print `pace-check.txt,4,26.5,1.0,1.0,28.5,90,90,1,240,87.7,91.4`.

For an "after" build, `carried_pct` applies the absorbing rule to delays that already had it, so read `pace_pct`.
