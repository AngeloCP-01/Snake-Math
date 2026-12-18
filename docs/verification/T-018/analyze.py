"""Match replay facts by lap position and preserve unmatched presentation exposure."""

import argparse
from bisect import bisect_right
from collections import Counter, defaultdict
import csv
import json
import os
from pathlib import Path
import subprocess

from compare import distribution, position_statistics
from inspect_release import HERE, checked_identity, sha, visit_folder, write
from verify_run import SAMSUNG, TARGETS, TARGETS_BY_ALIAS, check_replay, heading, position, require

AXIS_CROSSINGS = {"x": {24: "RIGHT", 72: "LEFT"}, "y": {48: "DOWN", 96: "UP"}}
ROUTE_AXES = {"inside": (), "wrap_x": ("x",), "wrap_y": ("y",), "wrap_xy": ("x", "y")}
POSITIONS = set(range(1, 97))
PROCESSOR_HASH = "3acc5aca1c764541033a82ba3bb0a47524b5c3c0aa194eea8d9a7b0cdb346bdc"
WORK_KEYS = {"s", "d", "h", "hd", "sh", "b", "r", "sp", "hp", "su"}


def phases(route, move):
    answer = {}
    for axis in ROUTE_AXES[route]:
        for crossing, direction in AXIS_CROSSINGS[axis].items():
            age = (move - crossing) % 96
            phase = (
                "approach" if age == 95 else "crossing" if age == 0 else
                "body" if age <= 30 else "tail_exit" if age == 31 else
                "recovery" if age == 32 else None
            )
            if phase is not None:
                answer[axis] = (direction, phase)
    return answer


def identify_move(route, initial_head, session, facts):
    require(facts.get("session") in (None, session), "Trace replay session contradicted the receipt")
    head = facts.get("head")
    if head is None:
        return None
    require(type(head) is int and head >= initial_head, "Trace head ordinal predates the replay")
    move = 1 + (head - initial_head) % 96
    expected = dict(
        session=session, length=32, direction=heading(move), turn=heading(move) != heading(move - 1),
        crossing=any(phase == "crossing" for _, phase in phases(route, move).values()),
        destination=position(route, move),
    )
    for key, value in expected.items():
        observed = facts.get(key)
        require(observed is None or observed == value, f"Contradictory {key} at replay ordinal {head}")
    if head - initial_head < 32 or any(facts.get(key) is None for key in ("direction", "turn", "session", "length")):
        return None
    return move


def check_coverage(commits, selected_ns, positions):
    missing = POSITIONS - set(positions)
    return (
        (["fewer than 224 checked commits"] if commits < 224 else [])
        + (["less than 45 eligible seconds after lead-in"] if selected_ns < 45_000_000_000 else [])
        + ([f"missing lap positions {sorted(missing)}"] if missing else [])
    )


def operation_totals(rows):
    unfiltered = Counter()
    missing, excluded = [], []
    seen = set()
    for row in rows:
        draw = row["draw"]
        require(draw not in seen, "Duplicate enclosing draw")
        seen.add(draw)
        if row["work"] is not None:
            unfiltered.update(row["work"])
        elif (any(value is not None and value > row["traceEnd"] for value in
                  (row["end"], row.get("completion") if row.get("clockVerified") else None))
              and row.get("confirmedPresentation") is False):
            excluded.append(draw)
        else:
            missing.append(draw)
    return dict(unfiltered=dict(unfiltered), included=dict(unfiltered), missing=missing, excluded=excluded,
                unfilteredDraws=len(seen), countedDraws=len(seen)-len(missing)-len(excluded),
                exclusionReason="Enclosing draw ended beyond the trace boundary and had no confirmed presentation")


def read(path):
    return json.loads(path.read_bytes())


def number(row, key):
    value = row.get(key)
    return None if value in (None, "", "[NULL]") else int(value)


