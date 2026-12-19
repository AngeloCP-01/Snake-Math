"""Offline measurements for the Classic wrap timing replay."""

from collections import Counter, defaultdict
import csv
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys

TICK_NS = 240_000_000
ROUNDING_NS = 100_000
MILLISECOND_NS = 1_000_000
MEASURED_MOVES = 192
WARMUP_MOVES = 96
STAGES = ("deadline_to_publication", "publication_to_handoff", "handoff_to_presentation")
IDENTITY = ("runId", "upid", "session", "head")
HERE = Path(__file__).resolve().parent
HISTORICAL = HERE.parent / "T-020"


def t020_helpers():
    """Reuse historical stat and identity checks without its report/capture entry points."""
    name = "t020_compare"
    if name not in sys.modules:
        spec = importlib.util.spec_from_file_location(name, HISTORICAL / "compare.py")
        module = importlib.util.module_from_spec(spec)
        sys.path.insert(0, str(HISTORICAL))
        try:
            spec.loader.exec_module(module)
        finally:
            sys.path.pop(0)
        sys.modules[name] = module
    return sys.modules[name]


def checked_processor():
    legacy = t020_helpers()
    processor = Path(os.environ.get("SM_TRACE_PROCESSOR", HERE.parent / "T-014/local/trace_processor_shell.exe"))
    legacy.require(legacy.sha256(processor) == legacy.PINNED_PROCESSOR, "Unqualified trace processor")
    return processor


def query(processor, trace, sql, output):
    with output.open("w", encoding="utf-8", newline="") as table, output.with_suffix(".err").open("w") as errors:
        subprocess.run([processor, "query", "--full-sort", "--format", "csv", "-f", HERE / sql, trace],
                       stdout=table, stderr=errors, check=True, timeout=150)
    with output.open(encoding="utf-8-sig", newline="") as table:
        return [decode_csv_row(row) for row in csv.DictReader(table)]


def decode_csv_row(row):
    return {key: None if value in ("", "[NULL]", None) else int(value) if re.fullmatch(r"-?\d+", value)
            else value for key, value in row.items()}


def _bounds(stamp):
    if type(stamp) is int:
        return [stamp, stamp]
    if (isinstance(stamp, (list, tuple)) and len(stamp) == 2
            and all(type(limit) is int for limit in stamp) and stamp[0] <= stamp[1]):
        return list(stamp)
    return None


def _read_stamp(source, key, exclusions):
    stamp = source.get(key)
    bounds = _bounds(stamp)
    if bounds is None:
        exclusions.append(f"{'missing' if stamp is None else 'invalid'}_{key.removesuffix('Ns')}")
    return bounds


def _duration(start, end, metric, exclusions):
    if start is None or end is None:
        return None
    latest = end[1] - start[0]
    if latest < 0:
        exclusions.append(f"inverted_{metric}")
        return None
    return [max(0, end[0] - start[1]), latest]


def _point(bounds):
    return bounds[0] if bounds is not None and bounds[0] == bounds[1] else None


def _milliseconds(bounds):
    point = _point(bounds)
    return None if point is None else point / 1_000_000


def _exceeds(bounds, threshold):
    if bounds is None or bounds[0] <= threshold < bounds[1]:
        return None
    return bounds[0] > threshold


def _first_progress(move, frames, exclusions):
    fields = (*IDENTITY, "pose") if move.get("pose") is not None else IDENTITY
    if any(move.get(key) is None for key in IDENTITY):
        exclusions.append("missing_move_identity")
        return {}
    candidates = []
    plan = _bounds(move.get("planNs"))
    for frame in frames:
        if (frame.get("dropped") or frame.get("phase", 0) <= 0
                or any(frame.get(key) != move[key] for key in fields)):
            continue
        presentation = _bounds(frame.get("presentationNs"))
        if presentation is None:
            exclusions.append("unknown_progress_presentation")
            return {}
        draw = frame.get("drawNs")
        if draw is not None and (draw > presentation[0] or plan is not None and draw < plan[1]):
            exclusions.append("inverted_plan_draw_presentation")
            return {}
        candidates.append((presentation, frame))
    if not candidates:
        exclusions.append("missing_positive_presentation")
        return {}
    candidates.sort(key=lambda candidate: candidate[0][0])
    earliest, frame = candidates[0]
    if any(stamp <= earliest[1] for stamp in move.get("progressGapsNs", ())):
        exclusions.append("unidentified_frame_before_first_progress")
        return {}
    if len(candidates) > 1 and earliest[1] >= candidates[1][0][0]:
        exclusions.append("ambiguous_first_presentation")
        return {}
    return frame


