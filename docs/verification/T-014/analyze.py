"""Audit every board draw candidate and summarize eligible display presentations."""

import argparse
from collections import Counter, defaultdict
import csv
import json
import math
import os
from pathlib import Path
import subprocess

from capture import HERE, REPLAY_LENGTHS, check_identity, save, sha256


class NoEligibleExposure(ValueError):
    def __init__(self, audit, first_board):
        super().__init__("zero eligible exposure")
        self.audit = audit
        self.first_board = first_board


def number(row, name):
    value = row.get(name)
    return int(value) if value not in (None, "", "[NULL]") else None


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
    associations = {
        (r["app_token"], r["display_token"], r["present_type"], number(r, "presented"))
        for r in app_matches
    }
    if len(associations) > 1:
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
        return all_ordinary_lengths or length in (10, 11, 12)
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


def analyze_chunks(attempt, result, chunks, *, all_ordinary_lengths=False, parse_clean_only=False):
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
        candidates = []
        for group in draws.values():
            status, presented = disposition(group)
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
            qualifying_presentation = included and before_depth_limit and not after_replay_end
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
            prior = presentation.get(key)
            if prior is None or number(row, "ts") > number(prior[0], "ts"):
                presentation[key] = row, included, exposure
        ordered = sorted(presentation.values(), key=lambda item: number(item[0], "presented"))
        chunk_ns = 0
        for (previous, before_ok, before_exposure), (current, after_ok, after_exposure) in zip(ordered, ordered[1:]):
            if not (before_ok and after_ok) or (previous.get("upid"), previous["session"]) != (
                    current.get("upid"), current["session"]):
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
            if gap > 100_000_000:
                overlap, upload = best_upload_overlap(current, start, end)
                signature = (gap > 500_000_000 and number(current, "render_associations") == 1
                             and overlap > gap / 2)
                episodes.append(dict(chunk=index, previousDisplay=previous["display_token"],
                                     nextDisplay=current["display_token"], startNs=start, gapNs=gap,
                                     previousPoseUnmatched=prior_unmatched,
                                     stratum=stratum, uploadSignature=signature, uploadOverlapNs=overlap,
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
                eligibleSeconds=eligible_ns / 1e9,
                uncoveredReplaySeconds=(max(0, result["activeMillis"] / 1e3 - eligible_ns / 1e9)
                                        if replay else None),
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


def write_audit(run_folder, audit):
    if audit:
        with (run_folder / "eligibility.csv").open("w", encoding="utf-8", newline="") as stream:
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


def analyze(run_folder):
    attempt = read_json(run_folder / "attempt.json")
    receipt = run_folder / "result.json"
    result = read_json(receipt) if receipt.exists() else None
    rows = []
    shell = os.environ.get("SM_TRACE_PROCESSOR", "trace_processor_shell")
    for chunk in attempt["chunks"]:
        folder = run_folder / chunk["directory"]
        trace = folder / "capture.pftrace"
        if not trace.is_file() or sha256(trace) != chunk.get("sha256"):
            raise ValueError(f"Trace hash mismatch in {folder.name}")
        frames = query(shell, trace, HERE / "frames.sql", folder / "frames.csv")
        health = query(shell, trace, HERE.parent / "T-012" / "trace-health.sql", folder / "health.csv")
        if len(health) != 1:
            raise ValueError(f"Expected one trace health row in {folder.name}")
        for frame in frames:
            frame["systrace_parse_errors"] = health[0]["parse_errors"]
        rows.append(frames)
    if attempt["scenario"] == "ordinary" and attempt["status"] == "captured":
        try:
            all_play, _ = analyze_chunks(attempt, None, rows, all_ordinary_lengths=True)
            save(run_folder / "ordinary-all-lengths.json", all_play)
            save_parse_clean_summary(run_folder, "ordinary-all-lengths-parse-clean.json",
                                     attempt, None, rows, all_ordinary_lengths=True)
        except NoEligibleExposure:
            pass
    try:
        metrics, audit = analyze_chunks(attempt, result, rows)
    except NoEligibleExposure as failure:
        write_audit(run_folder, failure.audit)
        if failure.first_board is not None:
            save(run_folder / "first-board.json", failure.first_board)
        raise
    write_audit(run_folder, audit)
    save_parse_clean_summary(run_folder, "metrics-parse-clean.json", attempt, result, rows)
    save(run_folder / "metrics.json", metrics)
    print(json.dumps({key: value for key, value in metrics.items() if key != "longGaps"}, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_folder", type=Path)
    path = parser.parse_args().run_folder
    try:
        analyze(path)
    except (OSError, ValueError, subprocess.SubprocessError) as failure:
        save(path / "qualification-failure.json", {"status": "failed", "error": str(failure)})
        raise SystemExit(str(failure))
