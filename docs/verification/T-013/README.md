# T-013 Vivo single-copy controls

[T-013](../../requirements/T-013-vivo-single-copy-comparison.md) measures four
fresh 11-cell Classic fixtures using the same translated starting shape.

| Evidence | Receipt |
| --- | --- |
| Approved fixture and paths | [P-013](../../requirements/P-013-vivo-single-copy-controls.md), [DD-024](../../decisions/DD-024-vivo-shared-fixture-shape.md) |
| App, companion, release, and source hashes | [APK identities](receipts/apk-identities.json), [build inputs](receipts/build-inputs.sha256) |
| Build, JVM tests, and lint | [Build log](receipts/build.log), [JVM rerun](receipts/jvm-rerun.log), [results](receipts/build-results.json) |
| Compiled isolation | [Hash-matched T-012 release inspection](../T-012/receipts/release-isolation.json), [T-013 companion inspection](receipts/companion-isolation.json) |
| API 34 original fixture rejection | [Instrument log](receipts/t013-api34-red/instrument.log), [attempt](receipts/t013-api34-red/attempt.json) |
| API 34 final pair and regressions | [Installed hashes](receipts/install-api34.log), [instrument log](receipts/native-affected.log), [both interior smoke checks](receipts/native-smoke.json) |
| Vivo device and tested APKs | [Device setup](receipts/device-vivo.json), [installed hashes](receipts/install-vivo.log) |
| Vivo collection and sample selection | [Attempt register](attempts.json), [selected replays](receipts/selection.json) |
| Findings | [Report](findings.md), [comparison data](receipts/vivo-comparison.json) |
| Prior evidence preservation | [Preflight hashes](receipts/preserved-artifacts.sha256), [final verification](receipts/preservation-final.json) |
| Independent verification | [Read-only review](review.md) |

## Tested APK pair

Use the [archived T-012 app APK](../T-012/local/apk/snake-math-t012-debug.apk)
with the [T-013 companion APK](local/apk/snake-math-t013-debug-test.apk).
Verify the SHA-256 values against the APK identity receipt and install both
with `adb -s <serial> install -r <apk>`. The device receipts verify the
installed APK hashes and `com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner`.

The build regenerated a debug APK with a different archive hash. Its ZIP
entry names and CRCs match the tested archive. The Android results apply to
the archived T-012 app. The generated release hash matches the archive covered
by the T-012 inspection. The only changed recorded build input is the
companion fixture.

## Reproduce the evidence

Follow the capture commands and budgets in
[T-013](../../requirements/T-013-vivo-single-copy-comparison.md). The raw
files are under `local/runner/local/<run-id>/`. This session used Python
3.12.7 and Trace Processor 59.1. The copied recorder and 17-second
configuration match their T-012 hashes. ADB Perfetto was used because
Studio Profiler controls were unavailable to the session.

Run [compare.sql](../T-012/compare.sql) and
[trace-health.sql](../T-012/trace-health.sql) with Trace Processor and
`--full-sort`. To reproduce the supplemental rows, append
[frame-audit.sql](frame-audit.sql) to a scratch copy of `compare.sql` before
running it. It verifies frame-token associations and finds the longest
associated main and RenderThread wait slices across the eligible gaps.

For qualification, match each fixture receipt and trace using run, case,
replay, session, and pre-move head ordinal. Require a valid path and lead-in,
the expected target copies on all target draws, and a displayed target and
following pose. Check trace health, complete frame associations and the
separate crossing control for each wrap replay. Order eligible replays by
capture and then by replay number. Compare the equal-sized prefix before
reading gap outcomes, using a minimum of three per case.
