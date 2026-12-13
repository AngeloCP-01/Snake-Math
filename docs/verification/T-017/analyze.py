"""Audit every board draw candidate and summarize eligible display presentations."""

import argparse
from bisect import bisect_right
from collections import Counter, defaultdict
import csv
import json
import math
import os
from pathlib import Path
import subprocess
import shutil

from capture import HERE, REPLAY_LENGTHS, check_identity, pair_hashes, save, sha256
from compare import DOWN, matched_down, upload_signature


class NoEligibleExposure(ValueError):
    def __init__(self, audit, first_board):
        super().__init__("zero eligible exposure")
        self.audit = audit
        self.first_board = first_board


def number(row, name):
    value = row.get(name)
    return int(value) if value not in (None, "", "[NULL]") else None


def event_fields(row):
    name, *fields = row["name"].split()
    return name, dict(field.split("=", 1) for field in fields)


def pause_boundaries(events):
    boundaries = defaultdict(list)
    for row in events:
        name, fields = event_fields(row)
        if name == "SM.classic.pause":
            boundaries[row["chunk"], row["upid"], fields["s"]].append(int(row["ts"]))
    return {key: sorted(values) for key, values in boundaries.items()}


def response_metrics(run, events, audit, *, min_length=0):
    pauses = pause_boundaries(events)
    selected = [r for r in audit if r["qualifyingPresentation"] and r["disposition"] == "presented"]
    tokens = Counter((r["chunk"], r["upid"], r["display_token"]) for r in selected)
    app_tokens = Counter((r["chunk"], r["upid"], r["app_token"]) for r in selected)
    poses = defaultdict(list)
    unresolved = defaultdict(list)
    for row in selected:
        key = row["chunk"], row["upid"]
        if tokens[*key, row["display_token"]] == app_tokens[*key, row["app_token"]] == 1:
            poses[*key, row["session"], int(row["epoch"]), row["head"]].append(row)
    for row in audit:
        if (row["disposition"] == "missing_identity" or
                (row.get("qualifyingDraw") and row["disposition"] not in ("presented", "dropped"))):
            unresolved[row["chunk"], row["upid"], row["session"], int(row["epoch"]), row["head"]].append(row)
    swipes, outcomes, plans, moves = (defaultdict(list) for _ in range(4))
    for row in events:
        name, fields = event_fields(row)
        if name not in ("SM.swipe", "SM.swipe.out", "SM.plan.facts", "SM.move.facts"):
            continue
        ts = int(row["ts"])
        session = row["chunk"], row["upid"], fields["s"]
        key = (*session, bisect_right(pauses.get(session, ()), ts))
        if name == "SM.swipe" and fields["run"] == run:
            swipes[*key, fields["i"]].append((ts, fields))
        if name == "SM.swipe.out":
            outcomes[*key, fields["i"]].append((ts, fields))
        if name == "SM.plan.facts":
            plans[*key, fields["h"], fields["d"]].append((ts, fields))
        if name == "SM.move.facts":
            moves[*key, fields["r"], fields["d"]].append((ts, fields))

    counts = Counter()
    counts["orphanOutcomes"] = sum(int(fields["n"]) >= min_length
                                   for key, group in outcomes.items() if key not in swipes
                                   for _, fields in group)
    queued, ready = [], []
    for key, recognized in swipes.items():
        found = outcomes.get(key, [])
        if len(recognized) != 1 or len(found) != 1:
            counts["unknownLengthRecognitions"] += len(recognized)
            continue
        start, source = recognized[0]
        accepted, outcome = found[0]
        if int(outcome["n"]) < min_length:
            continue
        if source["d"] != outcome["d"] or start > accepted:
            counts["unmatchedRecognition"] += 1
            continue
        counts["recognized"] += 1
        status = outcome["o"]
        counts[status] += 1
        if status not in ("ready", "queued"):
            continue
        epoch = key[:-1]
        ordinal = int(outcome["p"])
        expected = int(outcome["h"]) + (1 + int(outcome["q"]) if status == "queued" else 0)
        direction = outcome["d"]
        matching_plan = plans.get((*epoch, str(ordinal), direction), [])
        matching_commit = moves.get((*epoch, str(ordinal + 1), direction), [])
        if ordinal != expected or len(matching_plan) != 1 or len(matching_commit) != 1:
            counts["unmatchedAccepted"] += 1
            continue
        plan_at, plan = matching_plan[0]
        commit_at, commit = matching_commit[0]
        candidates = [
            row for row in poses.get((*epoch, str(ordinal)), [])
            if row["direction"] == direction and row["length"] == plan["n"] and
            (status == "ready" or row["turn"] == "1") and plan_at <= int(row["ts"]) <= commit_at and
            bisect_right(pauses.get(epoch[:3], ()), int(row["presented"])) == epoch[3]
        ]
        if (not candidates or not accepted <= plan_at <= commit_at or
                (plan["x"], plan["y"]) != (commit["x"], commit["y"])):
            counts["unmatchedAccepted"] += 1
            continue
        presented = min(candidates, key=lambda row: int(row["presented"]))
        display_at = int(presented["presented"])
        if any(row["direction"] == direction and row["length"] == plan["n"] and
               plan_at <= int(row["ts"]) <= min(commit_at, display_at)
               for row in unresolved.get((*epoch, str(ordinal)), [])):
            counts["ambiguousFirstDisplay"] += 1
            counts["unmatchedAccepted"] += 1
            continue
        record = dict(chunk=key[0], recognitionNs=start, recognitionToPlan=plan_at - start,
                      direction=direction, length=int(outcome["n"]), queueDepth=int(outcome["q"]),
                      planOrdinal=ordinal, appToken=presented["app_token"], displayToken=presented["display_token"],
                      recognitionToAcceptance=accepted - start, acceptanceToPlan=plan_at - accepted,
                      recognitionToDisplay=display_at - start)
        (queued if status == "queued" else ready).append(record)

    move_groups = defaultdict(list)
    commit_display = []
    unmatched_commits = 0
    for key, facts in moves.items():
        if len(facts) != 1:
            unmatched_commits += len(facts)
            continue
        ts, fact = facts[0]
        if int(fact["n"]) < min_length:
            continue
        epoch, ordinal = key[:-2], int(fact["r"])
        move_groups[epoch].append((ordinal, ts))
        presented = [int(row["presented"]) for row in poses.get((*epoch, str(ordinal)), [])
                     if int(row["ts"]) >= ts and
                     bisect_right(pauses.get(epoch[:3], ()), int(row["presented"])) == epoch[3]]
        first = min(presented) if presented else None
        if first is not None and not any(ts <= int(row["ts"]) <= first
                                         for row in unresolved.get((*epoch, str(ordinal)), [])):
            commit_display.append(first - ts)
        else:
            unmatched_commits += 1
    commit_deltas = []
    for group in move_groups.values():
        ordered = sorted(group)
        commit_deltas.extend(end - start for (a, start), (b, end) in zip(ordered, ordered[1:])
                             if b == a + 1 and end > start)
    timings = ("recognitionToAcceptance", "acceptanceToPlan", "recognitionToPlan", "recognitionToDisplay")
    return dict(
        **{key: counts[key] for key in ("recognized", "unmatchedRecognition", "queued", "ready",
                                       "orphanOutcomes", "unknownLengthRecognitions",
                                       "rejected", "blocked", "unmatchedAccepted", "ambiguousFirstDisplay")},
        matchedQueued=len(queued), matchedReady=len(ready), queuedSamples=queued, readySamples=ready,
        queuedTiming={key: distribution([s[key] for s in queued]) for key in timings},
        readyTiming={key: distribution([s[key] for s in ready]) for key in timings},
        commitToFirstPresentation=distribution(commit_display), unmatchedCommits=unmatched_commits,
        consecutiveCommitIntervals=distribution(commit_deltas), nominalTickMs=240,
    )


