"""T-022 offline evidence and publication. The capture controller owns the ledger."""
from collections import Counter, defaultdict
import csv
import io
from itertools import pairwise
import json
import os
from pathlib import Path
from tempfile import TemporaryDirectory

import capture
import pacing

HERE = Path(__file__).resolve().parent
timing = capture.timing
fields = timing._fields
integer = timing._integer
require = capture.require


def analyze(attempt, folder, processor):
    folder = Path(folder)
    fixture = json.loads((folder / "fixture.json").read_bytes())
    events, frames = (timing.query(processor, folder / "replay.pftrace", HERE / (table + ".sql"),
                                   folder / (table + ".csv")) for table in ("events", "frames"))
    return analyze_evidence(attempt, fixture, events, frames)


def owner_events(fixture, events, course, result):
    first, close = fixture["firstHead"], fixture["closingHead"]
    run, session = fixture["runId"], fixture["session"]
    upids = {e["upid"] for e in events}
    require(len(upids) == 1 and None not in upids, "Missing or mixed owner process")
    result["upid"] = upids.pop()
    stream = iter(events)
    previous = -1

    def take(name, **facts):
        nonlocal previous
        event = next(stream, None)
        require(event is not None and event["name"].split()[0] == "SM." + name,
                f"Missing or out-of-order {name}")
        payload = fields(event["name"])
        require(payload == {k: str(v) for k, v in dict(s=session, **facts).items()}
                and previous <= event["ts"], f"Wrong identity, course or time in {name}")
        previous = event["ts"]
        return previous

    def boundary(label, head):
        return take("t022." + label, run=run, h=head, scene=fixture["scene"],
                    kind=fixture["kind"], profile=fixture["profile"])

    clock_start = boundary("clock-start", 31)
    plans, turns, commits = {}, {}, {}
    sequence = 0
    for head in range(31, close+1):
        move = course[head+1]
        direction = move["direction"]
        planned = dict(h=head, n=32, d=direction,
                       t=int(head > 31 and direction != course[head]["direction"]),
                       w=int(move["wrapX"] or move["wrapY"]), x=move["x"], y=move["y"])
        plans[head] = take("plan.facts", **planned)
        if head == first:
            result["startNs"] = boundary("start", head)
        if head == close:
            break
        receipt = fixture["moves"][head-31]
        require(receipt["incomingStartMs"] * 1_000_000 <= plans[head], "Plan predates owner interval")
        if turn := receipt.get("acceptedTurn"):
            sequence += 1
            take("swipe", i=sequence, run=run, d=turn)
            turns[head+1] = take("swipe.out", i=sequence, h=head, d=turn, n=32, q=0, o="queued", p=head+1)
        stamp = take("move.facts", **planned, r=head+1, tw=int(move["tailX"] or move["tailY"]))
        require(stamp > plans[head] and receipt["outgoingStartMs"] * 1_000_000 <= stamp,
                "Commit contradicts owner interval")
        commits[head+1] = stamp

    result["endNs"] = boundary("end", close)
    clock_end = boundary("clock-end", close)
    result["clockOffsetBoundsNs"] = timing.clock_offset_bounds(
        [fixture["clockStart"], fixture["clockEnd"]], [clock_start, clock_end])
    require(result["clockOffsetBoundsNs"] is not None, "Unverified owner clock")
    # The replay deliberately allows more ticks while draining the final drawings.
    trailing = list(stream)
    pauses = [event for event in trailing if event["name"] == f"SM.classic.pause s={session}"]
    require(len(pauses) == 1 and pauses[0]["ts"] > clock_end and pauses[0] == trailing[-1]
            and len(trailing) == 1 + 2 * (fixture["pauseHead"] - close)
            and all(clock_end <= event["ts"] <= pauses[0]["ts"] and
                    event["name"].startswith(("SM.move.facts ", "SM.plan.facts "))
                    and integer(fields(event["name"]), "s") == session for event in trailing[:-1]),
            "Missing or misplaced closing pause")
    result["pauseNs"] = pauses[0]["ts"]
    return plans, commits, turns