def _can_order(stamps):
    latest_lower = None
    for lower, upper in (stamp for stamp in stamps if stamp is not None):
        latest_lower = lower if latest_lower is None else max(latest_lower, lower)
        if latest_lower > upper:
            return False
    return True


def _dominant_stage(due, publication, handoff, presentation):
    earliest_due, latest_due = due
    earliest_publication, latest_publication = publication
    earliest_handoff, latest_handoff = handoff
    earliest_presentation, latest_presentation = presentation
    # Expand 2 * stage - total before taking bounds, so each shared timestamp
    # has one value in the stage and in the total.
    lower_margins = (
        2 * earliest_publication - latest_due - latest_presentation,
        2 * (earliest_handoff - latest_publication) + earliest_due - latest_presentation,
        earliest_presentation - 2 * latest_handoff + earliest_due,
    )
    return next((stage for stage, margin in zip(STAGES, lower_margins) if margin > 0), None)


def measure_move(move: dict, frames: list[dict], refresh_ns: int) -> dict:
    """Measure a move from normalized trace facts on one clock.

    Each time is an exact integer ns, an inclusive [lower, upper] pair, or None.
    Frame candidates carry the move's runId, upid, session and head, plus an
    equal pose when supplied. The phase describes the new plan at that head.
    The caller validates the trace joins and reports gaps as exclusionReasons.
    Preserve the T-020 metrics using the commit and plan facts timestamps.
    """
    exclusions = list(move.get("exclusionReasons", []))
    initial_start = _read_stamp(move, "incomingStartNs", exclusions)
    due = [stamp + TICK_NS for stamp in initial_start] if initial_start is not None else None
    publication = _read_stamp(move, "publicationNs", exclusions)
    previous_commit = _read_stamp(move, "previousCommitFactsNs", exclusions)
    commit = _read_stamp(move, "commitFactsNs", exclusions)
    plan = _read_stamp(move, "planNs", exclusions)
    if not _can_order([previous_commit, publication, commit, plan]):
        exclusions.append("inverted_publication_facts")

    progress = _first_progress(move, frames, exclusions)
    handoff = _read_stamp(progress, "handoffNs", exclusions) if progress else None
    presentation = _bounds(progress.get("presentationNs"))
    stages = [
        _duration(due, publication, STAGES[0], exclusions),
        _duration(publication, handoff, STAGES[1], exclusions),
        _duration(handoff, presentation, STAGES[2], exclusions),
    ]
    if not _can_order([due, publication, handoff, presentation]):
        exclusions.append("inverted_stage_times")
    total = _duration(due, presentation, "total", exclusions)
    commit_to_display = _duration(publication, presentation, "commit_to_display", exclusions)
    commit_interval = _duration(previous_commit, commit, "incoming_commit_interval", exclusions)
    plan_to_motion = _duration(plan, presentation, "plan_to_motion", exclusions)
    if type(refresh_ns) is int and refresh_ns > 0:
        slow_commit = _exceeds(commit_interval, TICK_NS + refresh_ns + ROUNDING_NS)
        slow_motion = _exceeds(plan_to_motion, 2 * refresh_ns + ROUNDING_NS)
    else:
        exclusions.append("missing_or_invalid_refresh")
        slow_commit = slow_motion = None
    if slow_commit is True or slow_motion is True:
        slow = True
    elif slow_commit is False and slow_motion is False:
        slow = False
    else:
        slow = None

    dominant = None
    if not exclusions:
        dominant = _dominant_stage(due, publication, handoff, presentation)
    row = {field: move.get(field) for field in (*IDENTITY, "pose")}
    row.update({field: progress.get(field) for field in ("appToken", "displayToken", "phase")})
    for metric, bounds in (
        ("incomingStart", initial_start), ("due", due), ("publication", publication),
        ("previousCommitFacts", previous_commit), ("commitFacts", commit), ("plan", plan),
        ("handoff", handoff), ("presentation", presentation), ("total", total),
        ("commitToDisplay", commit_to_display), ("incomingCommitInterval", commit_interval),
        ("planToMotion", plan_to_motion),
    ):
        row[f"{metric}BoundsNs"] = bounds
        row[f"{metric}Ns"] = _point(bounds)
    row.update(dueMs=_milliseconds(due), stageMs=[_milliseconds(bounds) for bounds in stages],
               totalMs=_milliseconds(total), stageNs=[_point(bounds) for bounds in stages],
               stageBoundsNs=stages, slowByCommitInterval=slow_commit, slowByPlanToMotion=slow_motion,
               slow=slow, slowFlagAmbiguous=slow is None, dominant=dominant,
               complete=not exclusions, exclusionReasons=exclusions)
    return row


