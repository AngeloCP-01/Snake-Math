# T-019 Qualify the Vivo trace import for Classic wrap diagnosis

**Owner:** Dev with Codex · **Created:** 2026-12-15 · **Source:** [P-019](P-019-vivo-trace-import-reliability.md), agreed by Dev on 2026-12-15, and [DD-033](../decisions/DD-033-vivo-trace-import-reliability.md).

**Status:** Approved on 2026-12-15 by Dev. After agreeing to P-019, Dev replied “proceed” when asked to approve T-019 as written for a new Session B, with the six-minute Vivo visit and the execution approach below.

**Complexity and routing** — Complex. Binary trace integrity, Perfetto frame attribution and time-limited physical recovery interact. Recommend `sol-high` with inline TDD in Session B. Use local Superpowers 7.1.0 `executing-plans`, `test-driven-development` and `verification-before-completion`, plus `systematic-debugging` for failures. Local skills are under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. Confirm the supported execution profile at handoff. The exact Session A runtime ID and effort are unverified.

**Session B outcome (2026-12-16)** ? Offline qualification and all 61 host tests passed. The bound Vivo was absent from ADB, so the physical visit remains pending with all 360 active seconds available. [Verification](../verification/T-019/README.md) ? [Worklog](../worklog/T-019-2026-12-16.md)

