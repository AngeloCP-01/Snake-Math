# T-009 implementation-session final read-only review

One reviewer context requested `gpt-6.2-astra`/high. It inspected the tracked diff and all 19 new app files listed in the working review brief. Its exact executed identity is independently unverified. It reported the first finding, hit a usage limit, then resumed after Dev said Continue and the reset time passed. These are turns in the same contributing review context, not separate user sessions.

No Critical finding. The reviewer identified these Important items:

1. READY-only hint removal moved/resized the board while a held gesture retained its old local origin. Tablet captures showed a 35px frame shift against a 32px threshold. The production-route regression reproduced a 61px phone shift: [RED](board-origin-red.log). The hint now retains its layout allocation while hidden. The real held-contact/bounds regression passes in [13-case GREEN](review-fix-green.log) and the [complete phone suite](final-phone-after-review.log).
2. The overlay parent consumed pointer changes while its scrollable card waited for touch slop. A slow physical drag from card text could not reveal HOME: [RED](overlay-scroll-red-bounded.log). The input-blocking scrim is now a sibling behind the card. Physical scrolling passes in the same 13-case GREEN, complete phone suite and final 200% phone/tablet layout checks.
3. Native acceptance lacked pixel assertions against the route's first-heading/new-interval draw and system Back from each terminal phase. New tests compare real board pixels against the trusted stateless renderer at literal 0.05/0.1 phases and exercise terminal Back exactly once. Both draw mutations fail the pixel checks: [intentional RED](frame-guards-red.log). [Matching hashes](frame-mutation-restoration.json) prove production source restoration. The restored assertions pass; the reviewer found no corresponding owner-publication or terminal-Back implementation defect.

The single fix pass also caught required gameplay instructions disappearing at 200% phone text: [RED](phone-200-copy-red.log). Required rules now remain visible, using compact typography when needed. [Final phone 200%](final-phone-200.log) passes 38 product tests plus one opt-in assumption; [post-fix tablet layout](final-tablet-compact-layout.log) passes all four cases. No engine or renderer visual rule changed.

Minor, deferred: `measure_frames.py` takes its PNG after instrumentation closes the fixture Activity. Timing is sampled during playback, but that PNG may show another screen. Keep it labeled as an after-instrumentation capture; pull `files/t009/measurement.png` separately for the actual paused fixture. No timing claim relies on the misleading PNG.

Strengths: atomic engine/history/interval publication; deterministic 90/240ms freeze and 150ms remainder tests; delayed-wake and stale-command checks; entry-scoped Classic owner with preserved MDAS navigation.

## Behaviors the reviewer declined to judge

- Dev's native appearance acceptance: Dev explicitly answered **“Accept appearance” on 2026-11-30**, covering linked phone/tablet captures including Pause/results. This settles appearance only.
- API23 compatibility and physical/release frame performance: require those hosts/builds; available emulator evidence cannot establish them.
- Final process/performance receipts: four saved-task cases pass with retained tasks/new PIDs/Home/Easy; frame collection and its failures are indexed separately. A focus ANR remains open in ISS-015. Test success is not ANR resolution or smoothness acceptance.

The single fix pass is verified by RED→GREEN regressions, 91 passing JVM tests, successful assembly/lint and the complete post-review phone suite (85 passing product tests, two opt-in assumptions). Later compact-copy changes have their own affected native checks. No second reviewer was dispatched. API23 and physical/release performance remain unverified, with the cost of retaining incomplete compatibility/performance acceptance.