def distribution(nanos):
    if not nanos:
        return dict(count=0, p50Ms=None, p95Ms=None, p99Ms=None, maxMs=None)
    ordered = sorted(nanos)
    percentiles = {f"p{p}Ms": ordered[math.ceil(len(ordered) * p / 100) - 1] / 1e6
                   for p in (50, 95, 99)}
    return dict(count=len(ordered), **percentiles, maxMs=ordered[-1] / 1e6)


def disposition(candidates):
    framed = [row for row in candidates if number(row, "frame_token") is not None]
    if not framed:
        return "missing_frame_token", None
    app_matches = [row for row in framed if number(row, "app_token") is not None]
    if not app_matches:
        return "missing_app_token", None
    if len(app_matches) > 1:
        return "ambiguous", None
    row = app_matches[0]
    if "Dropped" in (row.get("present_type") or ""):
        return "dropped", None
    if number(row, "presented") is None:
        return "missing_display_token", None
    return "presented", row


def within_play(row, replay, healthy, all_ordinary_lengths):
    if not healthy or number(row, "eligible") != 1:
        return False
    length = number(row, "length")
    if replay is None:
        return length is not None and (all_ordinary_lengths or length >= 19)
    if number(row, "session") != replay["session"] or length != replay["length"]:
        return False
    if replay.get("replayRoute", "straight_down") == "straight_down" and row["direction"] != "DOWN":
        return False
    start = number(row, "active_start")
    end = number(row, "active_end")
    ts = number(row, "ts")
    return (start is None or ts >= start) and (end is None or ts < end)