def measured_heads(first):
    return range(first, first + MEASURED_MOVES)


def clock_offset_bounds(anchors, stamps):
    """Check both elapsed-realtime clocks against Perfetto's BOOTTIME markers."""
    offsets = []
    for anchor, stamp in zip(anchors, stamps, strict=True):
        before_ms, after_ms, before_ns, after_ns = (
            anchor.get(key) for key in ("beforeMs", "afterMs", "beforeNs", "afterNs")
        )
        if not all(type(value) is int for value in (before_ms, after_ms, before_ns, after_ns, stamp)):
            return None
        if (not before_ms * MILLISECOND_NS <= before_ns <= after_ns < (after_ms + 1) * MILLISECOND_NS
                or after_ns - before_ns > MILLISECOND_NS or not before_ns <= stamp <= after_ns):
            return None
        offsets.append([stamp - after_ns, stamp - before_ns])
    if len(offsets) != 2 or stamps[0] >= stamps[1]:
        return None
    # Keep the widest observed uncertainty. The markers and system calls share
    # BOOTTIME, so the offsets must both permit zero and exclude a clock change.
    return [min(low for low, _ in offsets), max(high for _, high in offsets)]


def _dropped(status):
    return status is not None and "Dropped" in status


def resolve_frames(rows):
    """Resolve only unique pose-to-app-to-display associations. Retain rejected frames."""
    groups = defaultdict(list)
    apps_by_token = defaultdict(set)
    apps_by_display = defaultdict(set)
    apps_by_pose = defaultdict(set)
    for row in rows:
        app_id, pose_id = row.get("app_id"), row.get("pose_id")
        if app_id is not None:
            groups["app", app_id].append(row)
            apps_by_token[row.get("upid"), row.get("app_token")].add(app_id)
            if pose_id is not None:
                apps_by_pose[pose_id].add(app_id)
            if not _dropped(row.get("app_status")) and row.get("display_id") is not None:
                apps_by_display[row.get("upid"), row.get("display_token")].add(app_id)
        elif pose_id is not None:
            groups["unbound", pose_id].append(row)

    for (kind, identity), choices in groups.items():
        if kind == "unbound" and identity in apps_by_pose:
            # A resync marker can be an alternate scope for the same draw.
            # It has no independent presentation if no app layer uses its token.
            continue
        lineages = {tuple(choice.get(key) for key in (
            "pose_id", "scope_id", "identity_id", "work_id", "display_id",
        )) for choice in choices}
        row = choices[0].copy()
        row["dropped"] = _dropped(row.get("app_status")) or all(
            _dropped(choice.get("display_status")) for choice in choices
        )
        row["possible_presents"] = sorted({choice["presented"] for choice in choices
                                           if choice.get("presented") is not None})
        row["possible_draws"] = sorted({choice["draw_ts"] for choice in choices
                                        if choice.get("draw_ts") is not None})
        row["candidate_count"] = len(lineages)
        row["unique"] = (kind == "app" and not row["dropped"] and len(lineages) == 1
                         and None not in next(iter(lineages))
                         and len(apps_by_pose[row["pose_id"]]) == 1
                         and len(apps_by_token[row.get("upid"), row.get("app_token")]) == 1
                         and len(apps_by_display[row.get("upid"), row.get("display_token")]) == 1
                         and _ordered_frame_times(row))
        row["handoff"] = _handoff(choices) if row["unique"] else None
        yield row


