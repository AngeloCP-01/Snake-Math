"""Offline T-022 scoring. All input times are integer nanoseconds."""

from itertools import pairwise


TOLERANCE_NS = 100_000


def _validate_window(stamps, start, end):
    if any(type(t) is not int for t in (start, end, *stamps)):
        raise ValueError("Expected integer timestamps")
    if len(stamps) < 2 or not stamps[0] <= start < end <= stamps[-1]:
        raise ValueError("Missing presentation anchors or nonpositive measurement window")
    if any(a >= b for a, b in pairwise(stamps)):
        raise ValueError("Expected unique chronological presentations")


def excess_ns(stamps: list[int], start: int, end: int, refresh: int) -> int:
    _validate_window(stamps, start, end)
    if type(refresh) is not int or refresh <= 0:
        raise ValueError("Expected a positive refresh period")
    threshold = 2 * refresh + TOLERANCE_NS
    return sum(max(0, min(b, end) - max(start, a + threshold)) for a, b in pairwise(stamps))


def pose_gaps_ns(stamps, snake_poses, start, end) -> list[int]:
    """Count full overlapping gaps. A repeated display cannot close a changed-pose gap."""
    _validate_window(stamps, start, end)
    if len(stamps) != len(snake_poses) or None in snake_poses:
        raise ValueError("Expected a known snake pose at each presentation")
    changes = [stamps[0]]
    for stamp, (before, after) in zip(stamps[1:], pairwise(snake_poses)):
        if before != after:
            changes.append(stamp)
    if changes[-1] < end:
        raise ValueError("Missing changed snake pose at or after measurement end")
    return [b - a for a, b in pairwise(changes) if a < end and b > start]


def _validate_exposure(excess, active):
    if type(excess) is not int or type(active) is not int or active <= 0 or not 0 <= excess <= active:
        raise ValueError("Expected positive active time and excess within measured duration")


def meets_ratio(baseline: tuple[int, int], candidates: dict[str, tuple[int, int]]) -> bool | None:
    """Compare (excess, active) rates without rounding. None indicates insufficient A excess."""
    if set(candidates) != set("CDE"):
        raise ValueError("Expected exactly C, D and E")
    _validate_exposure(*baseline)
    for sample in candidates.values():
        _validate_exposure(*sample)
    lost, duration = baseline
    if lost < 1_000_000_000:
        return None
    return all(100 * excess * duration <= lost * active for excess, active in candidates.values())


def absolute_targets(intervals, pose_gaps, ticks, motion, refresh, *, turns_ok, no_catch_up) -> dict[str, bool]:
    """Score one fully observed replay. None in motion means a proven missed plan."""
    if not intervals or not pose_gaps or len(ticks) != 192 or len(motion) != 192:
        raise ValueError("Incomplete display, tick or motion observations")
    if any(type(t) is not int or t <= 0 for t in (refresh, *intervals, *pose_gaps, *ticks)):
        raise ValueError("Expected positive timing intervals")
    if any(t is not None and (type(t) is not int or t < 0) for t in motion):
        raise ValueError("Expected nonnegative latencies or proven misses")
    if type(turns_ok) is not bool or type(no_catch_up) is not bool:
        raise ValueError("Missing turn or timing evidence")

    one = refresh + TOLERANCE_NS
    two = 2 * refresh + TOLERANCE_NS
    tick_p95 = sorted(ticks)[(95 * len(ticks) - 1) // 100]
    return dict(
        oneRefresh=100 * sum(t <= one for t in intervals) >= 95 * len(intervals),
        twoRefreshes=100 * sum(t <= two for t in intervals) >= 99 * len(intervals),
        displayGaps=max(intervals) <= 100_000_000,
        poseGaps=max(pose_gaps) <= 100_000_000,
        tickP95=abs(tick_p95 - 240_000_000) <= one,
        firstMotion=all(t is not None and t <= two for t in motion),
        turns=turns_ok,
        noCatchUp=no_catch_up,
    )


TARGETS = {"oneRefresh", "twoRefreshes", "displayGaps", "poseGaps",
           "tickP95", "firstMotion", "turns", "noCatchUp"}


def _compare_pair(profile, repeat, scenes):
    observations = {}
    samples = {}
    verdicts = {}
    for scene, run in sorted(scenes.items()):
        if run.get("coverageErrors") != []:
            continue
        excess, active = run["excessNs"], run["activeNs"]
        _validate_exposure(excess, active)
        observations[scene] = dict(excessNs=excess, activeNs=active)
        samples[scene] = (excess, active)
        if scene in ("C", "D", "E"):
            checks = run["absoluteTargets"]
            if set(checks) != TARGETS or any(type(value) is not bool for value in checks.values()):
                raise ValueError("Expected a verdict for each absolute target")
            verdicts[scene] = all(checks.values())

    ratio = absolute = None
    if len(samples) == 5:
        ratio = meets_ratio(samples["A"], {scene: samples[scene] for scene in "CDE"})
        absolute = all(verdicts.values())
    return dict(profile=profile, repeat=repeat, observations=observations,
                ratio=ratio, absolute=absolute, absoluteByScene=verdicts)


def compare_series(runs) -> dict:
    """Group timed runs by profile and repeat. Only an explicit empty coverageErrors list qualifies."""
    groups = {(profile, repeat): {} for profile in ("phone", "tablet") for repeat in (1, 2)}
    seen_ids = set()
    for run in runs:
        key = (run["profile"], run["repeat"])
        scene = run["scene"]
        if type(key[1]) is not int or key not in groups or scene not in set("ABCDE"):
            raise ValueError("Invalid timed slot")
        if scene in groups[key]:
            raise ValueError("Duplicate timed slot")
        if "runId" in run:
            if run["runId"] in seen_ids:
                raise ValueError("Duplicate timed run ID")
            seen_ids.add(run["runId"])
        groups[key][scene] = run

    pairs = [_compare_pair(*key, scenes) for key, scenes in groups.items()]
    complete = all(len(pair["observations"]) == 5 for pair in pairs)
    supported = None
    if complete and all(pair["ratio"] is not None for pair in pairs):
        supported = all(pair["ratio"] and pair["absolute"] for pair in pairs)
    return dict(complete=complete, supportsCandidate=supported, pairs=pairs)
