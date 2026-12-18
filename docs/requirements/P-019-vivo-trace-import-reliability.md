# P-019 Keep Vivo wrap traces usable — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-15 · **Status:** agreed on 2026-12-15 by Dev

Dev answered “yes” to the draft and the proposed six-minute Vivo test on 2026-12-15. [DD-033](../decisions/DD-033-vivo-trace-import-reliability.md) records the decision. Dev separately approved [T-019](T-019-vivo-trace-import-reliability.md) for a new Session B. Local Superpowers 7.1.0 brainstorming and writing-plans were available. The preferred planning profile is `sol-high`. The exact runtime model ID and reasoning effort are unverified.

## 1. Purpose, as I understand it

- **For whom** — Classic players on low-end phones who need to see the snake move predictably through a border turn.
- **Problem** — Dev saw repeated freezes during wraps on the Vivo Y04 and smaller pauses in the interior. The T-018 comparison lost usable trace coverage, leaving the whole-run difference of roughly 83 ms versus 50 ms at the 95th percentile insufficient to choose a fix.
- **Business value** — Use the traces already collected to qualify the measurement method before spending phone time on a full rerun or on a renderer change.
- **Sources** — Dev’s observation on 2026-12-15, the [fresh Vivo findings](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15), [the Vivo test decision](../decisions/DD-032-t018-vivo-diagnosis.md) and [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md).

## 2. Hypothesis

The pinned Perfetto processor treats certain Vivo low-memory daemon messages as malformed trace markers. An offline audit verified all 88 raw chunk hashes against their receipts. All 859 Systrace import errors in the 29 affected chunks matched plain-text `lmkd` messages by count in each chunk. All 88 chunks still contained renderer work markers and actual FrameTimeline rows. Perfetto’s Systrace importer reports a parse failure when it cannot read an Android print event as a trace marker. [Perfetto Systrace parser](https://raw.githubusercontent.com/google/perfetto/main/src/trace_processor/importers/systrace/systrace_parser.cc)

An offline probe made copies of two affected chunks and removed only the attributed messages. The error counts went from 228 and 2 to zero. Each chunk retained its renderer work, FrameTimeline rows and compared frame-join fields. A clean control stayed byte-identical. This supports repairing the import step. The cause of the gameplay freezes remains open. The first two-axis run also checked 217 moves, below T-018’s minimum of 224, so it still cannot qualify through reimport. [T-018 coverage](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15)

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Qualify a host-side import step using the 88 archived chunks, the pinned processor and targeted regression checks. Preserve the raw files and their hashes. | Exercise the fix on known clean and affected inputs before connecting a phone. |
| Generate a separate import copy only when each omitted print can be attributed to `lmkd` and recognized as plain-text diagnostic output. Record the source, timestamp and reason for each omission, with the raw message available in the original trace. | Allow reviewers to verify the change and still investigate memory pressure. |
| After the offline checks pass and phone time is approved, run two short reference probes on the Vivo at verified 60 Hz, one interior and one two-axis. Use the API 34-qualified APK pair and verify restoration. | Check whether the method works with fresh device data and on both route placements. |

| Out (later) | Why it can wait |
|---|---|
| Another eight-run matched series | It needs its own decision on duration, coverage and device time after the probe results are available. |
| Renderer optimization, artwork changes, gameplay changes or broader device claims | Choosing a fix requires a supported matched comparison. The conditional T-018 candidate budget is still unused. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Active Vivo time for capture-method qualification | Dev | Up to six minutes including setup and restoration. Reserve at least three minutes for restoration. | A phone visit needs its own allowance and must account for setup conditions. |
| Duration of each of the two probes | Approved task | Up to 40 seconds per placement, subject to the overall cap. | The probes need one complete 96-move lap on each route. Setup delays can consume the visit budget. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Start from verified archives and explain any remaining errors individually. | The existing capture already reproduces the parser failure. | Yes. The audit is read-only. |
| Keep the T-018 comparison verdict partial and retain its original receipts and coverage thresholds. | Working import alone cannot supply missing engine commits or prove a matched effect. | The verdict can be revisited with a freshly qualified matched series. |
| Require the original API 34-qualified APK pair and the Vivo setup and restoration checks. | A trace-import change can be evaluated with the same instrumented game and display conditions. | Yes. A later build can be qualified separately. |

## 6. Decisions that need business judgement (keep this short)

### D1. How should we keep the fresh Vivo trace usable?

| Option | What it costs / means |
|---|---|
| A. Preserve the capture, prepare an audited import copy and qualify it with a short Vivo visit. | Adds a small host-side step and a bounded device check. The raw memory-pressure messages stay available for later diagnosis. |
| B. Filter known text at capture time. | Requires verifying support on the phone and drops matched messages from the archived capture. Perfetto’s ftrace print filter evaluates ordered prefix rules. [Perfetto ftrace configuration](https://raw.githubusercontent.com/google/perfetto/main/protos/perfetto/config/ftrace/ftrace_config.proto) |
| C. Repeat the current eight-run series with shorter chunks. | Uses a longer visit and leaves the verified import failure mechanism in place. Seven-second chunks already contained the messages. |

**My recommendation** — Choose A with the six-minute limit. Establish the integrity of the import offline before using any new device time.

## 7. How we will know it works

- Account for every original import error in the archived batch. Reimport all affected chunks with zero attributed parser errors. Verify the raw hashes throughout and require clean chunks to remain byte-identical.
- Compare the normalized plan, commit, renderer-work, frame, presentation and scheduler evidence before and after import. Require the fields used by T-018 to agree wherever the original importer exposed them. Show with a focused regression that unknown parse errors, trace loss and depth failures still make their affected data ineligible. [Perfetto buffer and loss reporting](https://perfetto.dev/docs/concepts/buffers)
- Verify the matched phase check, 60 Hz mode, one full checked lap on both placements, complete work counts for eligible draws and usable presentation joins in both short Vivo probes. Report first-pass and reimport health separately for each. If neither fresh capture contains the known messages, record that live collection passed and that the affected-input check came from archived traces.
- Verify both original packages and display settings within the six-minute ceiling. Stop capture work before using the restoration reserve. Report the probes separately from T-018’s full-run acceptance criteria.

## 8. Risks and what I do not know yet

- A future system message might look similar or come from an unknown source. Remove a message only when the process and format checks agree and the result passes the trace integrity checks. Keep any unexplained failure visible.
- A fresh probe might miss a full lap or the phone might become unavailable during setup. Record the incomplete result and preserve the restoration reserve. A full run still needs at least 224 checked commits, 45 eligible seconds after lead-in and all 96 lap positions per comparator. [Coverage gates](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15)
- A clean import could reproduce the wrap slowdown, show later stalls unrelated to draw work or yield too few comparable frames. The probe qualifies collection. The matched series answers the performance question.
