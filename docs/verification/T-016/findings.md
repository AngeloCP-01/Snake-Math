# T-016 findings on Vivo shading parity

**Skipping the combined moving ribbons on the copy translated by (0, −16) triggered a one-pixel change on the Vivo Y04.** The same pixel changed in all eight target pairs. Restoring that group alone recovered the exact reference, and removing the restoration brought the difference back. Each history reproduced the cycle twice. The underlying graphics mechanism remains unknown.

[Task](../../requirements/T-016-vivo-shading-parity.md) · [Evidence guide](README.md) · [Every attempt](attempts.json) · [Full Vivo index](receipts/Vivof0a3f12f56c0/index.md) · [Full API 34 index](receipts/ApiParity02/index.md)

## Original assertion

The [T-015 pair](../T-015/receipts/apk-identities.json) passed on [API 34](receipts/ApiArchive01/runner.log) and failed again on [Vivo](receipts/Vivof0a3f12f56c0/visibleShadingMatchesReferenceAcrossSeams.log) at 268 dp, ordinal 50, phase 0. The Vivo runner reported one test and one failure in 37.853 s. The archived assertion saved no images. The pixel and restoration results below come from the [qualified diagnostic pair](receipts/apk-identities.json) and compare modes within each device.

## Vivo target comparisons

[Diagnostic runner](receipts/Vivof0a3f12f56c0/diagnoseVisibleShadingParity.log) passed collection. [Verification](receipts/Vivof0a3f12f56c0/verified.json) found 410 unique draws for 410 captures, 250 comparisons, 660 verified PNGs and no invalid samples. The first differing pair followed ordinal 41 phase 1 at 268 dp. Both 94-pair lead-ins matched throughout, including [the preceding reference](receipts/Vivof0a3f12f56c0/boards/leadRC94R.png) and [candidate](receipts/Vivof0a3f12f56c0/boards/leadRC94C.png). Each target differed from its preceding control by 27,162 pixels. Within-mode controls were identical across orders. RC means reference first and CR means candidate first.

|History and order|Pair|Reference draw|Candidate draw|Changed pixels|First x, y, ARGB|Mask|
|---|---|---|---|---|---|---|
|Sequence RC|1|[190](receipts/Vivof0a3f12f56c0/boards/sequenceRC1R.png)|[191](receipts/Vivof0a3f12f56c0/boards/sequenceRC1C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff94.png)|
|Sequence RC|2|[192](receipts/Vivof0a3f12f56c0/boards/sequenceRC2R.png)|[193](receipts/Vivof0a3f12f56c0/boards/sequenceRC2C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff97.png)|
|Sequence CR|1|[384](receipts/Vivof0a3f12f56c0/boards/sequenceCR1R.png)|[383](receipts/Vivof0a3f12f56c0/boards/sequenceCR1C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff196.png)|
|Sequence CR|2|[386](receipts/Vivof0a3f12f56c0/boards/sequenceCR2R.png)|[385](receipts/Vivof0a3f12f56c0/boards/sequenceCR2C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff201.png)|
|Isolated RC|1|[397](receipts/Vivof0a3f12f56c0/boards/isolatedRC1R.png)|[398](receipts/Vivof0a3f12f56c0/boards/isolatedRC1C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff219.png)|
|Isolated RC|2|[399](receipts/Vivof0a3f12f56c0/boards/isolatedRC2R.png)|[400](receipts/Vivof0a3f12f56c0/boards/isolatedRC2C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff222.png)|
|Isolated CR|1|[403](receipts/Vivof0a3f12f56c0/boards/isolatedCR1R.png)|[402](receipts/Vivof0a3f12f56c0/boards/isolatedCR1C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff227.png)|
|Isolated CR|2|[405](receipts/Vivof0a3f12f56c0/boards/isolatedCR2R.png)|[404](receipts/Vivof0a3f12f56c0/boards/isolatedCR2C.png)|1|166, 51, FF457317 → FF4C7916|[Mask](receipts/Vivof0a3f12f56c0/boards/diff232.png)|

The inclusive difference bounds are (166, 51) to (166, 51) in the 503 × 653 board image. The pixel changed from ARGB `FF457317` to `FF4C7916`. [Independent PNG decoding](receipts/Vivof0a3f12f56c0/independent-pixels.json) verified the coordinates, both colors and the exact mask. All 34 target and intervention images hashed to one of these two boards.