def pose_key(row, fixture, course, plans):
    identity, pose, work, marker = (fields(row.get(key)) for key in ("identity", "pose", "work", "scene"))
    mode, scene = fixture["mode"], fixture["scene"]
    require(identity == dict(run=fixture["runId"], mode=mode)
            and work.get("req") == work.get("eff") == mode, "Wrong frame run, renderer or fallback")
    n = {"D": 14, "E": 28}.get(scene, 0)
    visual = integer(marker, "ns")
    require(row.get("scene_id") is not None and marker.get("req") == marker.get("eff") == scene
            and integer(marker, "n") == n and integer(marker, "moving") == n * 3 // 7
            and visual is not None and visual >= 0 and (n or not visual),
            "Missing or inconsistent scene marker")
    head, copies, phase = integer(pose, "h"), integer(pose, "c"), integer(work, "f")
    require(head is not None and 31 <= head <= fixture["pauseHead"] and integer(pose, "s") == fixture["session"]
            and pose.get("e") == "1" and integer(pose, "n") == 32 and copies in (1, 2, 4)
            and integer(work, "c") == copies and phase is not None and 0 <= phase <= 1_000_000
            and row["board_ns"] > 0, "Missing or invalid running pose")
    if head in plans:
        direction = course[head+1]["direction"]
        turn = int(head > 31 and direction != course[head]["direction"])
        require(pose.get("d") == direction and integer(pose, "t") == turn
                and plans[head] <= row["draw_ts"], "Presented pose contradicts owner plan")
    submissions = [integer(marker, key) for key in ("shadows", "bases", "spots", "heads")]
    if scene == "A":
        require(integer(work, "p") > 0 and integer(work, "m") == integer(work, "t") == 0
                and integer(work, "h") == copies and integer(work, "s") > 0
                and submissions == [0]*4, "Wrong reference work")
    else:
        require(timing._mesh_pose(row) is not None and all(value > 0 for value in submissions)
                and (scene != "B" or submissions == [copies, copies, copies*integer(work, "s"), copies]),
                "Wrong mesh work")
    return head, phase, visual


def startup_anchor(resolved, start):
    # If the immediately preceding display repeated an earlier snake pose, the
    # changed-pose gap starts at its first appearance. Keep that left context.
    before = [(t, row) for row in resolved if not row["dropped"]
              for t in row["possible_presents"] if t <= start]
    require(before, "Missing startup presentation")
    previous = lower = None
    for stamp, row in sorted(before, key=lambda item: -item[0]):
        head = integer(fields(row.get("pose")), "h")
        phase = integer(fields(row.get("work")), "f")
        if None in (head, phase):
            if lower is None:
                lower = stamp
            break
        # At an interval boundary (h, 1.0) and (h+1, 0.0) have the same position.
        position = head*1_000_000 + phase
        if previous is not None and previous != position:
            break
        previous, lower = position, stamp
    return lower


