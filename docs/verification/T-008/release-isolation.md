# T-008 release isolation

The unsigned local release APK is inspected with `inspect_release.py`; it is not signed for distribution or published.

APK Analyzer (`cmdline-tools/latest/bin/apkanalyzer.bat`) is not installed. The installed SDK Build Tools 36.0.0 `aapt2.exe` supplies the compiled manifest and named resource table; the helper enumerates **defined** DEX class descriptors using the [AOSP DEX format](https://source.android.com/docs/core/runtime/dex-format). AAPT2 syntax was rechecked through Context7 against [official AAPT2 documentation](https://developer.android.com/tools/aapt2). The parser and raw outputs are kept here for review; it is an artifact-level fallback rather than a claim that APK Analyzer ran.

- [Compiled manifest](release/manifest.txt) — no inspection Activity or launch entry.
- [Defined project classes](release/defined-project-classes.txt) — no `com.acp.snakemath.debug.renderer` definitions.
- [Named resources](release/resources.txt) — no `string/inspection_*` resources.
- [APK inventory](release/apk-entries.txt) — no inspection/fixture assets.

Compose's own `id/inspection_slot_table_set` remains in the framework resource table. It is an ID, not a viewer string or fixture; an initial overbroad helper assertion was corrected to check the task's `string/inspection_*` contract.

Final full-build inspection passed on 2026-11-29 for SHA-256 `1ccd77dadf6e608062343cd81581a5ee890e06118e22b47f14f95ee4beba1ed2`, **12,298 defined classes**. All four exclusion assertions pass in the [machine summary](release/summary.json). The final build and full phone regression passed together in 5m 59s; see the [verification index](README.md).