## What changed during restoration

The 12 × 16 board shows the head moving from (0, 14) to (0, 15), the tail from (3, 0) to (3, 15), and the apple at (6, 8). Every normal reference submitted both groups on all four copies. Every normal candidate skipped both on (0, −16) and fixed only on (12, −16). Both (0, 0) and (12, 0) kept both groups. Fixed and moving path counts were 112 and 112 on reference, 56 and 84 on candidate, and 56 and 112 with only the triggering omission restored.

Each linked draw below is a candidate. Counts show differing pixels against the same history’s reference. After each individual intervention the baseline candidate returned exactly. All other masks and bounds were unchanged. [Per-copy records](receipts/Vivof0a3f12f56c0/boards/manifest.json) and [comparison masks](receipts/Vivof0a3f12f56c0/index.md) retain each test.

|History|Restoration|Restored draw|Changed pixels|Skip reinstated draw|Changed pixels|
|---|---|---|---|---|---|
|sequence|All copies|[387](receipts/Vivof0a3f12f56c0/boards/sequenceAll.png)|0|—|—|
|sequence|Fixed (0, −16)|[388](receipts/Vivof0a3f12f56c0/boards/sequenceGroup0Cycle1On.png)|1|[389](receipts/Vivof0a3f12f56c0/boards/sequenceGroup0Cycle1Off.png)|1|
|sequence|Moving (0, −16), cycle 1|[390](receipts/Vivof0a3f12f56c0/boards/sequenceGroup1Cycle1On.png)|0|[391](receipts/Vivof0a3f12f56c0/boards/sequenceGroup1Cycle1Off.png)|1|
|sequence|Moving (0, −16), cycle 2|[392](receipts/Vivof0a3f12f56c0/boards/sequenceGroup1Cycle2On.png)|0|[393](receipts/Vivof0a3f12f56c0/boards/sequenceGroup1Cycle2Off.png)|1|
|sequence|Fixed (12, −16)|[394](receipts/Vivof0a3f12f56c0/boards/sequenceGroup2Cycle1On.png)|1|[395](receipts/Vivof0a3f12f56c0/boards/sequenceGroup2Cycle1Off.png)|1|
|isolated|All copies|[406](receipts/Vivof0a3f12f56c0/boards/isolatedAll.png)|0|—|—|
|isolated|Fixed (0, −16)|[407](receipts/Vivof0a3f12f56c0/boards/isolatedGroup0Cycle1On.png)|1|[408](receipts/Vivof0a3f12f56c0/boards/isolatedGroup0Cycle1Off.png)|1|
|isolated|Moving (0, −16), cycle 1|[409](receipts/Vivof0a3f12f56c0/boards/isolatedGroup1Cycle1On.png)|0|[410](receipts/Vivof0a3f12f56c0/boards/isolatedGroup1Cycle1Off.png)|1|
|isolated|Moving (0, −16), cycle 2|[411](receipts/Vivof0a3f12f56c0/boards/isolatedGroup1Cycle2On.png)|0|[412](receipts/Vivof0a3f12f56c0/boards/isolatedGroup1Cycle2Off.png)|1|
|isolated|Fixed (12, −16)|[413](receipts/Vivof0a3f12f56c0/boards/isolatedGroup2Cycle1On.png)|1|[414](receipts/Vivof0a3f12f56c0/boards/isolatedGroup2Cycle1Off.png)|1|

The Vivo playable rectangle was (26.3125, 26.25) to (476.6875, 626.75) with 37.53125 pixels per cell. The changed pixel falls near the visible tail in cell (3, 0). On copy (0, −16), the head bounds end above the board at y ≈ −1.288 and the tail bounds end to its left at x ≈ −8.026. The neighboring (12, −16) copy carries the visible tail and always retained its moving group. These observations isolate a submission decision. They do not establish which part of graphics processing produced the difference. The intervention restores head and tail ribbons together. It cannot distinguish the two ends.

## API 34 controls

