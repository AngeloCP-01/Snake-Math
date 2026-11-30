# T-010 final read-only review and dispositions

2026-11-30. One fresh-context reviewer requested `gpt-6.2-astra` / high under
Superpowers executing-plans 7.0.1's most-capable final reviewer requirement;
executed ID independently unverified. Implementation remained inline. Reviewer
read the actual uncommitted/untracked task, collector, tests and evidence; no
files, device state, index or branch were changed by the reviewer. Base/HEAD
`da46b2b17e457b8176c36effea35a84ade659570`; an empty commit-range diff was not
substituted for reviewing new files. Behaviors set aside: **none**.

**Reviewer verdict: “With fixes.”** Eight attempts respect limits; both controlled
windows have fresh movement, positive frame counts and matching application PIDs.
The render-boundary finding survives review. Neither a production correction nor
another device attempt is needed. Native counts were pending during review.

The implementer verified each finding against the code, wrote failure regressions
before corrections and resolved the findings in one pass. No second review or
profiling run was dispatched. [Review RED](collector-review-red.log): 21 tests,
4 assertion failures and 3 missing-helper errors. Initial [review GREEN](collector-review-green.log):
21/21 passed. Final explicit-loss/empty-channel coverage produced assertion
[RED](collector-loss-status-red.log); [final GREEN](collector-final-clock-green.log)
passes **22/22**. Initial earlier stub/missing-feature RED errors are retained and
are not misreported as assertion failures.

| Finding | Severity / disposition | Evidence |
|---|---|---|
| Failed archive reads could precede deletion of original fixture files | Important — fixed in new collector: list existing files, check copy byte size and exit before removing any | `test_archive_failure_preserves_original_before_any_removal` RED→GREEN |
| Foreground probe exceeded readiness budget and could pass on timed-out partial output | Important — remaining 30s readiness allowance now bounds focus, which must exit successfully | `test_timed_out_focus_with_partial_matching_text_cannot_signal_readiness` RED→GREEN |
| Fixture PNG could be stale/truncated; transition captures were unclassified | Important — fresh-start association independent of final JSON; complete chunk framing/CRC/IHDR/IDAT/IEND; transition labels independently classified | Freshness/PNG/transition regression tests RED→GREEN; [supplemental statuses](supplemental-status.json) validate retained originals offline |
| Loss detector missed central loss fields and confused historical kernel counters with current loss | Important — recognized overwrite/discard/corruption/reassembly/abort/sequence loss fields, kernel deltas, unknown unavailable channels | `test_trace_loss_channels_and_kernel_deltas_are_required` RED→GREEN; trace-analysis files regenerated from existing data, no new device case |
| Frame heading alone could validate empty/truncated/zero/different-process counters | Important — positive count, app PID, matching reset PID, jank, p50/p95 and histogram required; partial raw data preserved | `test_counter_pass_requires_positive_complete_values_and_same_pid` RED→GREEN; both actual controlled samples pass offline |
| “Most” app CPU on RenderThread overstated long playback | Reviewer Minor; implementer corrected because it affects the finding's accuracy — now “largest individual thread.” No prose test needed | Short RenderThread 73.6% / long 49.3% of identified app-thread CPU; inclusive wall-slice attribution unchanged |

No deferred minor remains. No application or historical harness correction was
spent. The additional closed-matrix guard independently went assertion
[RED](collector-closed-red.log) → [GREEN](collector-closed-green.log) before this
pass; closed ledgers refuse collection before spending an attempt.

The final added loss-status test also exposed a flaky test expectation: on this
Windows clock two immediate `monotonic()` reads may be equal, so a remaining
budget can legitimately still be 30s. The deadline test now supplies a deterministic
clock with five seconds consumed and asserts 25s remains. The first clock fake
omitted the marker-poll read and exhausted its values; that failed run is retained
in `collector-final-verified.log`. Both it and the earlier clock-resolution failure
in `collector-final-green.log` are superseded only by the separately named passing
final receipt, never overwritten. No production timing change was made.

Final product verification subsequently passed: [87 product passes / 2 opt-in
assumptions](native-counts.json), Gradle exit 0, 351.891s. Raw XML uses two
`failure` elements containing `org.junit.AssumptionViolatedException`; these are
the expected opt-in capture/measurement fixtures, not product assertion failures.
Original XML is preserved. No native suite was repeated for later Python/docs-only
corrections; no runtime source/APK changed.

**Workflow ruling:** Native PowerShell ledger replaced a Bash scratch helper
whose sandbox path mapping could not create its directory and looped on suffixes.
Only that helper's own exec session was interrupted. Cost if wrong: manual
bookkeeping could omit progress, so task/attempt/effort/verification records were
checked together. Generic skill commit/task-heading automation did not override
repository templates, existing dirty planning records or commit authorization.