def _ordered_frame_times(row):
    scope, start, draw, end, display = (row.get(key) for key in (
        "scope_start", "app_start", "draw_ts", "app_end", "presented",
    ))
    # The app end can include GPU completion, so it need not precede display.
    return None not in (scope, start, draw, end, display) and max(scope, start) <= draw <= min(end, display)


def _handoff(choices):
    # The render and queue slices must themselves be unique. Do not collapse
    # equal timestamps across multiple render candidates or submissions.
    if len(choices) != 1:
        return None
    row = choices[0]
    scope, draw, post_begin, post_end, app_end, presented = (row.get(key) for key in (
        "scope_start", "draw_ts", "post_start", "post_end", "app_end", "presented",
    ))
    if row.get("post_id") is None or None in (scope, draw, post_begin, post_end, app_end, presented):
        return None
    # The traced app frame ends at max(GPU completion, post). It supplies an
    # upper bound only after the nested consumer events establish the post.
    upper = min(post_end, app_end, presented)
    return [post_begin, upper] if scope <= draw <= post_begin <= upper else None


def _fields(name):
    parts = (name or "").split()
    return dict(word.split("=", 1) for word in parts[1:] if "=" in word)


def _integer(fields, key):
    value = fields.get(key, "")
    return int(value) if re.fullmatch(r"-?\d+", value) else None


def _mesh_pose(row):
    pose, work = _fields(row.get("pose")), _fields(row.get("work"))
    if not pose or not work:
        return None
    copies, phase = _integer(pose, "c"), _integer(work, "f")
    if (work.get("req") != "canvas_mesh" or work.get("eff") != "canvas_mesh"
            or _integer(pose, "n") != 32 or copies not in (1, 2, 4) or _integer(work, "c") != copies
            or phase is None or not 0 <= phase <= 1_000_000 or _integer(work, "p") != 0
            or (_integer(work, "m") or 0) <= 0 or (_integer(work, "t") or 0) <= 0
            or _integer(work, "h") != 1 or (_integer(work, "s") or 0) <= 0):
        return None
    return pose, phase