def read_frames(fixture, rows, course, plans, result):
    start, end, pause = result["startNs"], result["endNs"], result["pauseNs"]
    first, close = fixture["firstHead"], fixture["closingHead"]
    counts = result["frameCounts"] = Counter(dropped=0, unmarked=0, ambiguous=0, unbound=0, repeats=0)
    errors = set()
    # A scene is an additional part of the identity beyond T-021's draw lineage.
    scenes = defaultdict(set)
    for row in rows:
        scenes[row.get("pose_id")].add(row.get("scene_id"))
    resolved = list(timing.resolve_frames(rows))
    tokens = Counter((r["upid"], r.get("app_token")) for r in resolved if r.get("app_id") is not None)
    lower = startup_anchor(resolved, start)
    statuses = {"Early Present", "On-time Present", "Late Present"}
    shown, draws, margins, draw_clock = [], [], [], []
    for row in resolved:
        presents, stamps = row["possible_presents"], row["possible_draws"]
        # Include pending presentations of measured drawings even past pause.
        relevant = (any(lower <= t < pause for t in presents + stamps)
                    or not (presents and stamps) and
                    any(lower <= (row.get(key) or -1) < pause for key in ("app_start", "app_end")))
        if not relevant:
            continue
        if row["upid"] != result["upid"]:
            errors.add("Mixed frame process")
            continue
        if row.get("app_id") is None:
            counts["unbound"] += 1
            errors.add("Unbound board draw")
            continue
        if not row.get("pose") or not stamps:
            counts["unmarked"] += 1
            errors.add("App frame without a board pose")
            continue
        linked = (row["unique"] and row.get("display_upid") is not None and row.get("display_token") is not None
                  and row.get("display_status") in statuses and row.get("app_status") in statuses)
        if (len(scenes[row["pose_id"]]) != 1 or row["candidate_count"] != 1
                or row.get("app_token") is None or tokens[row["upid"], row["app_token"]] != 1
                or not (row["dropped"] or linked)):
            counts["ambiguous"] += 1
            errors.add("Ambiguous or missing frame association")
            continue
        try:
            head, phase, visual = pose_key(row, fixture, course, plans)
        except (ValueError, TypeError) as exc:
            errors.add(str(exc) if isinstance(exc, ValueError) else "Incomplete frame facts")
            continue
        if first <= head < close:
            draws.append(row["board_ns"])
            draw_clock.append((row["draw_ts"], head, visual))
            if row.get("deadline") is not None and row.get("app_end") is not None:
                margins.append(row["deadline"] - row["app_end"])
        if row["dropped"]:
            counts["dropped"] += 1
            continue
        if row["presented"] >= lower:
            shown.append(dict(head=head, phase=phase, visual=visual, stamp=row["presented"],
                              appToken=row["app_token"], displayToken=row["display_token"],
                              pose=head*1_000_000+phase, layer=row["layer_name"], sf=row["display_upid"]))
    result["coverageErrors"].extend(sorted(errors))
    shown.sort(key=lambda f: f["stamp"])
    require(shown and shown[0]["stamp"] == lower and shown[-1]["stamp"] >= end,
            "Missing adjacent presentation")
    require(len({(f["layer"], f["sf"]) for f in shown}) == 1, "Mixed display or app layer")
    require(all(a["stamp"] < b["stamp"] and a["pose"] <= b["pose"] and a["visual"] <= b["visual"]
                for a, b in pairwise(shown)), "Ambiguous display order or backward pose")
    measured = [f for f in shown if first <= f["head"] < close]
    counts["intraTickAnimationChanges"] = sum(
        a["head"] == b["head"] and a["visual"] != b["visual"] for a, b in pairwise(measured))
    if fixture["scene"] in ("D", "E"):
        # A dropped drawing still proves the animation clock ran, even if nobody saw that phase.
        draw_clock.sort()
        require(all(t < u and before <= after for (t, _, before), (u, _, after) in pairwise(draw_clock)),
                "Ambiguous draw order or backward animation clock")
        counts["intraTickDrawAnimationChanges"] = sum(
            h == k and before < after for (_, h, before), (_, k, after) in pairwise(draw_clock))
        require(counts["intraTickDrawAnimationChanges"], "No independent animation drawn")
    counts["repeats"] = sum(a["pose"] == b["pose"] for a, b in pairwise(shown)
                            if a["stamp"] < end and b["stamp"] > start)
    require(not errors, "Incomplete frame evidence")
    return shown, draws, margins


