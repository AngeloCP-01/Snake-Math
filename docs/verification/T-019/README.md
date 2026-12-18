# T-019 Vivo trace import qualification

The [archive receipt](receipts/archive-import.json) covers 88 source traces from the registered T-018 Vivo series. The audited copies cleared all 859 attributed Systrace errors in 29 chunks. The other 59 used the original bytes. The differential checks preserved renderer event ancestry, draw and operation evidence, app and display presentation evidence, scheduler and thread-state evidence, and the clock and trace-health measurements used for eligibility. The first two-axis replay checked 217 moves. The T-018 comparison still requires 224 checked moves per run. [T-018 findings](../T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15)

The importer compares the original trace timestamps, emitting TIDs and exact message bytes against the pinned processor’s print attribution. It accepts six reviewed low-memory daemon message forms. Each copy has an audit with the source and copy hashes and an entry per omission. The source trace retains the original messages. Trace loss, unknown parse errors and depth-boundary exclusions follow the analysis health rules. [T-019](../../requirements/T-019-vivo-trace-import-reliability.md) · [Perfetto v59.1 ftrace event schema](https://github.com/google/perfetto/blob/1e9c61e9844affd7dccd3d42d9ea9f3a3d10cf6d/protos/perfetto/trace/ftrace/ftrace_event.proto)

## Host verification

Run from the repository root with Python 3. The local proof directories contain the trace copies, per-chunk audits and replay analysis.

```powershell
$verifier = 'docs/verification/T-018'
python -B -m unittest discover -s $verifier -p 'test_*.py'
python "$verifier/trace_import.py" archive --out "$verifier/local/t019/archive"
```

The archive command publishes a new output directory on success. For an independent archive check, choose a fresh output directory. The Vivo writer validates the proof at `local/t019/archive/archive-import.json` against the registered series, APKs, source hashes and pinned processor.

## Vivo probe

The host checks passed. The bound Vivo had no ADB connection when checked on December 16, so the physical visit has used zero active seconds. [Probe status](receipts/probe-summary.json)

Connect the bound Vivo Y04 over USB and keep it awake at 60 Hz. The writer registers a 40-second interior replay and a 40-second two-axis replay. It reserves at least 180 of the 360 active seconds for verified restoration of both original APKs and both display settings. The shared Vivo lock protects the device, and the T-019 register and ledger are under `local/t019/`.

```powershell
python "$verifier/samsung.py" --visit 1 --device vivo --vivo-import-probe
python "$verifier/trace_import.py" probe --out "$verifier/local/t019/probe"
```

If the writer reports pending restoration, rerun the same writer command with the original ledger, register and phone binding. Recovery uses the original allowance and restores the original state. Run probe analysis after the ledger verifies restoration. It scores the checked laps, complete operation counts and joined presentations for both routes.
