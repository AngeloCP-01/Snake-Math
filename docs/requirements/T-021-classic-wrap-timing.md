# T-021 Trace Classic wrap timing from tick deadline to display

**Owner:** Dev with Codex · **Created:** 2026-12-19 · **Source:** [P-021](P-021-classic-wrap-timing.md) agreed by Dev on 2026-12-19 and [DD-035](../decisions/DD-035-classic-wrap-timing.md).

**Approved on 2026-12-19 by Dev.** After agreeing to P-021, Dev separately selected “Approve T-021, subagent-driven with staged reviews” for a new Session B.

**Result on 2026-12-19 — partial after Session A review.** [ISS-025](../issues/ISS-025-classic-phone-trace-packet-loss.md) excludes the first phone repeat. Three runs qualified, covering 576 of 768 transitions. The delays were mixed. All four attempts are consumed. [Worklog](../worklog/T-021-2026-12-19.md) · [Findings](../verification/T-021/findings.md)

**Complexity and routing** — Complex. Clock alignment, the incoming move versus the new plan, and ambiguous frame tokens can each shift the apparent delay to the wrong stage. The recommended execution profile is `sol-high` under the project routing table. Dev selected the execution method. Confirm the actual models and effort in Session B.

**Planning record** — Dev authorized `gpt-6.3-astra` for Session A. The [proposal](P-021-classic-wrap-timing.md) records the builder check. Local Superpowers 7.1.0 brainstorming and writing-plans were read under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. Verify the execution profile and local executing-plans, subagent-driven-development, test-driven-development, systematic-debugging and verification-before-completion resources in Session B.

