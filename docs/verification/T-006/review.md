# T-006 read-only review and executor response

Date: 2026-11-28. Scope: the uncommitted T-006 source/tests against P-006 and T-006,
including DD-012–DD-014. No commit/push authorization was inferred. The commit-range
helper cannot represent an empty range; review used a package of tracked diffs and
new source/record files plus the actual files.

The first review context, requested as `gpt-6.2-astra`/high, hit a usage limit before
completing. It found malformed exact-label Unicode in the capture helper; the resource
label check reproduced failure then passed after explicit Python Unicode escapes.
A replacement context requested as `gpt-6.2-sol`/high completed the review. Model
requests are recorded; independently verified runtime model identities are unknown.
Neither reviewer changed source or ran Gradle/ADB. No re-review is requested after fixes.

## Findings

| Grade / finding | Executor response / evidence |
|---|---|
| Important: primary entry buttons lack visible keyboard focus | Native pixel comparison observed RED (`changed=0`); focus outline added inside unchanged bounds. Final suite GREEN, 52/52. [ISS-008](../../issues/ISS-008-entry-keyboard-focus.md) |
| Important: touch activation does not reliably establish keyboard input focus | Separate touch dismissal/full-copy coverage from keyboard activation, CLOSE and real Back-key input-focus checks. Wait for the relevant window to own focus. Actual TalkBack focus remains unverified |
| Minor label: missing within-card/tablet target separation assertions | Regraded as unfinished explicit T-006 verification scope; added actual title/score/info/action and cross-card bounds assertions. Final suite GREEN |
| Minor label: previews lack all selected levels and unavailable scores | Regraded as unfinished explicit T-006 preview scope; added Easy/Hard and unavailable phone/tablet previews. Final compilation passed |

The reviewer found no critical issue or confirmed regression in Home, Settings,
the fresh-process gate, parent selection ownership, same-turn PLAY, disposal guards,
or orphan/invalid recovery. This is code review, not a claim those native checks passed.

## Behaviors the reviewer set aside, and executor rulings

- Final connected, real 200%, saved-task and Studio evidence were still pending. They
  remain verification gates; do not turn review silence into a pass. Cost if wrong:
  unsupported acceptance/completion claim.
- Smaller-than-matrix windows and inherited physical/API/rotation coverage remain
  outside this bounded task and open in ISS-006. Cost if wrong: those environments
  have unverified behavior; no universal fit claim is made.
- Gameplay, persistence, other-screen redesign and toolchain migrations remain
  outside T-006. Cost if wrong: the app still has explicitly non-playable destinations.

No optional minor polish is deferred. Required preview/separation work is completed
within the existing task, not used to expand runtime product scope.

## Execution rulings

- Use an uncommitted working-tree review package because no T-006 commit is authorized.
  Cost if wrong: a new file might be missed; actual-file/status checks supplement the package.
- Replace the interrupted reviewer to complete the required first review. Cost: one
  replacement context; retain the first context's confirmed finding and test evidence.
- Complete explicit task preview/separation requirements despite the reviewer's Minor
  label. Cost: additional preview/test work without runtime product expansion.