Dev confirmed visibility in Studio. [Qualification](receipts/api34-qualification.json) includes the archived pass, [15 active passes and one expected opt-in skip](receipts/ApiSuite02/runner.log), and the [opt-in run](receipts/ApiParity02/runner.log). [395 samples and 395 distinct draws](receipts/ApiParity02/verified.json) yielded no unexpected differences. The preceding pose differed by 87,334 pixels in every target comparison. The target skip pattern was the same as on Vivo. No natural mismatch qualified for a causal intervention here.

|History and order|Pair|Reference draw|Candidate draw|Changed pixels|First x, y, ARGB|Mask|
|---|---|---|---|---|---|---|
|Sequence RC|1|[190](receipts/ApiParity02/boards/sequenceRC1R.png)|[191](receipts/ApiParity02/boards/sequenceRC1C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff94.png)|
|Sequence RC|2|[192](receipts/ApiParity02/boards/sequenceRC2R.png)|[193](receipts/ApiParity02/boards/sequenceRC2C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff97.png)|
|Sequence CR|1|[384](receipts/ApiParity02/boards/sequenceCR1R.png)|[383](receipts/ApiParity02/boards/sequenceCR1C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff196.png)|
|Sequence CR|2|[386](receipts/ApiParity02/boards/sequenceCR2R.png)|[385](receipts/ApiParity02/boards/sequenceCR2C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff201.png)|
|Isolated RC|1|[388](receipts/ApiParity02/boards/isolatedRC1R.png)|[389](receipts/ApiParity02/boards/isolatedRC1C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff206.png)|
|Isolated RC|2|[390](receipts/ApiParity02/boards/isolatedRC2R.png)|[391](receipts/ApiParity02/boards/isolatedRC2C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff209.png)|
|Isolated CR|1|[394](receipts/ApiParity02/boards/isolatedCR1R.png)|[393](receipts/ApiParity02/boards/isolatedCR1C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff214.png)|
|Isolated CR|2|[396](receipts/ApiParity02/boards/isolatedCR2R.png)|[395](receipts/ApiParity02/boards/isolatedCR2C.png)|0|—|[Mask](receipts/ApiParity02/boards/diff219.png)|

A separate four-copy DOWN control restored the moving group on (12, 0). The fixed count stayed at 112 while moving paths changed from [84](receipts/ApiParity02/boards/control0.png) to [112](receipts/ApiParity02/boards/restore.png) and back to [84](receipts/ApiParity02/boards/reinstate.png), draws 398–400. All three images matched.

The superseded [first trial](receipts/ApiTrial01/index.md) lost its runner summary after 240 seconds. Its 87 ambiguous samples included three targets. [Candidate records](receipts/ApiTrial01/association-red.log) show the old board reacting to a new sample request. Reading the request with the composed board resolved this diagnostic issue on the [fresh attempt](receipts/ApiParity02/association-green.log). The superseded [suite](receipts/ApiSuite01/runner.log) also had a Compose forceRedraw timeout. Neither failure was counted as a pixel result. The trial’s archived input list is [here](receipts/ApiTrial01/build-inputs.sha256).

## Vivo timing and restoration

One attempt, [Vivof0a3f12f56c0](receipts/vivo-ledger.json), used **216.250 of 900 active seconds**. All times are cumulative from the first setup command. The initial app and companion matched T-015. The restored base APK hashes also matched those originals. The ledger includes package paths and both hashes after each switch. No uninstall or data clear occurred. The board files remain in the app’s run-specific files directory.

|Elapsed interval in seconds|Activity|
|---|---|
|0–0.984|Identify V2430, API 35, and verify initial packages|
|0.984–42.625|Run archived parity and record its failure|
|42.625–51.892|Install and verify the diagnostic pair|
|51.892–205.484|Collect and record the diagnostic result|
|205.484–207.267|Transfer only this run’s archive|
|207.267–216.250|Restore and verify both initial packages|

The 180-second restoration reserve remained intact when sampling ended. The host verified local files after device work ended. No additional device time was used.

## Decision boundary

The effect was stable across the sampled histories and mode orders. A matching draw record alone cannot prove presentation timing. These tests cover one pose and these builds. They establish neither a GPU cause nor a correction. [ISS-023](../../issues/ISS-023-vivo-visible-shading-pixel-parity.md) remains open. T-015 remains partial. Ordinary play and release stay on reference. No performance or production acceptance follows.