def best_upload_overlap(row, start, end):
    serialized = row.get("upload_candidates_hex")
    if serialized not in (None, "", "[NULL]"):
        uploads = json.loads(bytes.fromhex(serialized))
    else:
        upload_start, duration = number(row, "upload_ts"), number(row, "upload_ns")
        uploads = [] if upload_start is None or duration is None else [
            dict(ts=upload_start, duration=duration, name=row.get("upload_name"),
                 sleep=number(row, "upload_sleep_ns"))
        ]
    best_overlap = 0
    best = {}
    for upload in uploads:
        overlap = min(end, upload["ts"] + upload["duration"]) - max(start, upload["ts"])
        if overlap > best_overlap:
            best_overlap = overlap
            best = dict(upload_ts=upload["ts"], upload_ns=upload["duration"],
                        upload_name=upload.get("name"), upload_sleep_ns=upload.get("sleep"))
    return best_overlap, best


def greatest_swap_overlap(row, start, end):
    serialized = row.get("swap_candidates_hex")
    if serialized in (None, "", "[NULL]"):
        return None
    swaps = json.loads(bytes.fromhex(serialized))
    return max((max(0, min(end, swap["ts"] + swap["duration"]) - max(start, swap["ts"]))
                for swap in swaps), default=0)


def validate_attempt(manifest, attempt, folder_name):
    fields = ("runId", "mode", "scenario", "serial", "seconds", "chunkSeconds", "replayRoute")
    if manifest["runId"] != folder_name or any(manifest.get(key) != attempt.get(key) for key in fields):
        raise ValueError("Attempt does not match the manifest")
    if attempt.get("installed") != dict(app=manifest["appSha256"], companion=manifest["companionSha256"]):
        raise ValueError("Installed hashes do not match the manifest")


