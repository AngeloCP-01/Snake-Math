# T-014 implementation and measurement review

A read-only review completed on 2026-12-12 against T-014, DD-025 and DD-026 after the initial reviewer request hit a usage limit. The reviewer inspected the source and existing receipts. Device reruns, Gradle execution, staging and unrelated pending work were outside the review.

| Finding | Disposition |
| --- | --- |
| Unlocalized systrace parse failures limit time and pacing claims | Report the conservative subset alongside the broader metrics. Three of the five score-330 signatures and all three initial controlled 32-cell signatures are in chunks with zero reported systrace parse errors. |
| Static markers nested under moving draws omit the retained layer | Use trace-wide static markers across the capture chunks. All three retained runs have zero, including when limited to chunks with zero reported systrace parse errors. |
| A plan marker can be missing at a chunk boundary | Keep an unknown crossing stratum. Replay mode, length and presentation identity remain separate fields. |
| Longest upload duration can miss a shorter upload with greater gap overlap | Retain all uploads on the associated RenderThread frame and choose by actual overlap with the display gap. The three positive 32-cell associations survived reanalysis. |
| Debug override allowed a recognized mode with a missing or malformed run ID | Reproduced on API 34 and fixed by requiring a valid launch run ID. The patched pair passed four active checks and one expected opt-in skip. The measured Vivo pair remains separately archived. [Red](receipts/stale-launch-native-red.log), [green](receipts/stale-launch-native-green.log), [corrected APK identities](receipts/stale-launch-apk-identities.json) |

The first controlled 32-cell run also has unmatched final draws in chunks 03 and 22. The time beyond the last qualifying presentation in either chunk is uncovered and supplies no evidence about the length of the next gap.
