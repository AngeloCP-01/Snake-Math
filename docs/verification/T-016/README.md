# T-016 board parity diagnosis

[Task](../../requirements/T-016-vivo-shading-parity.md) · [Decision](../../decisions/DD-028-vivo-shading-parity.md) · [Findings](findings.md) · [Attempt register](attempts.json)

## Starting state

The [baseline](receipts/baseline.json) records 2,647 tracked and 1,723 non-ignored untracked files at ac44a7dd088e1546ea3b9fb935df0ed3cc75be51. The ignored local/baseline directory holds a byte-verified checkout.zip, a SHA-256 list, Git status, staged-entry listing and binary patch. Twenty tracked files were already modified. Nothing was staged. Git warned about the global ignore file and possible CRLF conversion of GameBoard.kt. All three T-015 archives, the input manifest and all 138 files matched before implementation.

## Reading a run

Each run has its own receipts directory. Open index.md for linked board captures, draw numbers, restored and skipped groups, and all comparisons. The manifest in boards/ contains SHA-256 hashes, requested samples and actual draw records. It is written by the companion after drawing. All PNGs were decoded and compared to their source ARGB pixels on the device. Only the game board node was captured.

- Sample names start with lead, sequence or isolated. RC means reference first, CR means candidate first. Only the target order changes. Pair number 1 or 2 precedes the mode letter R or C. Each sequence includes 94 preceding pairs across 252 and 268 dp. The isolated fixture starts at the target. Its previous-image check uses the saved distinct pose from the sequence.
- Positions and offsets are in cells. Bounds are left, top, right, bottom for middle, head and tail, before and after translation. The playable rectangle is in board pixels. The recorded scale on each copy is the float scale used by Canvas. Bit 1 selects fixed bands. Bit 2 selects both moving ends. Observed counts give copies, fixed paths and moving paths.
- Each difference uses the original Bitmap.sameAs result and a row-major ARGB comparison. The difference mask is transparent except for magenta pixels at changed coordinates. Bounds are inclusive. The first pixel gives x, y, signed 32-bit reference ARGB and candidate ARGB. A negative count marks an unsupported comparison. The host summary excludes expected changes from the preceding distinct pose from its differences list.
- A single matching draw is necessary for attribution. Association can still be uncertain at presentation time. Every candidate draw is retained. A stale capture matching either previous-mode PNG or ambiguous draw invalidates the sample. The host's verified.json takes precedence over provisional on-device outcomes.
- On a stable mismatch, the candidate restores all groups, then one omitted group at a time. Each successful individual restoration must recover reference and each reinstatement must recover the original candidate over two cycles. The independent API 34 plumbing check exercises a known four-copy DOWN skip even when the target matches. It establishes no causal effect.

## Reproduction

Use the task's Gradle and instrumentation commands on Studio-visible API 34. Verify each installed base APK by pm path and sha256sum before testing. Use the archived pair for the unchanged assertion first. Use the [diagnostic pair](receipts/apk-identities.json) for the affected suite and the opt-in test. For the separate API 34 restoration control, add `-e parityPlumbing true` alongside `-e parityRunId <fresh ID>`. Allow 600 seconds on this emulator. Retain any failed attempt and use a new alphanumeric ID on retry.

The local archives are ignored. The [input manifest](receipts/build-inputs.sha256) records 141 source and build inputs. Run the following checks from the repository root with Python 3.12. The release check uses Android SDK build tools 36.0.0. The host tests simulate ADB and never contact a phone.

```powershell
python docs/verification/T-016/inspect_release.py
python docs/verification/T-016/test_vivo.py
python docs/verification/T-016/verify_run.py ApiTrial01
```

For a fresh API 34 run, transfer only its folder using binary-safe subprocess output from `adb -s emulator-5554 exec-out run-as com.acp.snakemath tar -cf - -C files/t016 <runId>`. Save the tar under local/, create receipts/<runId>/ for the runner output and installed hashes, and pass the ID and tar path to verify_run.py. Passing just the ID rechecks an existing transfer.

## Vivo boundary

The Windows [device script](vivo.py) requires the exact API 34 qualification receipt, a single writer and the recorded Y04 serial and model. Do not launch a second investigation on the same authorization. The ledger starts before the first device command, carries elapsed time across attempts and leaves at least 180 of the 900 seconds for restoration. Only replacement installs are used. A differing initial pair requires a verified local backup before replacement. A missing package stops the attempt. After the bounded transfer the script restores the original state and rechecks both hashes before unpacking the local archive. Host-only analysis after the last device command is outside the device ledger.