**Session B handoff** — Start with Task 1 and the failing offline timing test. Use a fresh implementer and staged review for each numbered task, followed by a whole-diff review. Keep one shared attempt ledger and one capture owner for Task 3. Reviewers use saved evidence and offline checks. The four-attempt limit covers all agents and sessions together. [Verification commands](#verification-commands-for-session-b)

**Return to Session A** — Dev updated the [session protocol](../../AGENTS.md#session-protocol) on 2026-12-19. Session B ends with its implementation and test report. The original Session A independently reviews and tests the result before writing the worklog and recording final acceptance.

## Requirement

Give Dev a per-move account of delay on the two-axis Classic course. Determine whether one stage repeatedly dominates on either emulator under [P-021 §7](P-021-classic-wrap-timing.md#7-how-we-will-know-it-works). Report the limits of the evidence even when no stage qualifies.

## Steps

Start from the project root. Use the [file map](#files-and-lines-that-matter) below. For each change, run the named test first, save the expected failure, implement the smallest change and rerun it to green. Keep setup failures separate. Use systematic debugging for unexpected failures.

### Task 1. Verify the baseline and prove the timing calculation offline

- [x] Confirm separate approval, read the tracker, [T-020 findings](../verification/T-020/findings.md), [game loop contract](../architecture.md#8-commands-ticks-and-concurrency) and the linked decisions. Inspect the index, working tree and build files. Record actual HEAD, pending changes and input hashes. Session A observed `64ddefd` on `feature/t018-classic-wrap-responsiveness` with existing T-001 worklog and skills-lock edits. Preserve unrelated changes. Mark T-021 in progress.
- [x] Start with `test_timing.py` and the host command below. In `test_incoming_deadline_and_first_progress`, use an incoming interval starting at 1,000 ms, publication at 1,260, phase zero presented at 1,270, a dropped frame, then positive progress submitted at 1,300 and displayed at 1,320. Assert the exact synthetic result in milliseconds.

  ```python
  self.assertEqual(row["dueMs"], 1240)
  self.assertEqual(row["stageMs"], [20, 40, 20])
  self.assertEqual(row["totalMs"], 80)
  self.assertIsNone(row["dominant"])
  ```

- [x] Implement `measure_move(move: dict, frames: list[dict], refresh_ns: int) -> dict` in `timing.py`. Compute in integer nanoseconds. Match the incoming move ending at head ordinal `h` to the first presented positive phase of plan `h`. Keep the new plan timestamp distinct from publication. Save deadline, publication, handoff, presentation, identities, bounds, three durations, total, slow flags and exclusion reasons. Retain exact millisecond fields above for exact samples. For uncertain times provide lower and upper bounds and avoid fabricated point estimates.
- [x] Add `test_repeat_decision` for `classify_repeat(rows: list[dict]) -> dict`. With ten flagged rows, six definite wins for one stage qualify, five do not. Nine flagged rows are insufficient. A duration equal to half, or an uncertainty interval spanning half, gives no win. Keep such rows in the denominator. Test different winners across repeats and profiles, incomplete repeats and quiet runs.
- [x] Flag each transition once if its incoming commit interval exceeds 240 ms plus one measured refresh plus 100,000 ns, or plan-to-motion exceeds two refreshes plus 100,000 ns. Test equality and one nanosecond above each threshold. Require a strict majority of flagged transitions with the same stage over half the total wait in both complete repeats on a profile. Use the most conservative bounds. Flag threshold ambiguity explicitly and qualify a winner only if it holds for all possible classifications.

### Task 2. Bind the replay to the trace

- [x] In `test_timing.py`, add fixtures for duplicate or resynced tokens, different processes or sessions, missing draws before first motion, repeated poses, dropped frames, an unobserved handoff, inverted times, clock drift and the first and final ordinals. Verify that partial rows retain known durations and that ambiguous frames never advance the first visible timestamp silently.
- [x] Build `frames.sql` and `events.sql` from the T-020 queries. Preserve all candidate identities before choosing a frame. Match the board pose through its enclosing frame token to the app layer and SurfaceFlinger display token. Require a unique presented frame and verify its effective mesh work. Count dropped frames, unmarked presentations and repeats. Preserve presentation gaps across missing markers. Reject trace loss, import/depth errors, unexpected pauses or mixed identities.
- [x] Check the actual handoff evidence on at least one preserved `wrap_xy` mesh trace per profile using `--preflight`. Verify the pinned processor and trace hashes. Look for a unique buffer post or a trace span demonstrably enclosing that post on the matching render frame. Save the event names, token linkage, clock source and uncertainty. An app-frame end includes possible GPU work. A draw end or nearby swap alone cannot locate the handoff. If unsupported, retain commit-to-display and mark both split intervals unknown. [Perfetto timing semantics](https://perfetto.dev/docs/data-sources/frametimeline) · [Earlier render joins](../verification/T-018/frames.sql)
- [x] Add `ClassicMeshCourseTest.timingReplayRequiresMeshAndBothAxes` and verify it fails before adding the opt-in path. Accept a fresh `T021-` ID with 16 lowercase hex digits only for `canvas_mesh`, `wrap_xy` and the matching profile. Reject invalid combinations and preserve the T-020 entry contract. Share `ClassicMeshReplayTest.twoMeasuredLaps`, with separate T-021 receipts and run markers. Keep its real owner, 32 cells, 96 warm-up moves, 192 measured moves, state checks, fixed apple, head crossings and tail exits.
- [x] In the T-021 fixture record the actual incoming and outgoing interval starts from the states already observed at each step. Bracket trace clock anchors with the owner's monotonic clock at both ends. Verify offset, drift and millisecond precision. Bound publication between the outgoing interval start and the existing post-publication `SM.move.facts` event. Map the incoming start plus 240 ms to trace time. Do not accumulate an ideal schedule. Keep file writes outside the measured laps.
- [x] Implement `analyze_run(folder: Path) -> dict` in `timing.py`. If the start marker carries head `F`, analyze `F` through `F+191`. Load the incoming interval and commit before the start barrier as needed. The commit at `F+192` closes the original measurement window and immediately pauses. Preserve T-020's original window for its tick, plan-to-motion and display-gap summaries. Check 192 distinct transitions, ordered timestamps and conservation of total elapsed time within recorded bounds. A missing row must remain visible as a coverage failure.

### Task 3. Protect the four attempts and collect the evidence

- [x] In `test_capture.py` use fake commands and temporary storage to test wrong profile, fallback, stale hashes, duplicate slots, concurrent starts, interrupted attempts and reruns. Assert exactly four unique slots, zero extra launches after restart, failures retained and historical receipts untouched. Check that a missing or duplicated result prevents a complete report.
- [x] Implement `capture(profile: str, studio_visible: bool) -> None` in `capture.py`. Reuse the read-only T-020 helpers for emulator binding, installed hashes, timing summaries and processor identity. Keep all new outputs in T-021. Verify the built debug, companion and release DEX contents and hashes through `--verify-build`. Require the mesh and replay in their intended APKs, with diagnostic selectors and timing markers absent from release.
- [x] Before each launch, verify Studio visibility, emulator identity, native resolution, active refresh, graphics backend and the same installed APK pair. Reserve each profile/repeat slot exclusively on disk before starting capture. A started slot consumes one attempt even after failure or interruption. Skip consumed slots on resume. Use fresh IDs, a 240-second limit per attempt including cleanup, and the T-020 trace configuration unless preflight identifies missing evidence. Stop only the owned recorder. Preserve each outcome, trace hash and fixture receipt.
- [x] Run the connected suite and then both attempts on Pixel 6 Pro API 34 at 1440 × 3120, 12 × 16 portrait. Repeat on Pixel Tablet API 36 at 2560 × 1600, 20 × 16 landscape. Launch or restart through Studio and confirm Running Devices visibility for each. If Studio cannot be controlled, ask Dev to launch it. Use nominal 60 Hz and the measured period. Verify the selected emulator is the sole connected test target before each Gradle device check.
- [x] Investigate any connected failure before capture. Record the previously reproduced [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) separately if the identical tablet assertion recurs at 252 dp, head 39, phase 1. It can coexist with the diagnostic when the other applicable checks pass. Record the actual suite exit and skips.

### Task 4. Report implementation and test results to Session A

- [x] Run `--report` offline. Bind attempts to the recorded build, device and run identities. Write one row per expected transition, including missing observations and reasons. For each repeat show counts, median, p95 and worst stage times or bounds, slow rows, winners and uncertainty, original display gaps, tick intervals and first motion. Record conditions, marker volume and limitations. Use separate profile conclusions and name a common stage only if both agree.
- [x] Complete the staged reviews and whole-diff check. Add a **Session B report** under Steps with the baseline, changed files, tests and results, review findings, attempt ledger, evidence links, models, remaining gaps and blockers. Include how to reproduce the offline report, including any required local inputs. Keep raw traces, device identifiers and unsanitized logs local. [Publication rules](../trace/README.md#public-verification-records)
- [x] Link the report from the tracker and Session B's final reply. Leave T-021 in progress awaiting Session A review and tests, or blocked with the exact dependency. Preserve the submitted results for independent comparison.

### Session B report

**2026-12-19 · In progress · Awaiting Session A review and tests.** The tablet had mixed results in both repeats. Phone repeat 1 recorded one `traced_buf_sequence_packet_loss` event. Its measurements are descriptive only. Phone repeat 2 was mixed. Of 768 measured transitions, 576 belong to qualified runs. There is insufficient evidence to recommend a common stage or close [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md). [Findings](../verification/T-021/findings.md) · [Per-move CSV](../verification/T-021/receipts/moves.csv) · [Summary](../verification/T-021/receipts/summary.json)

#### Review scope

The baseline and uncommitted review base are `64ddefd1c3c511e0042e6b0b0bac0d4c91ab1eb9` on `feature/t018-classic-wrap-responsiveness`. The starting index was empty. P-021, T-021 and DD-035 were untracked. Tracker, T-001 worklog and skills-lock edits already existed. Session A revised AGENTS.md, this task and the tracker during implementation. The unrelated worklog and lockfile edits remain untouched.

- Session B changed only the two Android tests in the file map, added the [T-021 host tools and receipts](../verification/T-021/), and updated this task and the [tracker](../task-tracker.md). Include untracked files in review. Production code, renderer defaults, cadence and T-020 verification inputs are unchanged.
- Baseline SHA-256 for `ClassicMeshCourseTest.kt` was `31ca440be21ca4c29fb3c840c3cc4b0e6545248ae6532d650e965bae34bdc00e` and for `ClassicMeshReplayTest.kt` was `174d6337e4a1322547c2d22822f4981345296b59ef2dbe7c2d09b79fd20ed3c6`. The [preflight](../verification/T-021/receipts/preflight.json) and [build](../verification/T-021/receipts/build.json) record trace, processor, APK and configuration hashes.

#### Checks and four consumed slots

Dev confirmed each emulator in Studio Running Devices. The controller checked the sole target before each Gradle device run. The [phone suite](../verification/T-021/receipts/phone-connected.json) exited 0 with 109 passes and seven opt-in skips. The [tablet suite](../verification/T-021/receipts/tablet-connected.json) exited 1 with 108 passes, seven opt-in skips and only the [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) assertion. The test and message matched the [historical 252 dp, head 39, phase 1 failure](../verification/T-020/receipts/tablet-baseline-parity.json). After each suite the controller used T-020's `ensure_installed` helper to reinstall and hash-check the same debug pair. Both capture commands exited 0. The exclusive local ledger and per-run receipts agree. No retries remain.

| Slot | Run | Seconds including device cleanup | Result |
|---|---|---:|---|
| Phone 1 | `T021-7de76c447e774068` | 103.594 | Captured, excluded for trace loss |
| Phone 2 | `T021-ad35f725ac754d4a` | 98.156 | Captured, mixed |
| Tablet 1 | `T021-034d2f1f06bd4def` | 89.219 | Captured, mixed |
| Tablet 2 | `T021-e0799245fe404b6b` | 88.953 | Captured, mixed |

The commands below used Python 3.12.7 directly because the pyenv shim lacked a selected version. Gradle initially could not create its wrapper lock in the sandbox. With cache access, the focused phone test failed on the valid T-021 ID before implementation and passed both tests afterward. The combined Gradle build exited 0 with 118 JVM tests passing, 33 lint warnings and zero errors. Gradle also reported a protobuf Unsafe deprecation warning. DEX checks passed and all ten T-020 host tests passed. Preflight bounded 1,420 phone and 1,627 tablet historical positive frames. Local red and green logs stay under `docs/verification/T-021/local/`.

#### Review findings and accounting

**Verification before handoff** — The whole-diff reviewer confirmed all three findings were addressed and found no new breakage. The host runs passed 65 T-021 tests and ten T-020 tests. The controller reran `--verify-build`, `--preflight` and `--report` with exit 0. The regenerated CSV and JSON matched the submitted hashes. No additional device runs were made.

The initial report passed 58 host tests. Two offline report runs exited 0 and produced byte-identical CSV and JSON. A separate check verified 768 unique move keys, the measured head range per repeat, stage reconciliation, conservative votes at the timestamp bounds, and the median, p95 and worst bounds against the CSV.

The first three staged reviews and their rechecks covered shared timestamps in majority votes, independent route validation, retaining deadlines when outgoing samples fail, app-frame chronology, stale ledgers, restart recovery and the recorder cleanup deadline. Each finding received a regression test. The device evidence reviewer checked the ledger, hashes, suite outcomes and saved frame data offline.

The fourth review verified all rows and flagged a risk when replacing the CSV and JSON separately. Whole-diff review found that a missing private ledger could reopen consumed slots and that a dropped frame could hide a renderer fallback. The fixes check published slot assignments before launch and audit renderer selection before excluding dropped frames. Tests also cover an early pause in the same session and ambiguous tokens on otherwise valid frames. The saved runs contained no fallback.

**Session A correction returned on 2026-12-19** — Session A reproduced a locked `summary.json` leaving a new CSV beside the previous summary. In one correction round, the original `report` agent updated [capture.py](../verification/T-021/capture.py) and [test_capture.py](../verification/T-021/test_capture.py). If the summary replacement raises an OS error, the publisher restores the prior CSV bytes or removes the new CSV on first publication. It propagates the original error and notes any rollback failure. This recovery cannot guarantee consistency if the process terminates between replacements.

Both new tests failed before the fix and passed afterward. The agent hit a usage limit after saving the changes and local `report-publication-*.log` evidence. The Session B controller resumed in the same conversation and independently reran both host commands below with Python 3.12.7 and `-B`. All 67 T-021 and ten T-020 tests passed. Simulated locks on either destination preserved the original directory contents with and without an existing pair. This correction used no devices or attempts. Session A is independently checking report regeneration. The interruption duration and total work-unit accounting remain unknown.

Session A and Session B are two known conversations on 2026-12-19. Session A's requested model and builder review are in [P-021](P-021-classic-wrap-timing.md). Session B's controller runtime ID and effort are unknown. The implementation agents (`offline`, `trace`, `capture`, `report`, `final_fixes`) and four staged reviewers were dispatched with `gpt-6.2-sol` at high effort. The whole-diff reviewer used the `gpt-6.3-astra` high-effort dispatch setting. The capture agent hit a usage limit after saving its initial report and resumed for review fixes. Total sessions, corrections, rework time and wait time across the work unit remain unknown. Session A owns the worklog and final acceptance.

#### Reproduce offline

Session B saved the submitted pair under `docs/verification/T-021/local/submitted/`. Compare SHA-256 on the original output bytes before any line-ending conversion.

| File | SHA-256 |
|---|---|
| `moves.csv` | `4124643f159dfd0a31fa7817ed8888e027eb60ea6cd2d89982253e606253a6ff` |
| `summary.json` | `e8eeb77a91d095cb88a2f78c461eaa2a8561fac69bd3d057a047b424a0d1946d` |

Use the two host commands and `--report` below. Keep the submitted receipts for comparison first. The report needs the pinned trace processor at `docs/verification/T-014/local/trace_processor_shell.exe` or `SM_TRACE_PROCESSOR`, the original T-020 helpers and trace configuration, T-021 receipts, and the ignored T-021 `local/attempts.json` with each run's `attempt.json`, `fixture.json` and `replay.pftrace`. Keep the local inputs private. Check head 127 against the incoming warm-up interval and head 318 against closing commit 319. Verify that phone 1 remains excluded and compare per-row bounds, slow flags and winners. **Do not launch another replay.**

### Verification commands for Session B

Run from the repository root in PowerShell. The T-021 scripts are planned deliverables. Repeat the host suite at each red and green step. Preflight uses historical traces only. Use the Studio-visible phone for the focused course test. Run the full connected command on each selected emulator before its own capture command.

```powershell
$timingDir = 'docs/verification/T-021'
python -m unittest discover -s $timingDir -p 'test_*.py'
python "$timingDir/capture.py" --preflight
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.feature.classic.ClassicMeshCourseTest" --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python -m unittest discover -s docs/verification/T-020 -p 'test_*.py'
python "$timingDir/capture.py" --verify-build
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
python "$timingDir/capture.py" --capture --profile phone --studio-visible
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
python "$timingDir/capture.py" --capture --profile tablet --studio-visible
python "$timingDir/capture.py" --report
```

### Session A review and tests

- [x] Review the actual diff, four-slot ledger and evidence against P-021 and DD-035. Trace the first and last measured moves and check ambiguous tokens, clock bounds and strict-majority handling.
- [x] Independently rerun the T-021 and T-020 host suites using the commands above. Reproduce `--report` offline from saved inputs and compare the rows, counts, coverage and conclusions with Session B's preserved output. Document missing inputs or unavailable checks. The four-attempt limit applies across both sessions.
- [x] Send any implementation findings back to Session B for fixes and an updated report, then recheck the affected changes. After review and testing, write the dated worklog with both stages' results. Update the task, tracker and ISS-013. Full coverage can support a mixed or quiet result. Mark missing evidence partial.

## Definition of done

- [x] Host regressions, debug and release builds, JVM tests, lint with zero errors, release isolation and applicable connected checks pass. Account for the exact ISS-024 exception and opt-in skips separately.
- [ ] Both profiles have two distinct qualified runs on the same APK pair within four total attempts. No retries consume extra slots.
- [ ] All 768 transitions have verified deadlines, publication times, directly observed or defensibly bounded handoffs and matching presentations. All three durations reconcile. Missing coverage keeps this item open.
- [x] Reviewed per-move results and per-repeat summaries support the stated conclusions under DD-035. The tracker, issue and worklog link to reproducible evidence. T-020 performance acceptance remains open.

## Existing behaviour that must not change

- Preserve 240 ms ticks, single-loop scheduling without catch-up, swipe queue, lifecycle, scoring, wrap rules, interpolation and art. Reference remains the default and fallback under [DD-034](../decisions/DD-034-classic-canvas-mesh.md).
- Preserve earlier fixtures, collectors, results and device settings. Physical-phone testing stays paused.

## Files and lines that matter

| Path | Role |
|---|---|
| `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicMeshReplayTest.kt:35` and `ClassicMeshCourseTest.kt:9` in the same directory | Extend only the opt-in test path and its guards. Reuse `ClassicRendererReplayCourse.kt:50`. |
| `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt:114`, adjacent `GameInterval.kt:3`, `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicTrace.kt:58` | Read the interval, publication order and existing trace facts. |
| `docs/verification/T-020/compare.py:192`, `inspect_release.py`, `events.sql`, `frames.sql`, `trace.pbtxt` in that folder | Reuse helpers and query contracts. Earlier entry points write historical outputs, so keep those outputs isolated. |
| `docs/verification/T-021/` | Create `.gitignore` for `local/` and Python cache, `test_timing.py`, `timing.py`, `frames.sql`, `events.sql`, `test_capture.py`, `capture.py` and only if needed `trace.pbtxt`. |
| `docs/verification/T-021/findings.md` and adjacent `receipts/` | Record reproduction steps, conclusions and sanitized `preflight.json`, `build.json`, `phone-connected.json`, `tablet-connected.json`, `moves.csv` and `summary.json`. |
| This task, `docs/task-tracker.md`, [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and `docs/worklog/T-021-YYYY-MM-DD.md` | Session B reports here. Session A uses the [worklog template](../worklog/TEMPLATE-worklog.md) and records the actual implementation and review dates. |

## Reference

[P-021](P-021-classic-wrap-timing.md) · [DD-035](../decisions/DD-035-classic-wrap-timing.md) · [T-020 worklog](../worklog/T-020-2026-12-16.md) · [T-020 summary](../verification/T-020/receipts/summary.json). This diagnostic uses existing gameplay and artwork.

## Out of scope

Performance fixes, production code changes, switching defaults, more placements, physical devices, ordinary input acceptance, fixing ISS-024, speedup claims, publishing and later roadmap features.