def measured_frames(rows, *, run, upid, session, first, start, end, fixture_moves):
    """Preserve gaps and each frame's actual pose and counters in the active window."""
    errors, frames, gaps, presented = set(), defaultdict(list), [], set()
    # Audit explicit renderer choices even when a candidate has no presentation to attribute.
    if any(row.get("upid") == upid
           and (_in_window(row.get("draw_ts"), start, end) or _in_window(row.get("presented"), start, end))
           and _fields(row.get("work")).get("eff") not in (None, "canvas_mesh") for row in rows):
        errors.add("renderer fallback")
    counts = Counter(dropped=0, unmarked=0, ambiguous=0, unbound=0, repeats=0)
    last_pose = None
    for row in sorted(resolve_frames(rows), key=lambda item: (
        min(item["possible_presents"] or item["possible_draws"] or [item.get("app_end") or 0]),
        item.get("app_id") or 0,
    )):
        shows = [stamp for stamp in row["possible_presents"] if start <= stamp < end]
        draws = [stamp for stamp in row["possible_draws"] if start <= stamp < end]
        app_end = row.get("app_end")
        if not shows and not draws and (app_end is None or not start <= app_end < end):
            continue
        if row.get("upid") != upid:
            errors.add("mixed frame process")
            continue
        identity = _fields(row.get("identity"))
        pose = _fields(row.get("pose"))
        head = _integer(pose, "h")
        if (identity and (identity.get("run"), identity.get("mode")) != (run, "canvas_mesh")
                or pose and _integer(pose, "s") != session):
            errors.add("mixed frame run, mode or session")
            gaps.extend(shows or draws or [app_end])
            continue
        if row["dropped"]:
            counts["dropped"] += 1
            continue
        if row["unique"] and row["possible_presents"] and not shows:
            # Recording begins inside the window for some frames presented later.
            continue
        # Warm-up frames can already be in flight at the boundary.
        if head is not None and head < first and row["unique"]:
            continue
        if len(shows) == 1:
            # A known presentation is still part of display cadence if the draw marker is missing.
            presented.add((shows[0], row["display_token"]))
        if not row["unique"] or not shows:
            if row.get("app_id") is None:
                counts["unbound"] += 1
                errors.add("draw without an app-frame match")
            elif row.get("pose_id") is None and len(shows) == 1:
                counts["unmarked"] += 1
                errors.add("presented app frame without a board pose")
            else:
                counts["ambiguous"] += 1
                errors.add("ambiguous or missing display association")
            gaps.extend(shows or draws or [app_end])
            continue
        actual = _mesh_pose(row)
        move, next_move = fixture_moves.get(head), fixture_moves.get(head + 1 if head is not None else None)
        if (actual is None or pose.get("e") != "1" or move is None or next_move is None
                or pose.get("d") != next_move["direction"]
                or pose.get("t") != str(int(move["direction"] != next_move["direction"]))):
            errors.add("invalid running plan pose or effective mesh work")
            gaps.extend(shows)
            continue
        _, phase = actual
        key = (head, phase)
        if last_pose is not None and key < last_pose:
            errors.add("presented replay pose moved backward")
        counts["repeats"] += key == last_pose
        last_pose = key
        frames[head].append(dict(runId=run, upid=upid, session=session, head=head, phase=phase,
                                 pose=row["pose"], appToken=row["app_token"], displayToken=row["display_token"],
                                 drawNs=row["draw_ts"], handoffNs=row["handoff"], presentationNs=shows[0]))
    return frames, sorted(stamp for stamp in gaps if stamp is not None), sorted(presented), counts, errors


def _in_window(stamp, start, end):
    return stamp is not None and start <= stamp < end


def _ordered_values(table, head):
    values = table[head]
    return values[0] if len(values) == 1 else None


def _approved_course(columns, initial_head):
    """Generate the checked wrap_xy loop independently of the run receipt."""
    lap = []
    for vertical, reverse, horizontal in (("UP", "DOWN", "RIGHT"), ("DOWN", "UP", "LEFT")):
        for column in range(8):
            lap.extend([vertical if column % 2 == 0 else reverse] * 5)
            lap.append(reverse if column == 7 else horizontal)
    deltas = {"UP": (0, -1), "DOWN": (0, 1), "LEFT": (-1, 0), "RIGHT": (1, 0)}
    # ClassicRendererReplayCourse.kt translates (2, 7) by (columns - 6, 8).
    x, y = columns - 4, 15
    edges = []
    for direction in lap:
        dx, dy = deltas[direction]
        next_x, next_y = (x + dx) % columns, (y + dy) % 16
        edges.append(dict(x=next_x, y=next_y, direction=direction,
                          wrapX=abs(x - next_x) > 1, wrapY=abs(y - next_y) > 1))
        x, y = next_x, next_y
    expected = {}
    for step in range(WARMUP_MOVES + MEASURED_MOVES):
        # The 32-cell snake's tail traverses the route edge 31 moves behind its head.
        head, tail = edges[step % len(edges)], edges[(step - 31) % len(edges)]
        expected[initial_head + step + 1] = head | dict(tailX=tail["wrapX"], tailY=tail["wrapY"])
    return expected