def analyze_chunks(attempt, result, chunks, *, all_ordinary_lengths=True, parse_clean_only=False):
    replay = attempt["scenario"] == "replay"
    route = attempt.get("replayRoute", "straight_down") if replay else None
    if replay and result is None:
        raise ValueError("missing final fixture receipt")
    if replay:
        check_identity(result, attempt["runId"], attempt["mode"])
        if (result.get("status") != "passed" or result.get("tickMillis") != 240 or
                route not in REPLAY_LENGTHS or result.get("length") != REPLAY_LENGTHS[route] or
                result.get("replayRoute", "straight_down") != route or result.get("seconds") != attempt["seconds"] or
                not result.get("headCrossings")):
            raise ValueError("Replay result did not verify the approved route")
        if route == "two_axis_wrap" and (
                result.get("commits", 0) < 42 or result.get("turns", 0) < 4 or
                len(result.get("horizontalWraps", [])) < 2 or len(result.get("verticalWraps", [])) < 2):
            raise ValueError("Replay result did not verify turns and wraps on both axes")
    if attempt["status"] != "captured":
        raise ValueError("capture receipt did not pass")

    all_audit = []
    counters = Counter()
    copy_exposure = Counter()
    gap_times = []
    down_gaps = []
    stratum_gaps = defaultdict(list)
    recording = []
    episodes = []
    deadline_misses = []
    deadline_samples = 0
    static_count = 0
    active_static_count = 0
    unmatched_previous = 0
    late_end_presentations = 0
    missing_identity_draws = 0
    eligible_ns = 0
    per_chunk = []
    first_active_times = {}
    first_board = None
    for index, rows in enumerate(chunks, 1):
        draws = defaultdict(list)
        healthy = bool(rows) and all(number(row, "health_loss") == 0 and
                                     not number(row, "frame_import_errors") for row in rows)
        parse_errors = (number(rows[0], "systrace_parse_errors") or 0) if rows else 0
        if parse_clean_only and parse_errors:
            healthy = False
        depth_errors = number(rows[0], "depth_errors") if rows else None
        depth_limit = number(rows[0], "depth_limit_ts") if depth_errors else None
        healthy = healthy and (not depth_errors or depth_limit is not None)
        for row in rows:
            identity = (row["run_id"], row["mode"])
            if all(value not in (None, "", "[NULL]") for value in identity) and identity != (
                    attempt["runId"], attempt["mode"]):
                raise ValueError("Trace marker has the wrong run or mode")
            draws[row["draw_id"]].append(row)
        associations = [(group, *disposition(group)) for group in draws.values()]
        app_ids, display_ids = defaultdict(set), defaultdict(set)
        for draw_id, group in draws.items():
            for row in group:
                if number(row, "app_token") is not None:
                    app_ids[row.get("upid"), row["app_token"]].add(draw_id)
                if number(row, "display_token") is not None:
                    display_ids[row.get("upid"), row["display_token"]].add(draw_id)
        candidates = []
        for group, status, presented in associations:
            if presented is not None and (
                len(app_ids[presented.get("upid"), presented["app_token"]]) != 1 or
                len(display_ids[presented.get("upid"), presented["display_token"]]) != 1
            ):
                status, presented = "duplicate_token", None
            row = group[0]
            identified = (row["run_id"], row["mode"]) == (attempt["runId"], attempt["mode"])
            if not identified:
                status = "missing_identity"
                missing_identity_draws += 1
            in_healthy_span = identified and healthy and (depth_limit is None or number(row, "ts") < depth_limit)
            included = within_play(row, result if replay else None, in_healthy_span, all_ordinary_lengths)
            replay_end = number(row, "active_end") if replay else None
            after_replay_end = (presented is not None and replay_end is not None
                                and number(presented, "presented") >= replay_end)
            before_depth_limit = (presented is not None and
                                  (depth_limit is None or number(presented, "presented") < depth_limit))
            qualifying_presentation = (included and before_depth_limit and not after_replay_end and
                                       not row.get("crosses_pause", False))
            if included and after_replay_end:
                late_end_presentations += 1
            process = row.get("pid") or row.get("upid")
            if number(row, "eligible") == 1:
                first_active_times.setdefault(process, number(row, "ts"))
            clock_origin = first_active_times.get(process)
            if not replay and in_healthy_span and before_depth_limit:
                if first_board is None or number(presented, "presented") < first_board["presentedNs"]:
                    first_board = dict(chunk=index, pid=process, session=row["session"],
                                       length=number(row, "length"), drawNs=number(row, "ts"),
                                       presentedNs=number(presented, "presented"),
                                       recordNs=number(row, "record_ns"))
            exposure = ("replay" if replay else
                        "cold" if clock_origin is None or number(row, "ts") - clock_origin < 1_000_000_000
                        else "warm")
            for candidate in group:
                all_audit.append(dict(candidate, chunk=index, disposition=status,
                                      qualifyingDraw=int(included), exposure=exposure,
                                      qualifyingPresentation=int(qualifying_presentation and candidate is presented),
                                      selectedPresentation=int(candidate is presented)))
            if included:
                counters[status] += 1
                if number(row, "draw_static_ns") is not None:
                    active_static_count += 1
                if number(row, "record_ns") is not None:
                    recording.append(number(row, "record_ns"))
                if qualifying_presentation:
                    end, deadline = number(presented, "app_end"), number(presented, "expected_end")
                    if deadline is not None and end is not None:
                        deadline_samples += 1
                        if end > deadline:
                            deadline_misses.append(end - deadline)
            if presented is not None:
                candidates.append((presented, qualifying_presentation, exposure))
        if healthy:
            static_count += number(rows[0], "static_records") or 0
        presentation = {}
        for row, included, exposure in candidates:
            key = (row.get("upid"), row["display_token"])
            presentation.setdefault(key, []).append((row, included, exposure))
        ordered = sorted((items[0] for items in presentation.values() if len(items) == 1),
                         key=lambda item: number(item[0], "presented"))
        chunk_ns = 0
        for (previous, before_ok, before_exposure), (current, after_ok, after_exposure) in zip(ordered, ordered[1:]):
            keys = ("upid", "session", "epoch")
            if not (before_ok and after_ok) or any(previous.get(key) != current.get(key) for key in keys):
                continue
            start, end = number(previous, "presented"), number(current, "presented")
            actual_previous = number(current, "prior_app_presentation")
            prior_unmatched = actual_previous is not None and start < actual_previous
            if prior_unmatched:
                start = actual_previous
                unmatched_previous += 1
            gap = end - start
            if gap <= 0:
                continue
            gap_times.append(gap)
            chunk_ns += gap
            stratum = (
                "unmatched_pose" if prior_unmatched else
                "unknown_crossing" if number(previous, "crossing") is None else
                "head_crossing" if number(previous, "crossing") == 1 else
                "copy_transition" if previous["copies"] != current["copies"] else
                f"{previous['copies']}_copy"
            )
            if not replay:
                motion = "turn" if number(previous, "turn") == 1 else "straight"
                stratum = f"{before_exposure}:{previous['length']}:{previous['direction']}:{motion}:{stratum}"
            elif route == "two_axis_wrap":
                motion = "turn" if number(previous, "turn") == 1 else "straight"
                stratum = f"{previous['direction']}:{motion}:{stratum}"
            copy_exposure[stratum] += gap
            stratum_gaps[stratum].append(gap)
            overlap, upload = best_upload_overlap(current, start, end) if gap > 500_000_000 else (0, {})
            signature = upload_signature(gap, overlap, number(current, "render_associations"))
            if stratum == DOWN:
                down_gaps.append((gap, signature))
            if gap > 100_000_000:
                swap_overlap = greatest_swap_overlap(current, start, end)
                wait = ("upload" if signature else "swap" if swap_overlap is not None and
                        2 * swap_overlap > gap and number(current, "render_associations") == 1 else "unknown")
                episodes.append(dict(chunk=index, previousDisplay=previous["display_token"],
                                     nextDisplay=current["display_token"], startNs=start, gapNs=gap,
                                     previousPoseUnmatched=prior_unmatched,
                                     stratum=stratum, uploadSignature=signature, uploadOverlapNs=overlap,
                                     swapOverlapNs=swap_overlap, wait=wait,
                                     nextDraw=dict(current, **upload),
                                     exposureBoundary=before_exposure != after_exposure))
        eligible_ns += chunk_ns
        per_chunk.append(dict(chunk=index, drawCandidates=len(draws), healthy=healthy, exposureNs=chunk_ns,
                              frameImportNotices=number(rows[0], "frame_import_notices") if rows else None,
                              depthLimitNs=depth_limit, depthErrors=depth_errors, systraceParseErrors=parse_errors))
    if eligible_ns <= 0:
        raise NoEligibleExposure(all_audit, first_board)
    over_100 = sum(gap > 100_000_000 for gap in gap_times)
    over_500 = sum(gap > 500_000_000 for gap in gap_times)
    signature_count = sum(ep["uploadSignature"] for ep in episodes)
    minutes = eligible_ns / 60e9
    return dict(runId=attempt["runId"], mode=attempt["mode"], scenario=attempt["scenario"], replayRoute=route,
                matchedDown=matched_down(down_gaps),
                eligibleSeconds=eligible_ns / 1e9,
                uncoveredReplaySeconds=(max(0, result["activeMillis"] / 1e3 - eligible_ns / 1e9)
                                        if replay else None),
                uncoveredCaptureSeconds=(None if replay else max(0, attempt["seconds"] - eligible_ns / 1e9)),
                exposureByStratumSeconds={key: value / 1e9 for key, value in sorted(copy_exposure.items())},
                gapsByStratum={key: dict(distribution(values),
                                        over100=sum(gap > 100_000_000 for gap in values),
                                        over500=sum(gap > 500_000_000 for gap in values))
                               for key, values in sorted(stratum_gaps.items())},
                dispositions=dict(counters), chunks=per_chunk,
                unmatchedPreviousPresentations=unmatched_previous,
                missingIdentityDraws=missing_identity_draws,
                presentationsAfterReplayEnd=late_end_presentations,
                firstBoardPresentation=first_board,
                gaps=dict(distribution(gap_times), over100=over_100, over500=over_500,
                          over100PerMinute=over_100 / minutes, over500PerMinute=over_500 / minutes),
                uploadSignatureCount=signature_count, unattributedOver500=over_500 - signature_count,
                longGapWaits=dict(Counter(e["wait"] for e in episodes if e["gapNs"] > 500_000_000)),
                longGaps=episodes, recording=distribution(recording), staticRecords=static_count,
                staticRecordsInActiveDraws=active_static_count,
                deadlineSamples=deadline_samples,
                deadlineOverruns=distribution(deadline_misses)), all_audit


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def query(shell, trace, sql, output):
    with output.open("w", encoding="utf-8", newline="") as csv_output, \
            output.with_suffix(".stderr.log").open("w", encoding="utf-8") as log:
        subprocess.run([shell, "query", "--full-sort", "--format", "csv", "-f", sql, trace],
                       stdout=csv_output, stderr=log, check=True, timeout=180)
    with output.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def write_audit(run_folder, audit, filename="eligibility.csv"):
    if audit:
        with (run_folder / filename).open("w", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=list(audit[0]))
            writer.writeheader()
            writer.writerows(audit)