def measure(attempt, fixture, events, frames, result):
    capture.check_fixture(attempt, fixture)
    require(attempt["kind"] == "timed" or attempt["kind"] == "qualify" and attempt["scene"] == "E",
            "Wrong experiment slot")
    course = timing._approved_course(fixture["columns"], 31)
    course[320] = course[32]
    health = result["health"] = {key: max((r[key] for r in frames), default=0)
                                 for key in ("loss", "import_errors", "import_notices", "depth_errors")}
    require(frames and all(r["boottime_verified"] == 1 for r in frames), "Missing BOOTTIME verification")
    require(not (health["loss"] or health["import_errors"] or health["depth_errors"]), "Trace loss or parse error")
    plans, commits, turns = owner_events(fixture, events, course, result)
    shown, draws, margins = read_frames(fixture, frames, course, plans, result)
    start, end = result["startNs"], result["endNs"]
    refresh = attempt["hardware"]["refreshNs"]
    stamps = [f["stamp"] for f in shown]
    poses = [f["pose"] for f in shown]
    gaps = [b-a for a, b in pairwise(stamps) if a < end and b > start]
    pose_gaps = pacing.pose_gaps_ns(stamps, poses, start, end)
    excess = pacing.excess_ns(stamps, start, end, refresh)
    result.update(activeNs=end-start, excessNs=excess, excessSecondsPerMinute=60*excess/(end-start),
                  startupPresentationNs=max(t for t in stamps if t <= start),
                  closingPresentationNs=next(t for t in stamps if t >= end))
    motion, ticks, delays, missed = [], [], [], []
    positive = {}
    for f in shown:
        if f["phase"] > 0:
            positive.setdefault(f["head"], f)
    first, close = fixture["firstHead"], fixture["closingHead"]
    for head in range(first, close):
        plan, frame = plans[head], positive.get(head)
        if frame is None:
            require(shown[-1]["head"] > head, "Pending motion without a later presentation")
            missed.append(head)
        motion.append(frame["stamp"]-plan if frame else None)
        ticks.append(commits[head+1]-commits[head])
        if head in turns:
            delays.append(plan-turns[head])
        result["moves"].append(dict(head=head, planNs=plan, tickNs=ticks[-1], motionNs=motion[-1],
                                    swipeToPlanNs=plan-turns[head] if head in turns else None,
                                    presentationNs=frame and frame["stamp"], appToken=frame and frame["appToken"],
                                    displayToken=frame and frame["displayToken"], phase=frame and frame["phase"],
                                    missed=frame is None))
    stats = dict(displayGaps=gaps, poseGaps=pose_gaps, tick=ticks, motion=[m for m in motion if m is not None],
                 swipeToPlan=delays, boardDraw=draws, deadlineMargin=margins)
    result["stats"] = {key: capture.legacy.timing_summary(values, refresh) for key, values in stats.items()}
    result["stats"]["deadlineMargin"]["minMs"] = min(margins)/1e6 if margins else None
    result["missedHeads"] = missed
    if attempt["kind"] == "timed":
        no_burst = all(m["outgoingStartMs"] - m["incomingStartMs"] >= 240 for m in fixture["moves"])
        result["absoluteTargets"] = pacing.absolute_targets(
            gaps, pose_gaps, ticks, motion, refresh, turns_ok=True, no_catch_up=no_burst)


def analyze_evidence(attempt, fixture, events, frames):
    result = dict(coverageErrors=[], moves=[])
    try:
        measure(attempt, fixture, events, frames, result)
    except ValueError as exc:
        result["coverageErrors"].append(str(exc))
    except (KeyError, TypeError, IndexError, AttributeError):
        result["coverageErrors"].append("Malformed replay evidence")
    if result["coverageErrors"]:
        result["moves"] = []
    return result


PUBLIC = (
    "runId", "profile", "repeat", "scene", "kind", "status", "coverageErrors", "traceSha256", "fixtureSha256",
    "frameCounts", "health", "clockOffsetBoundsNs", "startNs", "endNs", "pauseNs", "activeNs", "excessNs",
    "startupPresentationNs", "closingPresentationNs", "excessSecondsPerMinute", "missedHeads", "stats",
    "absoluteTargets",
)
COLUMNS = ("runId", "profile", "repeat", "scene", "head", "planNs", "tickNs", "swipeToPlanNs",
           "presentationNs", "appToken", "displayToken", "phase", "motionNs", "missed")


def public_run(row):
    public = {key: row[key] for key in PUBLIC if key in row}
    public["moveCount"] = len(row.get("moves", []))
    hardware = row.get("hardware", {})
    public["hardware"] = {k: hardware[k] for k in ("api", "size", "columns", "refreshNs", "refresh", "studioVisible")
                          if k in hardware}
    backend = hardware.get("backend", "").lower()
    public["hardware"]["graphics"] = ("software" if "swiftshader" in backend else
                                      "OpenGL ES translator" if "opengl es translator" in backend else
                                      "GLES" if "gles" in backend else "unknown")
    for field in ("inputs", "apk"):
        public[field] = {k: v for k, v in row.get(field, {}).items()
                         if k in ("trace.pbtxt", "qualify.pbtxt", "events.sql", "frames.sql", "processor",
                                  "pacing", "pacingAndroidTest") and capture.DIGEST.fullmatch(v)}
    return public


