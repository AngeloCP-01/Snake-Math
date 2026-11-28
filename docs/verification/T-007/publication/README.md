# T-007 publication verification

Date: 2026-11-28. Dev requested a final review of the fixes, then commit, push and
a PR against `main` if no actionable issues remained. Merge is not authorized.

## Final review

Reviewed the actual working-tree implementation against baseline
`e05b4b6f834a886db9b0ce9b98379bb128278ec5`, including all eight new production
files and four new test files. A committed-only diff would omit these then
untracked additions. The fetched `origin/main` still resolves to that baseline.

Two independent read-only contexts were each requested as `gpt-6.2-sol`/high,
with independently executed runtime identity unverified:

- **Specification: 0 actionable findings.** The new empty-queue test uses active
  UP with committed RIGHT on both profiles: DOWN is rejected, LEFT is queued,
  the active plan remains UP, then UP commits before LEFT is planned. P-007 and
  DD-015 now record separate task approval/completion accurately.
- **Standards: 0 actionable findings.** GAME_OVER's attempted heading/frozen body
  is documented. Descriptive fixture names and shared wrap fixtures preserve
  explicit expected coordinates independently of engine calculations. Pure
  domain boundaries and the owned read-only snapshot contract remain intact.

The previously accepted [ISS-010](../../../issues/ISS-010-classic-state-construction-contract.md)
remains non-blocking. This review does not require malformed external snapshot
validation or protection against deliberate unsafe collection casts.

## Fresh verification

Command, using the existing environment without toolchain changes:

```powershell
./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --rerun-tasks --max-workers=1 --no-daemon
```

- [Build log](build.log): **BUILD SUCCESSFUL**, 1m 56s, all 51 actionable tasks
  executed. APK assembly, actual JVM execution and lint completed.
- **38 JVM tests, 0 failures, 0 errors, 0 skipped**, across six suites; 32 tests
  belong to this engine/configuration slice. Existing follow-up XML receipts are
  indexed in [review follow-up](../review-followup/README.md).
- **Lint: 0 errors / 20 warnings**, matching the archived pre-engine baseline.
- [SHA-256 manifest](source-sha256.txt) records the 16 domain/test files in the
  checked core packages, including existing files. Publication checks compare
  these hashes before committing, and check staged paths, whitespace and links.

These are pure-engine/build checks. No device, emulator, Studio, rendering,
gesture or lifecycle acceptance is claimed. Inherited ISS-006/ISS-009 remain open.

## Publication status

Final review and verification are complete. Implementation commit
[`fba991e`](https://github.com/AngeloCP-01/Snake-Math/commit/fba991e) is pushed on
`feature/m2-classic-engine`. [PR #6](https://github.com/AngeloCP-01/Snake-Math/pull/6)
is open against `main`, following Dev's authorization. This publication-status
update changes records only; the verified engine/test source remains unchanged.
Merge remains with Dev.