def verify_capture(folder, pair, expected):
    from capture import PROBE_ROLE, fixture_passed, import_probe_row, sixty_hz
    from verify_run import VIVO

    attempt = read(folder / "attempt.json")
    manifest_file = folder / "manifest.json"
    manifest = read(manifest_file)
    require(attempt["status"] == "captured" and sha(manifest_file) == attempt["manifestSha256"],
            "Failed capture or stale manifest")
    fields = ("serial", "visit", "role", "capturePass", "slot", "runId", "mode", "scenario", "seconds",
              "chunkSeconds", "replayRoute")
    require(manifest["runId"] == folder.name and all(attempt.get(k) == manifest.get(k) for k in fields)
            and all(manifest.get(key) == value for key, value in expected.items()), "Registered run identity mismatch")
    hashes = dict(app=pair["debug"]["sha256"], companion=pair["companion"]["sha256"])
    require(attempt["installed"] == hashes and manifest["appSha256"] == hashes["app"]
            and manifest["companionSha256"] == hashes["companion"], "Run APK identities differ from visit")
    require(fixture_passed((folder / "instrument.log").read_text(encoding="utf-8")),
            "Fixture failed, was skipped, or ran the wrong method")
    probe = expected["role"] == PROBE_ROLE or folder.name.startswith("T019-")
    if probe:
        require(expected == import_probe_row(folder.name, expected.get("slot")),
                "Capture does not match the exact Vivo import-probe profile")
    if probe or expected["role"] == "diagnosis":
        device = read(folder / "device-context.json")
        target = TARGETS_BY_ALIAS.get(expected.get("serial"))
        require(target is not None and manifest["serial"] == target.alias and device.get("model") == target.model
                and sixty_hz(device["modes"]) and all(device.get(key) for key in ("battery", "power", "thermal")),
                "Physical capture has the wrong device or refresh context")
        if probe:
            require(target == VIVO and VIVO.is_awake(device["power"]), "Vivo import-probe capture was not awake")
    chunks = attempt["chunks"]
    require(chunks and attempt["elapsedSeconds"] >= attempt["seconds"] + attempt["gateSeconds"],
            "Missing capture chunks or insufficient wall time")
    previous_end = 0
    for index, chunk in enumerate(chunks, 1):
        directory = f"chunk-{index:02}"
        trace = folder / directory / "capture.pftrace"
        require(chunk["directory"] == directory and 0 < chunk["durationSeconds"] <= 7
                and chunk["requestedSeconds"] >= previous_end
                and chunk["requestedSeconds"] <= chunk["acknowledgedSeconds"] <= chunk["closedSeconds"]
                and chunk["bytes"] > 0 and trace.stat().st_size == chunk["bytes"] and sha(trace) == chunk["sha256"],
                "Missing, reordered or changed trace chunk")
        previous_end = chunk["closedSeconds"]
    return attempt


def query(processor, trace, sql, output):
    with (
        output.open("w", encoding="utf-8", newline="") as csv_file,
        output.with_suffix(".stderr.log").open("w", encoding="utf-8") as errors,
    ):
        subprocess.run([processor, "query", "--full-sort", "--format", "csv", "-f", sql, trace],
                       stdout=csv_file, stderr=errors, check=True, timeout=180)
    with output.open(encoding="utf-8-sig", newline="") as file:
        return list(csv.DictReader(file))


def event_facts(event):
    name, *columns = event["name"].split()
    return name, dict(field.split("=", 1) for field in columns)


