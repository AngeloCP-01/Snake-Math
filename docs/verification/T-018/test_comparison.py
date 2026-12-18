import unittest

from compare import corresponding_work, decision, diagnose, position_statistics


def run(route, capture_pass, p95, rate, work):
    return dict(route=route, capturePass=capture_pass, valid=True, p95Ns=p95, over100PerMinute=rate,
                positionWork={"24": work}, positionGaps={"24": [p95]})


class ComparisonTest(unittest.TestCase):
    def test_rank_uses_smaller_pass_delta_and_declared_axis_order(self):
        routes = ["inside", "wrap_x", "wrap_y", "wrap_xy"]
        control = dict(s=40, sp=100, h=1, hp=1, r=56, su=2, draws=1)
        extra = dict(control, s=80, sp=200)
        runs = []
        for index, route in enumerate(routes + routes[::-1], 1):
            interior = route == "inside"
            stats = run(route, 1 if index < 5 else 2, 10_000_000 if interior else 30_000_000,
                        0 if interior else 1, control if interior else extra)
            runs.append(dict(stats, runId=f"fresh-{index}", slot=index, selectedNs=1, broaderNs=1, excludedNs=0,
                             wholeRun={}, p50Ns=0, p99Ns=0, maxNs=0, over500PerMinute=0, copyCounts={},
                             phaseExposureNs={}, copyTransitions=0, overruns=0))
        self.assertEqual(diagnose(runs)["selected"], "wrap_x")
        runs[2]["over100PerMinute"] = 1.5
        self.assertEqual(diagnose(runs)["selected"], "wrap_x")
        runs[5]["over100PerMinute"] = 1.25
        self.assertEqual(diagnose(runs)["selected"], "wrap_y")
        with self.assertRaises(ValueError):
            diagnose(runs[::-1])

    def test_equal_position_mass_and_exact_percentile_boundary(self):
        gaps = {position: [10_000_000] * 100 for position in range(1, 97)}
        gaps[96] = [200_000_000]
        report = position_statistics(gaps)
        self.assertEqual(report["p95Ns"], 10_000_000)
        self.assertEqual(report["p99Ns"], 200_000_000)
        self.assertAlmostEqual(report["over100PerMinute"], 300 / 96)

    def test_different_winning_metrics_or_no_repeated_work_stops(self):
        control = dict(s=40, sp=100, h=1, hp=1, r=56, su=2, draws=1)
        first = run("inside", 1, 10_000_000, 1, control)
        second = run("inside", 2, 10_000_000, 1, control)
        extra = dict(control, s=80, sp=200)
        x1 = run("wrap_x", 1, 26_666_667, 2, extra)
        x2 = run("wrap_x", 2, 26_666_666, 3, extra)
        self.assertFalse(decision(first, second, x1, x2)["triggers"])
        x2["p95Ns"] += 1
        self.assertEqual(decision(first, second, x1, x2)["triggers"], ["p95"])
        x2["positionWork"] = {}
        self.assertFalse(decision(first, second, x1, x2)["triggers"])

    def test_wrong_pass_control_rejected(self):
        with self.assertRaises(ValueError):
            decision(run("inside", 2, 0, 0, {}), run("inside", 1, 0, 0, {}),
                     run("wrap_x", 1, 0, 0, {}), run("wrap_x", 2, 0, 0, {}))

    def test_work_uses_affected_position_and_per_draw_deltas(self):
        base = {"s": 40, "sp": 100, "h": 1, "hp": 5, "r": 56, "su": 150, "draws": 1}
        inside = dict(positionGaps={"24": [10], "25": [10]},
                      positionWork={"24": base, "25": base})
        wrap = dict(positionGaps={"24": [20], "25": [10]},
                    positionWork={"24": dict(base, s=160, sp=300, draws=2), "25": dict(base, s=80, sp=300)})
        evidence = corresponding_work(inside, wrap, "p95")
        self.assertEqual(evidence, {"spot": {"24": {"samples": 40.0, "nanos": 50.0}}})
        inside["positionWork"].pop("24")
        self.assertEqual(corresponding_work(inside, wrap, "p95"), {})