def changes(pair, runs):
    eligible = {run["scene"]: run for run in runs if not run["coverageErrors"] and
                (run["profile"], run["repeat"]) == (pair["profile"], pair["repeat"])}
    result = {}
    for src, dest in ("AC", "BC", "CD", "CE", "AD", "AE"):
        key = f"{src}→{dest}"
        result[key] = None
        if src in eligible and dest in eligible:
            a, b = eligible[src], eligible[dest]
            delta = dict(excessSecondsPerMinute=b["excessSecondsPerMinute"] - a["excessSecondsPerMinute"])
            for field in ("displayGaps", "poseGaps", "tick", "motion", "swipeToPlan", "boardDraw", "deadlineMargin"):
                old, new = (run["stats"][field]["p95Ms"] for run in (a, b))
                delta[field+"P95Ms"] = new-old if None not in (new, old) else None
            result[key] = delta
    return result


def verdict(value):
    return {None: "open", True: "pass", False: "fail"}[value]


def findings(summary):
    lines = [
        "# Classic frame pacing under animated loads", "",
        f"**{'Complete' if summary['complete'] else 'Partial'} timing evidence.** "
        f"{summary['measuredMoves']:,} of 3,840 timed transitions are covered. "
        f"The candidate verdict is **{verdict(summary['supportsCandidate'])}**.", "",
        "A uses the reference board. B uses the existing mesh. C skips invisible submissions. "
        "D and E add 14 and 28 objects to C. Each comparison uses one emulator and one repeat.", "",
        "## Qualification", "",
    ]
    for profile in ("phone", "tablet"):
        q = next((r for r in summary["qualifications"] if r["profile"] == profile), None)
        status = ("unrecorded" if not q else ", ".join(q["coverageErrors"]) or "passed")
        lines.append(f"- {profile} — {status}")
    lines += ["", "## Timed runs", "",
              "Excess counts the part of each display gap inside the active window after two refreshes plus "
              "0.1 ms. Display and snake gaps use full overlapping intervals. A blank motion latency denotes "
              "a confirmed miss. The motion percentiles cover observed progress only.", "",
              "| Profile | Repeat | Scene | Active s | Excess s | s/min | Within 1 / 2 refreshes / total | "
              "Repeated poses | Missed plans | Absolute |",
              "|---|---:|---|---:|---:|---:|---|---:|---:|---|"]
    valid = []
    for run in summary["runs"]:
        label = f"| {run['profile']} | {run['repeat']} | {run['scene']} |"
        if run["coverageErrors"]:
            lines.append(label + " — | — | — | — | — | — | " + ", ".join(run["coverageErrors"]) + " |")
            continue
        valid.append(run)
        d = run["stats"]["displayGaps"]
        lines.append(label + f" {run['activeNs']/1e9:.6f} | {run['excessNs']/1e9:.6f} | "
                     f"{run['excessSecondsPerMinute']:.6f} | {d['oneRefresh']} / {d['twoRefreshes']} / {d['count']} | "
                     f"{run['frameCounts']['repeats']} | {len(run['missedHeads'])} | "
                     f"{verdict(all(run['absoluteTargets'].values()))} |")

    def ms(value):
        return "—" if value is None else f"{value:.3f}"

    lines += ["", "## Timing by scene", "",
              "Values are p50 / p95 / worst in milliseconds. Margin is the expected app deadline minus actual "
              "app completion, where the expected frame is unique. Its worst value is the minimum. "
              "Board drawing measures CPU recording time and cannot establish GPU capacity.", "",
              "| Profile | Repeat | Scene | Display | Snake | Tick | Plan to motion | Accepted turn to plan | "
              "Board draw | Deadline margin |", "|---|---:|---|---|---|---|---|---|---|---|"]
    for run in valid:
        cells = []
        for field in ("displayGaps", "poseGaps", "tick", "motion", "swipeToPlan", "boardDraw", "deadlineMargin"):
            stat = run["stats"][field]
            worst = "minMs" if field == "deadlineMargin" else "maxMs"
            cells.append(" / ".join(ms(stat[key]) for key in ("p50Ms", "p95Ms", worst)))
        lines.append(f"| {run['profile']} | {run['repeat']} | {run['scene']} | " + " | ".join(cells) + " |")

    lines += ["", "## Matched comparisons", "",
              "The 100× target requires at least one second of A excess and a rate at most 1% of A "
              "for each of C, D and E. The absolute verdict requires all three scenes to meet every target. "
              "Changes subtract the first scene from the second. Negative values indicate less excess or time.", "",
              "| Profile | Repeat | 100× | Absolute | C | D | E |", "|---|---:|---|---|---|---|---|"]
    for p in summary["pairs"]:
        cells = [p["ratio"], p["absolute"]] + [p["absoluteByScene"].get(k) for k in "CDE"]
        lines.append(f"| {p['profile']} | {p['repeat']} | " + " | ".join(map(verdict, cells)) + " |")
    lines += ["", "| Profile | Repeat | Change | Excess s/min | Board p95 ms | Turn p95 ms | Motion p95 ms |",
              "|---|---:|---|---:|---:|---:|---:|"]
    for p in summary["pairs"]:
        for key, change in p["changes"].items():
            cells = ["—" if change is None else ms(change[field]) for field in
                     ("excessSecondsPerMinute", "boardDrawP95Ms", "swipeToPlanP95Ms", "motionP95Ms")]
            lines.append(f"| {p['profile']} | {p['repeat']} | {key} | " + " | ".join(cells) + " |")
    lines += ["", "The [summary](receipts/summary.json) records hashes, clock bounds, frame counts, failed "
              "targets and missed heads. The [transition table](receipts/moves.csv) includes covered timed runs only.",
              ""]
    return "\n".join(lines)