def decode_events(events, fixture, route, upid):
    markers, counts, pauses, unlinked = {}, {}, [], []
    for event in events:
        require(int(event["upid"]) == upid, "Event process differs from draw process")
        kind, fields = event_facts(event)
        if kind == "SM.classic.pause":
            if int(fields["s"]) == fixture["session"]:
                pauses.append(int(event["ts"]))
        elif kind in ("SM.plan.facts", "SM.move.facts"):
            fact = dict(head=int(fields["h"]), session=int(fields["s"]), length=int(fields["n"]),
                        direction=fields["d"], turn=int(fields["t"]) == 1,
                        crossing=int(fields["w"]) == 1, destination=(int(fields["x"]), int(fields["y"])))
            require(fact["head"] <= fixture["initialHead"] + fixture["commits"], "Plan beyond the verified replay")
            identify_move(route, fixture["initialHead"], fixture["session"], fact)
            if kind == "SM.move.facts":
                require(int(fields["r"]) == fact["head"] + 1
                        and int(fields["r"]) <= fixture["initialHead"] + fixture["commits"],
                        "Commit ordinal contradicted the replay")
                elapsed_moves = fact["head"] - fixture["initialHead"] + 1
                tail_before = position(route, elapsed_moves - 32)
                tail_after = position(route, elapsed_moves - 31)
                tail_wrap = any(abs(after - before) > 1 for before, after in zip(tail_before, tail_after))
                require(int(fields["tw"]) == int(tail_wrap), "Tail crossing contradicted the replay history")
        elif kind in ("SM.wrap.draw", "SM.wrap.work"):
            parent = number(event, "parent_id")
            draw_id = int(fields.pop("i"))
            if parent is None:
                # Starting capture within an existing draw can retain its end marker.
                # Keep the marker for audit. No enclosing draw can use these counts.
                unlinked.append(dict(id=draw_id, name=kind, ts=int(event["ts"]), values=fields))
                continue
            if kind == "SM.wrap.draw":
                require(parent not in markers and draw_id not in markers.values(), "Duplicate draw marker")
                markers[parent] = draw_id
            else:
                require(parent not in counts and set(fields) == WORK_KEYS, "Duplicate or malformed aggregate")
                counts[parent] = draw_id, {key: int(value) for key, value in fields.items()}
    return markers, counts, pauses, unlinked


def overlap(start, end, intervals):
    return max((max(0, min(end, item["ts"] + item["duration"]) - max(start, item["ts"]))
                for item in intervals), default=0)


def trace_intervals(encoded):
    return [] if encoded in (None, "", "[NULL]") else json.loads(bytes.fromhex(encoded))