def analyze_evidence(attempt, fixture, events, trace_frames):
    """Analyze one replay with the candidate tables retained by the two SQL queries."""
    legacy = t020_helpers()
    run, session = attempt["runId"], fixture["session"]
    errors = set()
    for key in ("runId", "mode", "profile", "placement"):
        if attempt[key] != fixture[key]:
            errors.add(f"fixture does not match attempt {key}")
    if (fixture["status"] != "passed" or attempt["mode"] != "canvas_mesh" or attempt["placement"] != "wrap_xy"
            or fixture["columns"] != legacy.PROFILES[attempt["profile"]][3] or fixture["rows"] != 16):
        errors.add("incomplete or incorrect fixture")
    first = fixture["initialHead"] + WARMUP_MOVES
    heads = measured_heads(first)
    moves = {move["head"]: move for move in fixture["moves"]}
    approved_moves = _approved_course(legacy.PROFILES[attempt["profile"]][3], fixture["initialHead"])
    invalid_moves = {head for head, route in approved_moves.items() if any(
        type(moves.get(head, {}).get(field)) is not type(expected) or moves[head][field] != expected
        for field, expected in route.items()
    )}
    if invalid_moves:
        errors.add("fixture contradicts the approved wrap_xy course")
    if [move["head"] for move in fixture["moves"]] != list(range(fixture["initialHead"] + 1, heads.stop + 1)):
        errors.add("fixture commits missing, duplicated or unordered")

    markers, commits, plans = defaultdict(list), defaultdict(list), defaultdict(list)
    parsed = [(event["name"].split()[0], _fields(event["name"]), event["ts"], event["upid"]) for event in events]
    for name, data, stamp, process in parsed:
        if name.startswith(("SM.t020.", "SM.t021.")):
            markers[name].append((stamp, process, data))
    boundaries = ("clock-start", "start", "end", "clock-end")
    boundary_names = [f"SM.t021.{name}" for name in boundaries]
    upid = start = end = None
    clock = None
    if set(markers) != set(boundary_names) or any(len(markers[name]) != 1 for name in boundary_names):
        errors.add("missing or mixed measurement markers")
    else:
        clock_start, start_marker, end_marker, clock_end = [markers[name][0] for name in boundary_names]
        start, upid, _ = start_marker
        end = end_marker[0]
        ordered = clock_start[0] < start < end < clock_end[0]
        for (stamp, process, data), head in zip(
            (clock_start, start_marker, end_marker, clock_end),
            (fixture["initialHead"], first, heads.stop, heads.stop), strict=True,
        ):
            if not ordered or (process, data.get("run"), _integer(data, "s"), _integer(data, "h")) != (upid, run, session, head):
                errors.add("measurement crossed an identity, boundary or clock")
        if ordered:
            clock = clock_offset_bounds([fixture.get("clockStart", {}), fixture.get("clockEnd", {})],
                                        [clock_start[0], clock_end[0]])
    health = {key: max((row.get(key) or 0 for row in trace_frames), default=0)
              for key in ("loss", "import_errors", "import_notices", "depth_errors")}
    if health["loss"] or health["import_errors"] or health["depth_errors"]:
        errors.add("trace loss, import or depth error")
    if clock is None or not trace_frames or any(row.get("boottime_verified") != 1 for row in trace_frames):
        errors.add("unverified BOOTTIME clock alignment")
        clock = None

    pauses = []
    if start is not None and end is not None:
        for name, data, stamp, process in parsed:
            if name not in ("SM.move.facts", "SM.plan.facts", "SM.classic.pause"):
                continue
            if not clock_start[0] <= stamp <= clock_end[0]:
                continue
            if (process, _integer(data, "s")) != (upid, session):
                errors.add("mixed owner event process or session")
                continue
            if name == "SM.classic.pause":
                pauses.append(stamp)
                continue
            head = _integer(data, "r" if name == "SM.move.facts" else "h")
            table = commits if name == "SM.move.facts" else plans
            table[head].append(stamp)
            move = approved_moves.get(head if table is commits else head + 1 if head is not None else None)
            if (move is None and (table is commits or head != heads.stop)) or (move is not None and (
                _integer(data, "n") != 32 or data.get("d") != move["direction"]
                or (_integer(data, "x"), _integer(data, "y")) != (move["x"], move["y"])
                or data.get("w") != str(int(move["wrapX"] or move["wrapY"]))
                or table is commits and (_integer(data, "h") != head - 1
                    or data.get("tw") != str(int(move["tailX"] or move["tailY"])))
            )):
                errors.add("owner facts contradict the checked course")
        if len(pauses) != 1 or not end <= pauses[0] <= clock_end[0]:
            errors.add("unexpected or missing replay pause")
    first_commit, closing_commit = _ordered_values(commits, first), _ordered_values(commits, heads.stop)
    if (start is None or end is None or first_commit is None or closing_commit is None
            or not first_commit <= start < closing_commit <= end):
        errors.add("closing or first commit outside the expected boundary")
    progress_start = min(value for value in (start, first_commit) if value is not None) if start is not None else 0
    frames, gaps, presentations, counts, frame_errors = measured_frames(
        trace_frames, run=run, upid=upid, session=session, first=first, start=progress_start, end=end or 0,
        fixture_moves=approved_moves,
    )
    errors.update(frame_errors)

    rows, legacy_motion = [], []
    prior_outgoing = moves.get(first - 1, {}).get("outgoingStartMs")
    refresh = attempt["hardware"]["refreshNs"]
    for head in heads:
        move = moves.get(head, {})
        incoming, outgoing = move.get("incomingStartMs"), move.get("outgoingStartMs")
        previous, commit, plan = (_ordered_values(commits, head - 1), _ordered_values(commits, head),
                                  _ordered_values(plans, head))
        excluded = ["unverified_course_move"] if head in invalid_moves else []
        incoming_trace = _map_millis(incoming, clock)
        outgoing_trace = _map_millis(outgoing, clock)
        if (incoming_trace is None or prior_outgoing is not None and incoming != prior_outgoing
                or previous is not None and incoming_trace[0] > previous):
            excluded.append("unverified_incoming_interval")
            incoming_trace = None
        if (outgoing_trace is None or incoming_trace is not None and outgoing < incoming + TICK_NS // MILLISECOND_NS
                or commit is not None and outgoing_trace[0] > commit):
            excluded.append("unverified_outgoing_interval")
            outgoing_trace = None
        if (previous is None or commit is None or plan is None or not previous < commit <= plan
                or (closing_commit is not None and plan >= closing_commit)):
            excluded.append("missing_duplicate_or_unordered_owner_facts")
        publication = [outgoing_trace[0], commit] if outgoing_trace is not None and commit is not None else None
        relevant_frames = [frame for frame in frames[head]
                           if closing_commit is None or frame["presentationNs"] < closing_commit]
        candidates = [gap for gap in gaps if plan is None or gap >= plan]
        inputs = dict(runId=run, upid=upid, session=session, head=head, incomingStartNs=incoming_trace,
                      publicationNs=publication, previousCommitFactsNs=previous, commitFactsNs=commit,
                      planNs=plan, progressGapsNs=candidates, exclusionReasons=excluded)
        row = measure_move(inputs, relevant_frames, refresh)
        first_frame = next((frame for frame in relevant_frames
                            if frame["presentationNs"] == row["presentationNs"]), None)
        row["pose"] = first_frame["pose"] if first_frame is not None else None
        row.update({key: move.get(key) for key in ("x", "y", "direction", "wrapX", "wrapY", "tailX", "tailY")})
        if row["complete"] and not _conserves_elapsed(row):
            row.update(complete=False, dominant=None)
            row["exclusionReasons"].append("elapsed_time_does_not_reconcile")
        rows.append(row)
        if plan is not None and start is not None and end is not None:
            legacy_input = inputs | {"progressGapsNs": [gap for gap in candidates if start <= gap < end]}
            first_legacy = _first_progress(legacy_input, [frame for frame in frames[head]
                                                          if start <= frame["presentationNs"] < end], [])
            if first_legacy and first_legacy["presentationNs"] >= plan:
                legacy_motion.append(first_legacy["presentationNs"] - plan)
        prior_outgoing = outgoing

    ticks = [_ordered_values(commits, head) for head in range(first, heads.stop + 1)]
    if any(a is None or b is None or b <= a for a, b in zip(ticks, ticks[1:])):
        errors.add("missing or unordered tick facts in the original window")
    displays = [stamp for stamp, _ in presentations if _in_window(stamp, start or 0, end or 0)]
    if len(displays) != len(set(displays)):
        errors.add("ambiguous app display order")
    if any(not row["complete"] for row in rows):
        errors.add("missing complete coverage of the 192 measured transitions")
    result = classify_repeat(rows)
    if errors:
        result.update(status="incomplete", complete=False, dominant=None)
    summarize = legacy.timing_summary
    return dict(runId=run, profile=attempt["profile"], repeat=attempt["repeat"], refreshNs=refresh,
                rows=rows, classification=result, coverageErrors=sorted(errors), frameCounts=dict(counts),
                health=health, clockOffsetBoundsNs=clock, firstHead=first, closingHead=heads.stop,
                tickIntervals=summarize([b - a for a, b in zip(ticks, ticks[1:])
                                         if a is not None and b is not None and a < b], refresh),
                planToMotion=summarize(legacy_motion, refresh),
                displayGaps=summarize([b - a for a, b in zip(displays, displays[1:]) if a < b], refresh),
                measurementWindowNs=end - start if start is not None and end is not None else None)


