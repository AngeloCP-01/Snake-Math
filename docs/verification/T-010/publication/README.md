# T-010 publication

2026-11-30. After review and corrections, Dev explicitly requested “proceed with
the commit and push.” Authorization covers the reviewed T-010 proposal/task,
decision, diagnostic collector/tests, evidence, worklog, issue updates and tracker.
The preserved checkout is on `main`; no branch merge or PR is needed. No release
or additional profiling is implied.

## Fresh publication checks

- [Collector suite](collector/stderr): **38 tests pass**, 0.761s; bounded command
  exit 0, [command metadata](collector/command.json).
- [Artifact replay](artifact-replay/stdout): **1,338 originals unchanged**, eight
  attempts/six traces, both playback windows valid, both Home arrivals unknown;
  exit 0, [command metadata](artifact-replay/command.json).
- Final two-axis [re-review](../review-recheck.md): no outstanding standards/spec
  findings. Application/toolchain source diff remains empty. No native/build
  repetition for Python/docs-only publication; saved Android/JVM results retain
  their explicit historical/reuse qualifications.
- Packaging audit includes the lossless archives, excludes large raw trace
  originals, generated APKs, caches, signing keys and local configuration. Largest
  new file is below 12 MiB; no new file reaches 50 MiB. Existing original receipts
  are retained unchanged rather than regenerated for publication.
- The initial index normalized 732 hashed text artifacts under `core.autocrlf`.
  A scoped `.gitattributes` disables text conversion throughout this evidence
  directory; renormalization restores their original bytes without editing the
  working copies. [Index integrity](index-integrity.json) compares the actual
  staged Git blobs with all 1,338 original hashes before publication. This also
  preserves the collector/test source hashes used by the replay receipt.
- `origin/main` was fetched and matched local pre-publication HEAD
  `da46b2b17e457b8176c36effea35a84ade659570` (zero ahead/behind). Push uses the
  normal fast-forward path; no force push or workspace cleanup.

**Published:** task commit `5f41117` and evidence-byte preservation `deca1d5`
were pushed normally to `origin/main`; direct remote verification matched
`deca1d541db8551e4016cd7d88972e71b3b9fbf3`. The working tree was clean after
that push. [Publication state](publication-state.json) records both full hashes
and verification time. This receipt-only follow-up documents the verified push;
its own final commit/remote hash is reported separately.

T-010 remains a bounded diagnosis with no app/historical harness fix. Frame cost,
ANR/stall causes, historical Home arrival and existing acceptance gaps are not
closed by committing these records. The separate physical-device APK stays in
ignored build output.