def frame_gaps(frames, events, health, attempt, fixture, index, markers_audit=None, completions=None,
               presentation_audit=None):
    if not frames and not events:
        return [], []
    route = attempt["replayRoute"]
    upid = int((frames or events)[0]["upid"])
    markers, counts, pauses, unlinked = decode_events(events, fixture, route, upid)
    if markers_audit is not None:
        markers_audit.extend(dict(item, chunk=index) for item in unlinked)
    commits = [dict(ts=int(event["ts"]), duration=int(event["dur"]))
               for event in events if event["name"] == "SM.classic.commit" and int(event["dur"]) >= 0]
    by_draw = defaultdict(list)
    for row in frames:
        require(int(row["upid"]) == upid, "Multiple replay processes in one chunk")
        identity = (row["run_id"], row["mode"])
        require(identity == (attempt["runId"], attempt["mode"]) or
                identity == ("[NULL]", "[NULL]"), "Wrong trace run or mode")
        draw_id = number(row, "draw_id")
        if draw_id is None:
            require(identity == ("[NULL]", "[NULL]") and all(
                number(row, key) is None for key in ("app_token", "display_token", "presented")
            ), "A presentation or run identity has no enclosing draw")
            if markers_audit is not None:
                markers_audit.append(dict(name="SM.board.pose", chunk=index, values=dict(row)))
            continue
        by_draw[draw_id].append(row)

    draws, presentations, app_tokens, display_tokens = [], [], {}, {}
    for draw, group in by_draw.items():
        row = group[0]
        for field, seen in (("app_token", app_tokens), ("display_token", display_tokens)):
            for item in group:
                token = number(item, field)
                if token is not None:
                    require(seen.setdefault(token, draw) == draw, "Duplicate presentation token")
        app_matches = [item for item in group if number(item, "frame_token") is not None
                       and number(item, "app_token") is not None]
        confirmed = [item for item in app_matches if number(item, "presented") is not None
                     and "Dropped" not in (item.get("present_type") or "")]
        candidates = confirmed if len(app_matches) == 1 else []
        pos = None
        if number(row, "eligible") == 1:
            head = number(row, "head")
            require(head is None or head <= fixture["initialHead"] + fixture["commits"],
                    "Board pose beyond the verified replay")
            pos = identify_move(route, fixture["initialHead"], fixture["session"], dict(
                head=head, session=number(row, "session"), length=number(row, "length"),
                direction=row["direction"], turn=number(row, "turn"),
            ))
        healthy = not (number(row, "health_loss") or number(row, "frame_import_errors"))
        depth_limit = number(row, "depth_limit_ts") if number(row, "depth_errors") else None
        healthy = healthy and (not number(row, "depth_errors") or depth_limit is not None)
        ts = int(row["ts"])
        active_start, active_end = number(row, "active_start"), number(row, "active_end")
        eligible = (healthy and number(row, "eligible") == 1 and row["run_id"] == attempt["runId"]
                    and (depth_limit is None or ts < depth_limit)
                    and (active_start is None or ts >= active_start) and (active_end is None or ts < active_end))
        clean = eligible and int(health["parse_errors"]) == 0
        copies = number(row, "copies")
        if eligible and route == "inside":
            require(copies == 1, "Interior is not a one-copy control")
        work = None
        if draw in counts:
            work_id, work = counts[draw]
            require(markers.get(draw) == work_id and all(value >= 0 for value in work.values())
                    and work["h"] == work["hd"] == work["sh"] == work["b"] == copies
                    and work["r"] == 56 * copies and work["s"] == work["d"] and work["s"] > 0,
                    "Operation aggregate disagrees with the observed reference copy count")
        if clean:
            completed = (completions or {}).get(markers.get(draw))
            clock_verified = number(row, "boottime_verified") == 1
            draw_start, draw_end = number(row, "draw_start"), number(row, "draw_end")
            if completed is not None and clock_verified:
                require(draw_start is not None and draw_start <= completed
                        and (draw_end is None or completed <= draw_end),
                        "Draw completion stamp falls outside its enclosing BOOTTIME draw")
            draws.append(dict(draw=f"{index}:{draw}", end=number(row, "draw_end"), traceEnd=int(row["trace_end"]),
                              confirmedPresentation=bool(confirmed), position=pos,
                              copies=copies, work=work, record=number(row, "record_ns"),
                              prepare=number(row, "prepare_ns"), completion=completed,
                              clockVerified=clock_verified))
        if not candidates:
            continue
        candidate = candidates[0]
        app_token, display_token = number(candidate, "app_token"), number(candidate, "display_token")
        require(app_token is not None and display_token is not None, "Missing presentation token")
        when = int(candidate["presented"])
        epoch = bisect_right(pauses, ts)
        eligible = eligible and epoch == bisect_right(pauses, when) and (
            depth_limit is None or when < depth_limit) and (active_end is None or when < active_end)
        if presentation_audit is not None and eligible and clean and pos is not None:
            presentation_audit.append(dict(chunk=index, position=pos, appToken=app_token,
                                           displayToken=display_token, presentedNs=when))
        presentations.append((when, eligible, clean, epoch, pos, candidate))

    gaps = []
    ordered = sorted(presentations, key=lambda item: item[0])
    for previous, current in zip(ordered, ordered[1:]):
        start, previous_ok, previous_clean, previous_epoch, pos, old = previous
        end, current_ok, current_clean, current_epoch, _, new = current
        if not (previous_ok and current_ok and previous_epoch == current_epoch):
            continue
        prior = number(new, "prior_app_presentation")
        unmatched = prior is not None and prior > start
        if unmatched:
            start, pos = prior, None
        if end <= start:
            continue
        deadline, app_end = number(new, "expected_end"), number(new, "app_end")
        upload = overlap(start, end, trace_intervals(new.get("upload_candidates_hex")))
        swap = overlap(start, end, trace_intervals(new.get("swap_candidates_hex")))
        wait = "upload" if upload * 2 > end - start else "swap" if swap * 2 > end - start else "unknown"
        gaps.append(dict(
            chunk=index, start=start, gapNs=end-start, position=pos,
            clean=previous_clean and current_clean, phases=phases(route, pos) if pos is not None else {},
            copyTransition=None if unmatched else old["copies"] != new["copies"],
            copies=None if unmatched else int(old["copies"]),
            overrun=deadline is not None and app_end is not None and app_end > deadline,
            recordNs=number(new, "record_ns"), mainWaitNs=number(new, "post_wait_ns"),
            commitOverlapNs=overlap(start, end, commits), uploadOverlapNs=upload, swapOverlapNs=swap,
            wait=wait, fromDisplay=None if unmatched else int(old["display_token"]), toDisplay=int(new["display_token"]),
        ))
    return draws, gaps