def save_parse_clean_summary(run_folder, filename, attempt, result, rows, *, all_ordinary_lengths=False):
    try:
        clean, _ = analyze_chunks(attempt, result, rows, all_ordinary_lengths=all_ordinary_lengths,
                                  parse_clean_only=True)
    except NoEligibleExposure:
        clean = {"eligibleSeconds": 0, "uploadSignatureCount": 0,
                 "reason": "No eligible display gaps in chunks without systrace parse errors"}
    save(run_folder / filename, clean)


def analyze(run_folder, receipts_root=HERE / "receipts"):
    attempt = read_json(run_folder / "attempt.json")
    manifest_path = run_folder / "manifest.json"
    manifest = read_json(manifest_path)
    if sha256(manifest_path) != attempt.get("manifestSha256"):
        raise ValueError("Attempt manifest hash mismatch")
    validate_attempt(manifest, attempt, run_folder.name)
    if any(manifest.get(key) != value for key, value in pair_hashes(manifest["pair"]).items()):
        raise ValueError("Attempt uses an unregistered APK pair")
    receipt = run_folder / "result.json"
    result = read_json(receipt) if receipt.exists() else None
    if attempt["scenario"] == "replay":
        ready = read_json(run_folder / "ready.json")
        check_identity(ready, attempt["runId"], attempt["mode"])
        if ready.get("replayRoute", "straight_down") != attempt["replayRoute"]:
            raise ValueError("Readiness has the wrong replay route")
    rows = []
    events = []
    shell = os.environ.get("SM_TRACE_PROCESSOR", str(HERE.parent / "T-014/local/trace_processor_shell.exe"))
    if sha256(Path(shell)) != "3acc5aca1c764541033a82ba3bb0a47524b5c3c0aa194eea8d9a7b0cdb346bdc":
        raise ValueError("Trace Processor identity changed")
    for index, chunk in enumerate(attempt["chunks"], 1):
        folder = run_folder / chunk["directory"]
        trace = folder / "capture.pftrace"
        if not trace.is_file() or sha256(trace) != chunk.get("sha256"):
            raise ValueError(f"Trace hash mismatch in {folder.name}")
        frames = query(shell, trace, HERE.parent / "T-015/frames.sql", folder / "frames.csv")
        health = query(shell, trace, HERE.parent / "T-012" / "trace-health.sql", folder / "health.csv")
        if len(health) != 1:
            raise ValueError(f"Expected one trace health row in {folder.name}")
        chunk_events = [dict(row, chunk=index) for row in query(shell, trace, HERE.parent / "T-015/events.sql", folder / "events.csv")]
        if attempt["scenario"] == "replay" and any(r.get("pid") != str(ready["pid"]) for r in frames):
            raise ValueError("Replay trace process differs from the fixture readiness")
        events.extend(chunk_events)
        paused = pause_boundaries(chunk_events)
        for frame in frames:
            frame["systrace_parse_errors"] = health[0]["parse_errors"]
            key = index, frame["upid"], frame["session"]
            limits = paused.get(key, ())
            epoch = bisect_right(limits, int(frame["ts"]))
            frame["epoch"] = str(epoch)
            presented = number(frame, "presented")
            frame["crosses_pause"] = presented is not None and epoch != bisect_right(limits, presented)
        rows.append(frames)
    try:
        metrics, audit = analyze_chunks(attempt, result, rows)
    except NoEligibleExposure as failure:
        write_audit(run_folder, failure.audit)
        if failure.first_board is not None:
            save(run_folder / "first-board.json", failure.first_board)
        raise
    write_audit(run_folder, audit)
    save(run_folder / "metrics.json", metrics)
    destination = receipts_root / run_folder.name
    destination.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(run_folder / "metrics.json", destination / "metrics.json")
    summary_names = []
    clean, clean_audit = analyze_chunks(attempt, result, rows, parse_clean_only=True)
    write_audit(run_folder, clean_audit, "eligibility-parse-clean.csv")
    healthy = {c["chunk"]: c for c in clean["chunks"] if c["healthy"]}
    clean_events = [e for e in events if e["chunk"] in healthy and (
        healthy[e["chunk"]]["depthLimitNs"] is None or int(e["ts"]) < healthy[e["chunk"]]["depthLimitNs"])]
    clean["response"] = response_metrics(attempt["runId"], clean_events, clean_audit)
    if attempt["scenario"] == "ordinary":
        clean["response19Plus"] = response_metrics(attempt["runId"], clean_events, clean_audit, min_length=19)
        save_parse_clean_summary(run_folder, "ordinary-19-plus.json", attempt, result, rows)
        summary_names.append("ordinary-19-plus.json")
    if manifest["pair"] == "t017" and attempt["mode"] in ("reference", "visible_shading"):
        seen = {}
        for row in clean_events:
            name, fields = event_fields(row)
            if name != "SM.shading":
                continue
            key = row["chunk"], row["parent_id"]
            if key in seen:
                raise ValueError("Duplicate shading fact for a board draw")
            counters = {k: int(v) for k, v in fields.items()}
            if (min(counters.values()) < 0 or counters["f"] + counters["fs"] != counters["a"]
                    or counters["m"] + counters["ms"] != counters["a"]):
                raise ValueError("Inconsistent shading fact")
            seen[key] = counters
        matched = {}
        eligible_draws = set()
        for row in clean_audit:
            key = row["chunk"], row["draw_id"]
            if not row["qualifyingDraw"]:
                continue
            eligible_draws.add(key)
            if key in seen:
                counts = seen[key]
                if counts["a"] != int(row["copies"]) * 28:
                    raise ValueError("Shading counts disagree with draw copy count")
                matched[key] = counts
        clean["shading"] = dict(draws=len(matched), eligibleDraws=len(eligible_draws),
                                missingDraws=len(eligible_draws - matched.keys()), **{
            key: sum(counts[key] for counts in matched.values()) for key in ("a", "f", "m", "fs", "ms")})
        if not matched:
            raise ValueError("Missing shading facts for active draws")
    clean["manifestSha256"] = attempt["manifestSha256"]
    save(run_folder / "metrics-parse-clean.json", clean)
    summary_names.append("metrics-parse-clean.json")
    for name in summary_names:
        shutil.copyfile(run_folder / name, destination / name)
    return clean


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_folder", type=Path)
    path = parser.parse_args().run_folder
    try:
        summary = analyze(path)
        print(summary["runId"], summary["eligibleSeconds"], summary["shading"])
    except (OSError, ValueError, KeyError, subprocess.SubprocessError) as failure:
        report = {"status": "failed", "error": str(failure)}
        save(path / "qualification-failure.json", report)
        destination = HERE / "receipts" / path.name
        destination.mkdir(parents=True, exist_ok=True)
        save(destination / "qualification-failure.json", report)
        raise SystemExit(str(failure))
