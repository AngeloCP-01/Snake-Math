"""Apply the pre-registered T-015 exposure and comparison gates."""

import argparse
from datetime import datetime
import json
from math import ceil
from pathlib import Path


DOWN = "DOWN:straight:4_copy"


def upload_signature(gap_ns, overlap_ns, render_associations):
    return gap_ns > 500_000_000 and 2 * overlap_ns > gap_ns and render_associations == 1


def matched_down(gaps):
    elapsed = uploads = over100 = over500 = 0
    durations = []
    for duration, upload in gaps:
        durations.append(duration)
        elapsed += duration
        uploads += int(upload)
        over100 += duration > 100_000_000
        over500 += duration > 500_000_000
        if elapsed >= 25_000_000_000:
            break
    seconds = elapsed / 1e9
    durations.sort()
    timing = {f"p{p}Ms": durations[ceil(len(durations) * p / 100) - 1] / 1e6 if durations else None
              for p in (50, 95, 99)}
    return dict(seconds=seconds, qualified=seconds >= 25, uploadCount=uploads,
                count=len(durations), **timing, maxMs=durations[-1] / 1e6 if durations else None,
                over100=over100, over500=over500,
                over100PerMinute=60 * over100 / seconds if seconds else None,
                over500PerMinute=60 * over500 / seconds if seconds else None,
                uploadPerMinute=60 * uploads / seconds if seconds else None)


def qualify(metrics):
    strata = metrics.get("exposureByStratumSeconds", {})
    crossings = {name.split(":")[0] for name in strata if name.endswith(":head_crossing")}
    return (metrics.get("eligibleSeconds", 0) >= 100
            and metrics["matchedDown"]["qualified"]
            and any(":turn:" in name for name in strata)
            and bool(crossings & {"LEFT", "RIGHT"})
            and bool(crossings & {"UP", "DOWN"}))


def evaluate_candidate(first, candidates, restored):
    arms = [first, *candidates, restored]
    if len(candidates) != 2 or not all(arm and arm["qualified"] for arm in arms):
        return dict(pacing="inconclusive", upload="inconclusive")
    pacing = all(run["gaps"]["p95Ms"] <= 50 and run["gaps"]["p99Ms"] <= 83.4
                 and run["gaps"]["over500"] == 0
                 and all(run["gaps"]["over100PerMinute"] < control["gaps"]["over100PerMinute"]
                         for control in (first, restored)) for run in candidates)
    uploads = [run.get("uploadSignatureCount", run["matchedDown"]["uploadCount"]) for run in candidates]
    control_uploads = [run["matchedDown"]["uploadCount"] for run in (first, restored)]
    ambiguous_freeze = any(gap["gapNs"] > 500_000_000 and
                           str(gap["nextDraw"].get("render_associations")) != "1"
                           for run in candidates for gap in run.get("longGaps", []))
    clean_controls = all(control_uploads) and not ambiguous_freeze
    return dict(pacing="pass" if pacing else "fail",
                upload="fail" if any(uploads) else "pass" if clean_controls else "inconclusive")


def compare(register):
    registration = json.loads(register.read_text(encoding="utf-8"))
    attempts = registration["attempts"]
    excluded = []
    if "selectedSeries" in registration:
        excluded = [a for a in attempts if a.get("series") != registration["selectedSeries"]]
        attempts = [a for a in attempts if a.get("series") == registration["selectedSeries"]]
    expected = {
        "clip": [("clip-reference", "reference"), ("clip-probe", "shaded_unclipped"),
                 ("clip-restored", "reference")],
        "candidate": [("candidate-reference", "reference"), ("candidate-first", "visible_shading"),
                      ("candidate-repeat", "visible_shading"), ("candidate-restored", "reference")],
    }
    result = {"unselectedAttempts": excluded}
    for pair, roles in expected.items():
        series = [a for a in attempts if a["role"] in {role for role, _ in roles}]
        present = [(a["role"], a["mode"]) for a in series]
        if present != roles:
            result[pair] = dict(status="inconclusive", registered=present)
            continue
        build = "measured" if pair == "clip" else "t015"
        identities = set()
        arms = []
        latest_start = None
        for entry in series:
            folder = register.parent / "receipts" / entry["runId"]
            try:
                manifest = json.loads((folder / "manifest.json").read_text(encoding="utf-8"))
                attempt = json.loads((folder / "attempt.json").read_text(encoding="utf-8"))
                metrics = json.loads((folder / "metrics-parse-clean.json").read_text(encoding="utf-8"))
            except FileNotFoundError:
                arms.append(None)
                continue
            started = datetime.fromisoformat(manifest["startedUtc"])
            if latest_start is not None and started <= latest_start:
                raise ValueError(f"Out-of-order capture in {pair}")
            latest_start = started
            if (attempt["status"] != "captured" or (folder / "qualification-failure.json").exists()):
                arms.append(None)
                continue
            if (manifest["runId"], manifest["role"], manifest["pair"], manifest["mode"],
                    manifest["replayRoute"], manifest["seconds"], manifest["chunkSeconds"]) != (
                    entry["runId"], entry["role"], build, entry["mode"], "two_axis_wrap", 215, 7):
                raise ValueError(f"Unexpected attempt manifest for {entry['runId']}")
            if (metrics.get("runId"), metrics.get("mode")) != (entry["runId"], entry["mode"]):
                raise ValueError(f"Unexpected metrics identity for {entry['runId']}")
            identities.add((manifest["serial"], manifest["appSha256"], manifest["companionSha256"]))
            arms.append(dict(metrics, qualified=qualify(metrics)))
        if len(identities) > 1:
            raise ValueError(f"Mixed devices or APKs in {pair}")
        if pair == "candidate":
            verdict = evaluate_candidate(arms[0], arms[1:3], arms[3])
        else:
            verdict = dict(status="inconclusive")
            if all(a and a["qualified"] for a in arms):
                controls = [arms[0]["matchedDown"], arms[2]["matchedDown"]]
                probe = arms[1]["matchedDown"]
                verdict = dict(status="observed",
                               lowerUploadRateThanBoth=all(probe["uploadPerMinute"] < c["uploadPerMinute"] for c in controls),
                               recurringControlUpload=all(c["uploadCount"] > 0 for c in controls))
        result[pair] = dict(verdict, arms=arms)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("register", type=Path)
    print(json.dumps(compare(parser.parse_args().register), indent=2))