def replace_set(output, payloads):
    """Stage all new bytes and back up existing bytes before replacing any destination."""
    (output / "receipts").mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output) as temp:
        staging = Path(temp)
        prior, replaced = {}, []
        for path, data in payloads.items():
            (staging / path.name).write_bytes(data)
            if path.exists():
                prior[path] = staging / (path.name + ".previous")
                prior[path].write_bytes(path.read_bytes())
        try:
            for path in payloads:
                os.replace(staging / path.name, path)
                replaced.append(path)
        except OSError:
            for path in reversed(replaced):
                if path in prior:
                    os.replace(prior[path], path)
                else:
                    path.unlink()
            raise


def publish(results, output=HERE):
    output = Path(output)
    timed = [row for row in results if row["kind"] == "timed"]
    qualifications = [public_run(row) for row in results if row["kind"] == "qualify"]
    runs = [public_run(row) for row in timed]
    summary = pacing.compare_series(runs)
    for pair in summary["pairs"]:
        pair["changes"] = changes(pair, runs)
    moves = io.StringIO(newline="")
    writer = csv.DictWriter(moves, fieldnames=COLUMNS, lineterminator="\n", extrasaction="ignore")
    writer.writeheader()
    total = 0
    for row in timed:
        if not row["coverageErrors"]:
            require(len(row["moves"]) == 192, "Incomplete move table")
            for move in row["moves"]:
                writer.writerow(move | {key: row[key] for key in COLUMNS[:4]})
                total += 1
    if {q["profile"] for q in qualifications if not q["coverageErrors"]} != {"phone", "tablet"}:
        summary.update(complete=False, supportsCandidate=None)
    summary.update(qualifications=qualifications, runs=runs, measuredMoves=total)
    replace_set(output, {
        output / "receipts/moves.csv": moves.getvalue().encode(),
        output / "receipts/summary.json": (json.dumps(summary, indent=2, sort_keys=True, ensure_ascii=False,
                                                     allow_nan=False) + "\n").encode(),
        output / "findings.md": findings(summary).encode(),
    })
    return summary