def report_run(attempt, fixture, draws, gaps):
    selected = defaultdict(list)
    phase_exposure = Counter()
    copy_transitions = 0
    for gap in gaps:
        if gap["clean"] and gap["position"] is not None:
            selected[gap["position"]].append(gap["gapNs"])
            for axis, (direction, phase) in gap["phases"].items():
                phase_exposure[f"{axis}:{direction}:{phase}"] += gap["gapNs"]
            copy_transitions += gap["copyTransition"] is True
    selected_ns = sum(sum(items) for items in selected.values())
    issues = check_coverage(fixture["commits"], selected_ns, selected)
    operations = operation_totals(draws)
    if operations["missing"]:
        issues.append("Eligible draw without verified operation counts")
    for axis in ROUTE_AXES[attempt["replayRoute"]]:
        for direction in AXIS_CROSSINGS[axis].values():
            for phase in ("approach", "crossing", "body", "tail_exit", "recovery"):
                label = f"{axis}:{direction}:{phase}"
                if not phase_exposure[label]:
                    issues.append(f"Missing phase exposure: {label}")
    copy_counts, work_by_position = Counter(), defaultdict(Counter)
    for draw in draws:
        if draw["position"] is not None and draw["work"] is not None:
            copy_counts[draw["copies"]] += 1
            work_by_position[draw["position"]].update(dict(draw["work"], draws=1))
    result = dict(attempt, route=attempt["replayRoute"], valid=not issues, issues=issues,
                  selectedNs=selected_ns, broaderNs=sum(gap["gapNs"] for gap in gaps),
                  excludedNs=fixture["activeMillis"] * 1_000_000 - selected_ns,
                  copyCounts=dict(copy_counts), operations=operations,
                  phaseExposureNs=dict(phase_exposure), copyTransitions=copy_transitions,
                  positionWork=dict(work_by_position), positionGaps=dict(selected),
                  wholeRun=distribution([gap["gapNs"] for gap in gaps if gap["clean"]]),
                  overruns=sum(gap["overrun"] for gap in gaps if gap["clean"]),
                  longGaps=[gap for gap in gaps if gap["gapNs"] > 100_000_000])
    if not check_coverage(fixture["commits"], selected_ns, selected):
        result.update(position_statistics(selected))
    return result


