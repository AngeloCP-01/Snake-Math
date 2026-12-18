"""Calculate position-weighted pacing and evaluate the predeclared diagnosis triggers."""

import argparse
from collections import Counter
from fractions import Fraction
import json

from inspect_release import visit_folder, write

from verify_run import SAMSUNG, TARGETS, require


def position_statistics(gaps):
    require(set(gaps) == set(range(1, 97)) and all(gaps.values()), "Incomplete comparison positions")
    mass = Counter()
    above100 = above500 = 0
    for values in gaps.values():
        require(all(type(gap) is int and gap > 0 for gap in values), "Invalid presentation gap")
        rate = Fraction(60_000_000_000, 96 * sum(values))
        above100 += rate * sum(gap > 100_000_000 for gap in values)
        above500 += rate * sum(gap > 500_000_000 for gap in values)
        for gap, count in Counter(values).items():
            mass[gap] += Fraction(count, 96 * len(values))

    cumulative = 0
    targets = iter((50, 95, 99))
    target = next(targets)
    percentiles = {}
    for gap in sorted(mass):
        cumulative += mass[gap]
        while target is not None and 100 * cumulative >= target:
            percentiles[f"p{target}Ns"] = gap
            target = next(targets, None)
        if target is None:
            break
    return dict(percentiles, maxNs=max(mass), over100PerMinute=float(above100),
                over500PerMinute=float(above500), rate100Ratio=tuple(Fraction(above100).as_integer_ratio()))


def rate100(run):
    if "rate100Ratio" in run:
        return Fraction(*run["rate100Ratio"])
    return Fraction(str(run["over100PerMinute"]))


def distribution(values):
    ordered = sorted(values)
    if not ordered:
        return {}
    duration = sum(ordered)
    durations = {f"p{p}Ns": ordered[(p * len(ordered) + 99) // 100 - 1] for p in (50, 95, 99)}
    counts = {threshold: sum(value > threshold * 1_000_000 for value in ordered) for threshold in (100, 500)}
    return dict(durations, maxNs=ordered[-1], durationNs=duration, count=len(ordered),
                over100=counts[100], over500=counts[500], over100PerMinute=counts[100] * 60e9 / duration,
                over500PerMinute=counts[500] * 60e9 / duration)


def corresponding_work(inside, wrap, metric):
    fields = {"spot": ("s", "sp"), "head": ("h", "hp"),
              "layerSubmission": ("r", "su")}
    result = {}
    for key, gaps in wrap["positionGaps"].items():
        a, b = distribution(inside["positionGaps"][key]), distribution(gaps)
        field = "p95Ns" if metric == "p95" else "over100PerMinute"
        if b[field] <= a[field]:
            continue
        control = inside["positionWork"].get(key)
        exposed = wrap["positionWork"].get(key)
        if not control or not exposed:
            continue
        for operation, (count, duration) in fields.items():
            samples = Fraction(exposed[count], exposed["draws"]) - Fraction(control[count], control["draws"])
            nanos = Fraction(exposed[duration], exposed["draws"]) - Fraction(control[duration], control["draws"])
            if samples > 0 and nanos > 0:
                result.setdefault(operation, {})[key] = dict(samples=float(samples), nanos=float(nanos))
    return result


def decision(inside_first, inside_second, wrap_first, wrap_second):
    controls, wraps = (inside_first, inside_second), (wrap_first, wrap_second)
    require(
        [run["capturePass"] for run in controls] == [1, 2]
        and [run["capturePass"] for run in wraps] == [1, 2]
        and all(run["route"] == "inside" for run in controls)
        and wraps[0]["route"] == wraps[1]["route"] and wraps[0]["route"] in ("wrap_x", "wrap_y", "wrap_xy"),
        "Comparison pass or placement is not registered",
    )
    if not all(run["valid"] for run in (*controls, *wraps)):
        return dict(triggers=[], status="partial", reason="A required run lacked verified coverage")
    p95 = [wrap["p95Ns"] - inside["p95Ns"] for inside, wrap in zip(controls, wraps)]
    rates = [rate100(wrap) - rate100(inside) for inside, wrap in zip(controls, wraps)]
    triggers, evidence = [], {}
    for metric, met in (
        ("p95", all(delta * 60 >= 1_000_000_000 for delta in p95)),
        ("over100PerMinute", all(delta >= 2 for delta in rates)),
    ):
        if not met:
            continue
        first, second = [corresponding_work(inside, wrap, metric) for inside, wrap in zip(controls, wraps)]
        same_positions = {operation: sorted(set(first[operation]) & set(second[operation]))
                          for operation in sorted(first.keys() & second.keys())}
        if any(same_positions.get(operation) for operation in ("spot", "head")):
            triggers.append(metric)
        evidence[metric] = dict(first=first, second=second, sharedPositions=same_positions)
    return dict(status="supported" if triggers else "stop", triggers=triggers, workByMetric=evidence,
                p95ExcessNs=p95, rateExcess=[float(rate) for rate in rates],
                rateExcessRatios=[rate.as_integer_ratio() for rate in rates])


def diagnose(runs):
    routes = ["inside", "wrap_x", "wrap_y", "wrap_xy"]
    require([run["route"] for run in runs] == routes + routes[::-1]
            and [run["slot"] for run in runs] == list(range(1, 9))
            and [run["capturePass"] for run in runs] == [1] * 4 + [2] * 4
            and len({run["runId"] for run in runs}) == 8, "Diagnosis series order or IDs differ")
    if any(not run["valid"] for run in runs):
        return dict(status="partial", reason="Missing verified exposure or operation counts")
    results = {route: decision(runs[0], runs[7], runs[index], runs[7-index])
               for index, route in enumerate(routes[1:], 1)}
    supported = [route for route, result in results.items() if result["triggers"]]
    selected = max(supported, key=lambda route: (
        min(Fraction(*ratio) for ratio in results[route]["rateExcessRatios"]),
        min(results[route]["p95ExcessNs"]), -routes.index(route),
    ), default=None)
    return dict(status="supported" if selected else "stop", selected=selected, comparisons=results,
                table=[{key: run[key] for key in (
                    "runId", "route", "capturePass", "selectedNs", "broaderNs", "excludedNs", "wholeRun",
                    "p50Ns", "p95Ns", "p99Ns", "maxNs", "over100PerMinute", "over500PerMinute", "copyCounts",
                    "phaseExposureNs", "copyTransitions", "overruns",
                )} for run in runs])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--visit", type=int, choices=(1,), required=True)
    parser.add_argument("--device", choices=TARGETS, default=SAMSUNG.key)
    parser.add_argument("--retry-series", action="store_true")
    options = parser.parse_args()
    target = TARGETS[options.device]
    folder = target.evidence_folder(visit_folder(options.visit), options.retry_series)
    registered = json.loads((folder / "series.json").read_bytes())
    require(registered["model"] == target.model
            and all(item["serial"] == target.alias for item in registered["runs"]), "Wrong comparison device")
    metrics = []
    for item in registered["runs"]:
        path = folder / f"{item['runId']}-metrics.json"
        if not path.is_file():
            break
        record = json.loads(path.read_bytes())
        require(all(record.get(key) == value for key, value in item.items()), "Metrics do not match registration")
        metrics.append(record)
    decision_record = diagnose(metrics) if len(metrics) == 8 else dict(status="partial", reason="Missing registered runs")
    write(folder / "decision.json", decision_record)
    print(decision_record["status"])