def _map_millis(value, clock):
    if type(value) is not int or clock is None:
        return None
    start = value * MILLISECOND_NS
    return [start + clock[0], start + MILLISECOND_NS - 1 + clock[1]]


def _conserves_elapsed(row):
    lower, upper = row["totalBoundsNs"]
    return sum(stage[0] for stage in row["stageBoundsNs"]) <= lower <= upper <= sum(
        stage[1] for stage in row["stageBoundsNs"]
    )


def analyze_run(folder: Path) -> dict:
    """Load an attempt, compare captured identities, and save both query tables locally."""
    legacy = t020_helpers()
    attempt = json.loads((folder / "attempt.json").read_text(encoding="utf-8-sig"))
    fixture = json.loads((folder / "fixture.json").read_text(encoding="utf-8-sig"))
    trace = folder / "replay.pftrace"
    legacy.require(attempt["traceSha256"] == legacy.sha256(trace), "Trace identity changed")
    processor = checked_processor()
    events = query(processor, trace, "events.sql", folder / "events.csv")
    frames = query(processor, trace, "frames.sql", folder / "frames.csv")
    return analyze_evidence(attempt, fixture, events, frames)


def classify_repeat(rows: list[dict]) -> dict:
    """Classify one repeat after the caller supplies all expected rows, including gaps."""
    flagged = [row for row in rows if row["slow"] is True]
    ambiguous = [row for row in rows if row["slow"] is None]
    definite_wins = {stage: sum(row["dominant"] == stage for row in flagged) for stage in STAGES}
    # Counting an optional definite win would improve the ratio. Every other
    # optionally flagged row could lower it, even if the row might favor this stage.
    worst_case_denominator = {
        stage: len(flagged) + sum(row["dominant"] != stage for row in ambiguous)
        for stage in STAGES
    }
    complete_rows = sum(row["complete"] for row in rows)
    complete = bool(rows) and complete_rows == len(rows)
    dominant = None
    if not complete:
        status = "incomplete"
    elif len(flagged) < 10:
        status = "insufficient_slow_moves"
    else:
        dominant = next((stage for stage in STAGES
                         if 2 * definite_wins[stage] > worst_case_denominator[stage]), None)
        status = "dominant" if dominant else "mixed"
    return dict(status=status, complete=complete, dominant=dominant, rowCount=len(rows),
                completeRows=complete_rows, definitelyFlagged=len(flagged),
                possiblyFlagged=len(flagged) + len(ambiguous), definiteWins=definite_wins,
                worstCaseDenominator=worst_case_denominator)


def classify_profile(repeats: list[dict]) -> dict:
    """Require agreement in both complete repeats of one device profile."""
    return _classify_pair(repeats)


def classify_profiles(profiles: dict) -> dict:
    """Require agreement between the phone and tablet profiles."""
    return _classify_pair(list(profiles.values()) if profiles.keys() == {"phone", "tablet"} else [])


def _classify_pair(results):
    if len(results) != 2 or not all(result["complete"] for result in results):
        return dict(status="incomplete", complete=False, dominant=None)
    first, second = results
    if first["status"] == second["status"] and first["dominant"] == second["dominant"]:
        return dict(status=first["status"], complete=True, dominant=first["dominant"])
    return dict(status="mixed", complete=True, dominant=None)