def analyze_run(folder, pair, expected, *, trace_paths=None, output_dir=None, presentation_audit=None):
    attempt = verify_capture(folder, pair, expected)
    fixture = read(folder / "result.json")
    check_replay(attempt, fixture)
    stamps = fixture.get("drawCompletions", [])
    require(all(isinstance(item, list) and len(item) == 2 and all(type(value) is int and value > 0 for value in item)
                for item in stamps)
            and all(left[0] < right[0] and left[1] <= right[1] for left, right in zip(stamps, stamps[1:])),
            "Invalid or duplicate draw completion stamps")
    completions = dict(stamps)
    readiness = read(folder / "ready.json")
    require(all(readiness.get(key) == attempt[key] for key in ("runId", "mode", "replayRoute")),
            "Readiness receipt differs from final run")
    processor = Path(os.getenv("SM_TRACE_PROCESSOR", HERE.parent / "T-014/local/trace_processor_shell.exe"))
    require(sha(processor) == PROCESSOR_HASH, "Trace processor identity changed")
    draws, gaps, unlinked = [], [], []
    all_ids = set()
    app_chunks, display_chunks = {}, {}
    if trace_paths is not None:
        require(output_dir is not None and output_dir.resolve() != folder.resolve()
                and len(trace_paths) == len(attempt["chunks"]), "Qualified traces require a separate analysis directory")
    if output_dir is not None:
        output_dir.mkdir(parents=True, exist_ok=False)
    for index, chunk in enumerate(attempt["chunks"], 1):
        original = folder / chunk["directory"] / "capture.pftrace"
        trace = original if trace_paths is None else trace_paths[index - 1]
        if trace != original:
            audit = read(trace.parent / "audit.json")
            require(audit["processorSha256"] == PROCESSOR_HASH and audit["originalSha256"] == chunk["sha256"]
                    and audit["derivedSha256"] == sha(trace), "Qualified trace no longer matches the capture")
        destination = original.parent if output_dir is None else output_dir / chunk["directory"]
        if output_dir is not None:
            destination.mkdir()
        frames = query(processor, trace, HERE / "frames.sql", destination / "frames.csv")
        events = query(processor, trace, HERE / "events.sql", destination / "events.csv")
        health = query(processor, trace, HERE.parent / "T-012/trace-health.sql", destination / "health.csv")
        require(len(health) == 1 and all(number(row, "pid") == readiness["pid"] for row in frames + events),
                "Unexpected health result or replay process")
        for row in frames:
            for key, chunks_by_token in (("app_token", app_chunks), ("display_token", display_chunks)):
                token = number(row, key)
                if token is not None:
                    require(chunks_by_token.setdefault(token, index) == index,
                            "Duplicate frame token across trace chunks")
        for event in events:
            kind, fields = event_facts(event)
            if kind == "SM.wrap.draw":
                identity = int(fields["i"])
                require(identity not in all_ids, "Repeated work draw identity across chunks")
                all_ids.add(identity)
        new_draws, new_gaps = frame_gaps(frames, events, health[0], attempt, fixture, index, unlinked, completions,
                                        presentation_audit)
        draws.extend(new_draws)
        gaps.extend(new_gaps)
    outcome_dir = folder if output_dir is None else output_dir
    write(outcome_dir / "draw-audit.json", draws)
    write(outcome_dir / "gap-audit.json", gaps)
    write(outcome_dir / "unlinked-work.json", unlinked)
    return dict(report_run(attempt, fixture, draws, gaps), unlinkedWorkEvents=len(unlinked))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--visit", type=int, choices=(1, 2), required=True)
    parser.add_argument("--device", choices=TARGETS, default=SAMSUNG.key)
    parser.add_argument("--retry-series", action="store_true")
    args = parser.parse_args()
    target = TARGETS[args.device]
    evidence = target.evidence_folder(visit_folder(args.visit), args.retry_series)
    ledger = read(HERE / "receipts" / target.ledger_name(args.retry_series))["visits"][str(args.visit)]
    require(ledger["segmentStarted"] is None and not ledger.get("restorationPending")
            and ledger["events"][-1].get("restorationVerified"), "Restore the phone before offline analysis")
    pair = checked_identity(args.visit)["variants"]
    registration = read(evidence / "series.json")
    from samsung import diagnostic_rows
    require(args.visit == registration["visit"] == 1 and registration["model"] == target.model
            and registration["appSha256"] == pair["debug"]["sha256"]
            and registration["companionSha256"] == pair["companion"]["sha256"],
            "Registered visit identity changed")
    runs = registration["runs"]
    require(len(runs) == 8 and runs == diagnostic_rows(runs[0]["runId"].rsplit("-", 1)[0], target),
            "Changed or incomplete registered run order")
    outcomes = []
    for expected in runs:
        folder = HERE / "local" / expected["runId"]
        if not folder.is_dir():
            outcomes.append(dict(runId=expected["runId"], status="unattempted",
                                 issues=["The registered slot was never armed"]))
            continue
        try:
            metrics = analyze_run(folder, pair, expected)
            write(evidence / f"{expected['runId']}-metrics.json", metrics)
            outcomes.append(dict(runId=expected["runId"], status="valid" if metrics["valid"] else "partial",
                                 issues=metrics["issues"]))
        except (OSError, ValueError, RuntimeError, subprocess.SubprocessError, KeyError) as error:
            outcomes.append(dict(runId=expected["runId"], status="invalid", issues=[str(error)]))
    status = "complete" if all(outcome["status"] == "valid" for outcome in outcomes) else "partial"
    write(evidence / "analysis-status.json", dict(status=status, outcomes=outcomes))
    print(status)