**Session B handoff** — Start with Step 1 on the pending `feature/t018-classic-wrap-responsiveness` checkout at `87ce82c`. Use the [fresh Vivo series register](../verification/T-018/receipts/visit-1/vivo-retry/series.json) and the [exact API 34-qualified APK identities](../verification/T-018/receipts/visit-1/qualification.json). Follow the [verification commands](#verification-commands). Run the offline checks before the approved Vivo visit under [DD-033](../decisions/DD-033-vivo-trace-import-reliability.md). [DD-032](../decisions/DD-032-t018-vivo-diagnosis.md) and [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) describe the original diagnosis and remaining trace limits.

## Requirement

Qualify an audited host-side Perfetto import step that makes Vivo capture data usable for a later Classic wrap comparison. Preserve source traces, preserve the evidence used to compare routes and verify fresh reference collection and restoration within the approved six-minute Vivo visit.

## Steps

### 1. Reestablish the archived baseline

- [x] Inspect the pending `feature/t018-classic-wrap-responsiveness` checkout, including existing changes and the Gradle build files. Record branch, HEAD and status in the worklog. Retain the current checkout, pending changes, prior ledgers and receipts. Use the [fresh Vivo series register](../verification/T-018/receipts/visit-1/vivo-retry/series.json) as the input list. Reuse `verify_capture(folder, pair, expected)`, `check_replay` and the [qualified API 34 pair](../verification/T-018/receipts/visit-1/qualification.json) to authenticate run identities, fixtures and all 88 chunk hashes. Verify the local executable against `analyze.PROCESSOR_HASH` (`3acc5aca1c764541033a82ba3bb0a47524b5c3c0aa194eea8d9a7b0cdb346bdc`). Keep working outputs under `docs/verification/T-018/local/t019/`.

### 2. Qualify the import copy offline

- [x] Add `test_trace_import.py` with failing cases for a recognized daemon diagnostic mixed with valid ATrace markers, the same text from another process, unknown or ambiguous `lmkd` text, a clean byte-identical input, a malformed or truncated packet and a mismatch between parser errors and attributed prints. Assert that only the expected record is removed, the original hash stays fixed and failing cases yield no qualified copy. Capture red output before implementing.
- [x] Add `trace_import.py` and `trace_import.sql`. Implement `qualify_chunk(processor: Path, source: Path, expected_sha256: str, output_dir: Path) -> Path`. Return the source path for a clean input and the verified import-copy path for an affected input. Raise a descriptive error if evidence is incomplete or cannot be preserved. The SQL must get original health and `ftrace_event` print provenance joined to thread and process, using original timestamp, emitting TID and exact message bytes. Match packet records to their queried attribution before omission. Require the exact `/system/bin/lmkd` process and a reviewed set of plain-text diagnostic forms established from the archive. Preserve valid ATrace records from all processes and refuse unknown formats or ambiguous matches. Follow the pinned Perfetto schema for the `Trace` → `TracePacket` → `FtraceEventBundle` → `FtraceEvent.print` path. Preserve all other records and metadata. Keep the original read-only and stage the derivative separately. Publish it only after checks pass. Write an audit with original and derived hashes, event counts, source, timestamp and reason for each omission, and the processor identity. Keep raw messages available in the unchanged source trace. [Perfetto ftrace event access](https://github.com/google/perfetto/blob/main/docs/getting-started/ftrace.md) · [Systrace parser](https://github.com/google/perfetto/blob/main/src/trace_processor/importers/systrace/systrace_parser.h)
- [x] Add differential checks to `qualify_chunk`. Run existing `frames.sql`, `events.sql` and health SQL on the raw input and candidate copy. Compare normalized event identity and parent linkage, plan and commit facts, draw and operation records, app and display tokens, timing and wait fields, BOOTTIME and health. Compare raw FrameTimeline, scheduler and thread-state evidence using stable process, thread and time fields rather than processor-assigned row IDs. Require only the attributed parse count to go to zero. Keep original `lmkd` print tallies as source diagnostics. Fail if other import errors or health problems worsen or if any required evidence differs. Add tests for a moved presentation, changed wait value and altered loss or depth evidence. Also exercise the existing analysis health gates with unknown Systrace errors, true loss and both known-boundary and unbounded depth errors. An eligible pre-depth-boundary portion follows the existing rule, and affected data remains ineligible.
- [x] Implement `trace_import.py archive --out <directory>` using the registered T-018 inputs. Require all 88 original hashes to match before and after processing, all 859 attributed errors in 29 chunks to clear and all 59 clean chunks to use their original bytes. Include a compact summary with one row per input, accepted status and hashes. Check that original receipts are unchanged and that the first two-axis run is still below 224 checked moves. Use this report as the required offline input to Step 3. If this gate fails, report the specific chunk and stop before the device visit.

### 3. Qualify two fresh Vivo captures within 360 active seconds

- [x] Add failing regressions in `test_samsung.py`, `test_targets.py` and `test_analysis.py` for the dedicated probe profile. Assert exact Vivo binding, distinct run IDs and ledger, the two 40-second routes in order, hard cap and restoration reserve, and rejection of a missing offline pass, changed APKs, wrong device or role, and a second capture that cannot fit. Exercise recovery after a capture interruption using the same ledger and original state. Assert the existing qualification and eight-run diagnosis paths retain their prior validation and outputs.
- [x] Add `samsung.py --visit 1 --device vivo --vivo-import-probe` using the existing device writer, shared lock, qualified APK checks, phase check and recovery. Before changing the phone, check the archive pass against the registered series and pinned processor, and verify that the earlier Vivo visit has no pending restoration. Register exactly two `reference`/`replay` rows using role `import-probe`, capture pass `1`, and IDs `T019-<12 hex digits>-1` and `T019-<12 hex digits>-2`. Slot 1 is `inside` and slot 2 is `wrap_xy`, with 40 seconds each and existing seven-second maximum trace chunks. Extend `capture.py` and `analyze.verify_capture` for that exact profile and leave the eight 80-second diagnosis slots and API 34 paths as they are. Keep the T-019 ledger and register separate under `local/t019/`, and retain the existing capture storage path for new run IDs. Reuse the same physical writer lock and original package and display verification. Require the Vivo awake before setup and before the phase check, and 60 Hz before capture. Reject `--retry-series` and `--limit` in probe mode. The fixed allowance and two slots are recorded in the ledger.
- [ ] Charge a maximum of 360 active seconds including restoration. Reserve at least 180 seconds, or more if the existing install-time calculation requires it. Before arming capture, require 66 seconds per remaining slot, including instrumentation startup and transfer. Budget the phase check from the remaining time after that reserve. Keep the cutoff on device operations and close recorders before restoring. At the previous 44.63-second phase completion, two slots would need 132 more seconds under the 180-second capture cutoff. If setup or capture runs late, stop, restore and report which slots completed. Resume interrupted recovery only with the original ledger and charge elapsed time to that ledger. Verify both original package hashes and the original `peak_refresh_rate` and `screen_off_timeout` settings. [Previous Vivo ledger](../verification/T-018/receipts/vivo-retry-ledger.json)
- [ ] After offline verification and separate T-019 approval, run the writer once with the approved phone allowance. Analyze after restoration with `trace_import.py probe --out <directory>`. Use `verify_capture`, `check_replay` and T-018 frame and operation checks on each registered run. Allow `analyze_run` to receive explicitly qualified trace paths and a separate output directory for this analysis, with the existing defaults on all current entry points. Require at least one engine-checked 96-move lap per route, zero missing work counts for eligible draws and at least one usable joined app/display presentation tied to a verified replay position on each route. Record coverage, phases, copy counts and raw and derived health separately. Use a probe result separate from T-018’s diagnosis verdict. If no known message appears live, record that clean fresh collection passed and that archived captures exercised importer recovery.

### 4. Close the evidence record

- [ ] Rerun the full T-018 host suite, check source and receipt hashes, and run `git diff --check`. Add a T-019 verification README and sanitized archive and probe receipts. Use the worklog template and record actual model/profile evidence, stages, elapsed time, restoration and outstanding checks. Update the tracker and ISS-022 with the result. Leave T-018 partial and keep its conditional optimization gate. If the probe is incomplete, identify the failed condition and leave the corresponding acceptance boxes unchecked.

### Verification commands

Run from the repository root using the Python 3 interpreter available in the execution environment. The commands run host regressions, qualify archived traces, then capture and analyze the two short probes. Run the physical writer only after offline qualification and approval. Run the final probe analysis after restoration.

```powershell
$verify = 'docs/verification/T-018'
python -m unittest discover -s $verify -p 'test_*.py'
python "$verify/trace_import.py" archive --out "$verify/local/t019/archive"
python "$verify/samsung.py" --visit 1 --device vivo --vivo-import-probe
python "$verify/trace_import.py" probe --out "$verify/local/t019/probe"
git diff --check
```

If the Windows `python` shim has no selected version, use the verified Python 3.13 interpreter under `C:/Users/ThinkPad/AppData/Local/Programs/Python/Python313/python.exe` when present. Archive success means all 88 inputs are accounted for and every proof check passes. Probe success means both registered routes pass their capture checks and the ledger records verified restoration at or below 360 seconds. APK qualification is verified from receipts and hashes because these changes run entirely on the host.

### Review focus

- A valid ATrace record from `lmkd`, daemon text from another emitter and malformed input each retain the original record. Step 2 tests attribution and marker recognition.
- Duplicate timestamps, reused process IDs or mismatched message bytes cannot prove a unique omission. Step 2 tests ambiguity and parser-count mismatch.
- A change to app/display timing, a scheduler wait, loss or the depth boundary makes an import copy ineligible. Step 2 compares normalized facts and tests both bounded and unbounded depth failures.
- Stale or incorrect APK, device, role or registration cannot arm either slot. Step 3 tests identity and prior offline acceptance.
- A late slot or interrupted capture preserves the restoration reserve and charges recovery to the same ledger. Step 3 tests admission and recovery.

## Definition of done

- [x] Regression evidence shows specific failing cases before the implementation and a passing full host test suite after it.
- [x] The archived audit covers 88 verified raw inputs, clears 859 attributed failures in 29 chunks, keeps 59 clean chunks byte-identical and preserves the compared renderer, frame, scheduler and health facts. Unexplained errors, trace loss and depth failures continue to exclude affected data.
- [ ] The Vivo confirms the exact API 34-qualified pair, awake setup, 60 Hz and the matched phase check. Each of `inside` and `wrap_xy` completes a checked lap, has complete operation counts on eligible draws and has a usable presentation join.
- [ ] The ledger verifies both original package hashes and both original display settings within 360 active seconds, with at least 180 seconds reserved for restoration. The probe report distinguishes fresh affected-input coverage from clean fresh capture when applicable.
- [x] The worklog, tracker, issue and receipts show actual checks, remaining gaps and a separate decision point before a complete matched series.

## Existing behaviour that must not change

- Preserve runtime game logic, input, render assets, trace acquisition configuration and the original APKs. Preserve the interrupted-run recovery and protected reference-only physical writer paths.
- Preserve T-018 raw captures, original receipts and compare behavior. Keep the full coverage gate of at least 224 checked commits, 45 eligible seconds after lead-in and all 96 matched lap positions per comparator, along with its existing phase and operation gates.
- Keep Vivo and Samsung diagnosis ledgers and the conditional 40-minute candidate allowance under DD-032 separate from T-019 device time.

## Files and lines that matter

- `docs/verification/T-018/trace_import.py`, `trace_import.sql`, `test_trace_import.py` — new audited import and archive/probe commands with regressions.
- `docs/verification/T-018/analyze.py:97`, `analyze.py:362`, `capture.py:51`, `samsung.py:271` — existing identity, analysis, capture and device writer integration. Extend `test_analysis.py`, `test_targets.py` and `test_samsung.py` in that directory.
- `docs/verification/T-018/events.sql`, `frames.sql`, `docs/verification/T-012/trace-health.sql`, `docs/verification/T-015/vivo-trace.pbtxt` — existing query and capture inputs. Reuse them for verification.
- `docs/verification/T-019/README.md`, `docs/verification/T-019/receipts/archive-import.json`, `probe-series.json`, `probe-summary.json` and `vivo-probe-ledger.json` — new instructions and sanitized outcome records.
- `docs/task-tracker.md`, `docs/issues/ISS-022-vivo-trace-slice-depth.md`, `docs/worklog/T-019-YYYY-MM-DD.md` — report the actual outcome and next handoff.

## Reference

[Approved proposal](P-019-vivo-trace-import-reliability.md) · [DD-033](../decisions/DD-033-vivo-trace-import-reliability.md) · [DD-032](../decisions/DD-032-t018-vivo-diagnosis.md) · [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) · [T-018 findings](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15) · [API 34 qualification](../verification/T-018/receipts/visit-1/qualification.json).

## Out of scope

- Another eight-run matched diagnosis, a repeat probe visit, a candidate change or new device coverage.
- Runtime Android changes, replacing the pinned processor or filtering Vivo print messages before archiving.
- Reclassifying the completed T-018 verdict or using short-probe results as proof of the freeze cause.
