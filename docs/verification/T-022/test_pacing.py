import unittest

from pacing import absolute_targets, compare_series, excess_ns, meets_ratio, pose_gaps_ns


class PresentationTest(unittest.TestCase):
    def test_clipped_excess(self):
        self.assertEqual(excess_ns([0, 50_000_000, 100_000_000], 30_000_000, 80_000_000, 10_000_000), 29_900_000)
        self.assertEqual(excess_ns([0, 20_100_000], 0, 20_100_000, 10_000_000), 0)
        with self.assertRaises(ValueError):
            excess_ns([1, 30_000_000], 0, 30_000_000, 10_000_000)

    def test_window_inside_a_freeze(self):
        self.assertEqual(excess_ns([0, 100_000_000], 30_000_000, 80_000_000, 10_000_000), 50_000_000)

    def test_invalid_presentations(self):
        for stamps in ([], [0], [0, 29], [0, 20, 10, 30], [0, 10, 10, 30], [0, 1.5, 30]):
            with self.subTest(stamps=stamps), self.assertRaises(ValueError):
                excess_ns(stamps, 0, 30, 10_000_000)

    def test_nonpositive_durations(self):
        for start, end, refresh in [(1, 1, 10), (2, 1, 10), (0, 2, 0), (0, 2, -1)]:
            with self.subTest(values=(start, end, refresh)), self.assertRaises(ValueError):
                excess_ns([0, 2], start, end, refresh)

    def test_moving_grass_cannot_mask_repeated_snake_or_frozen_tail_of_window(self):
        # Each presentation has a different grass phase. Only the snake keys enter the gap calculation.
        stamps = [0, 50_000_000, 100_000_000, 110_000_000, 120_000_000]
        snake = [(3, 1), (3, 1), (3, 1), (3, 2), (3, 2)]
        with self.assertRaises(ValueError):
            pose_gaps_ns(stamps, snake, 0, 120_000_000)
        self.assertEqual(pose_gaps_ns(stamps, snake, 0, 110_000_000), [110_000_000])
        self.assertEqual(pose_gaps_ns(stamps + [240_000_000], snake + [(3, 3)], 0, 120_000_000),
                         [110_000_000, 130_000_000])

    def test_unknown_pose_coverage(self):
        for snake in [(1, 2), (1, None, 2)]:
            with self.subTest(snake=snake), self.assertRaises(ValueError):
                pose_gaps_ns([0, 10, 20], snake, 0, 20)


class RatioTest(unittest.TestCase):
    def setUp(self):
        self.baseline = (1_000_000_000, 50_000_000_000)
        self.candidates = {scene: (10_000_000, 50_000_000_000) for scene in "CDE"}

    def test_boundary_and_heavier_load(self):
        self.assertIs(meets_ratio(self.baseline, self.candidates), True)
        self.candidates["E"] = (10_000_001, 50_000_000_000)
        self.assertIs(meets_ratio(self.baseline, self.candidates), False)

    def test_short_baseline_stays_open(self):
        self.assertIsNone(meets_ratio((999_999_999, 50_000_000_000), self.candidates))

    def test_unequal_exposure(self):
        self.candidates["D"] = (20_000_000, 100_000_000_000)
        self.assertIs(meets_ratio(self.baseline, self.candidates), True)
        self.candidates["C"] = (5_000_000, 24_999_999_999)
        self.assertIs(meets_ratio(self.baseline, self.candidates), False)

    def test_zero_observed_excess(self):
        self.assertIs(meets_ratio(self.baseline, dict.fromkeys("CDE", (0, 50_000_000_000))), True)

    def test_exactly_c_d_e(self):
        for keys in ["CD", "BCDE", "BDE"]:
            with self.subTest(keys=keys), self.assertRaises(ValueError):
                meets_ratio(self.baseline, dict.fromkeys(keys, (0, 50_000_000_000)))

    def test_invalid_exposure_even_when_baseline_is_short(self):
        for bad in [(0, 0), (0, -1), (-1, 1), (2, 1), (1, 1.5)]:
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                meets_ratio(bad, self.candidates)
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                meets_ratio((0, 1), {**self.candidates, "E": bad})


class AbsoluteTest(unittest.TestCase):
    def score(self, **overrides):
        sample = dict(
            intervals=[10_100_000] * 95 + [20_100_000] * 4 + [100_000_000],
            pose_gaps=[100_000_000],
            ticks=[250_100_000] * 183 + [300_000_000] * 9,
            motion=[20_100_000] * 192,
            refresh=10_000_000,
            turns_ok=True,
            no_catch_up=True,
        )
        return absolute_targets(**(sample | overrides))

    def test_inclusive_thresholds_and_nearest_rank(self):
        self.assertEqual(self.score(), dict(
            oneRefresh=True, twoRefreshes=True, displayGaps=True, poseGaps=True,
            tickP95=True, firstMotion=True, turns=True, noCatchUp=True,
        ))

    def test_each_target_can_fail_independently(self):
        cases = {
            "oneRefresh": dict(intervals=[10_100_000] * 94 + [10_100_001] * 6),
            "twoRefreshes": dict(intervals=[10_100_000] * 98 + [20_100_001] * 2),
            "displayGaps": dict(intervals=[10_100_000] * 99 + [100_000_001]),
            "poseGaps": dict(pose_gaps=[100_000_001]),
            "tickP95": dict(ticks=[240_000_000] * 182 + [250_100_001] * 10),
            "firstMotion": dict(motion=[20_100_000] * 191 + [20_100_001]),
            "turns": dict(turns_ok=False),
            "noCatchUp": dict(no_catch_up=False),
        }
        for target, overrides in cases.items():
            with self.subTest(target=target):
                result = self.score(**overrides)
                self.assertEqual([key for key, passed in result.items() if not passed], [target])

    def test_too_early_tick(self):
        self.assertIs(self.score(ticks=[229_899_999] * 192).get("tickP95"), False)

    def test_proven_missing_motion_fails_the_target(self):
        self.assertIs(self.score(motion=[10_000_000] * 191 + [None]).get("firstMotion"), False)

    def test_incomplete_or_inconsistent_observations(self):
        for malformed in [dict(intervals=[]), dict(pose_gaps=[]), dict(ticks=[1] * 191),
                          dict(motion=[1] * 191), dict(motion=[-1] * 192), dict(refresh=0),
                          dict(turns_ok=None), dict(no_catch_up=None)]:
            with self.subTest(field=next(iter(malformed))), self.assertRaises(ValueError):
                self.score(**malformed)


class SeriesTest(unittest.TestCase):
    def setUp(self):
        self.runs = [
            dict(profile=profile, repeat=repeat, scene=scene, coverageErrors=[],
                 excessNs=1_000_000_000 if scene == "A" else 0, activeNs=50_000_000_000,
                 absoluteTargets=dict(oneRefresh=True, twoRefreshes=True, displayGaps=True,
                                      poseGaps=True, tickP95=True, firstMotion=True,
                                      turns=True, noCatchUp=True))
            for profile in ["phone", "tablet"] for repeat in [1, 2] for scene in "ABCDE"
        ]

    def test_success_with_zero_observed_over_known_duration_and_b_ignored(self):
        self.runs[1]["absoluteTargets"]["turns"] = False
        result = compare_series(self.runs)
        self.assertIs(result.get("complete"), True)
        self.assertIs(result["supportsCandidate"], True)
        self.assertEqual(result["pairs"][0]["observations"]["E"], dict(excessNs=0, activeNs=50_000_000_000))

    def test_one_heavier_load_fails_a_complete_series_without_pooling(self):
        self.runs[-1]["excessNs"] = 10_000_001
        result = compare_series(self.runs)
        self.assertIs(result.get("complete"), True)
        self.assertIs(result["supportsCandidate"], False)
        self.assertEqual([(p["profile"], p["repeat"], p["ratio"], p["absolute"]) for p in result["pairs"]],
                         [("phone", 1, True, True), ("phone", 2, True, True),
                          ("tablet", 1, True, True), ("tablet", 2, False, True)])

    def test_proven_miss_retained_in_absolute_result(self):
        self.runs[4]["absoluteTargets"]["firstMotion"] = False
        result = compare_series(self.runs)
        self.assertIs(result.get("complete"), True)
        self.assertIs(result["supportsCandidate"], False)
        self.assertIs(result["pairs"][0]["absolute"], False)
        self.assertIs(result["pairs"][0]["ratio"], True)

    def test_lost_packets_exclude_one_run_and_leave_other_pairs_intact(self):
        self.runs[4]["coverageErrors"] = ["packet loss"]
        result = compare_series(self.runs)
        self.assertIs(result.get("complete"), False)
        self.assertIsNone(result["supportsCandidate"])
        pair = result["pairs"][0]
        self.assertNotIn("E", pair["observations"])
        self.assertIsNone(pair["absolute"])
        self.assertIsNone(pair["ratio"])
        self.assertIs(result["pairs"][1]["ratio"], True)

    def test_short_baseline_remains_open_in_complete_series(self):
        self.runs[0]["excessNs"] = 999_999_999
        result = compare_series(self.runs)
        self.assertIs(result.get("complete"), True)
        self.assertIsNone(result["pairs"][0]["ratio"])
        self.assertIsNone(result["supportsCandidate"])

    def test_incomplete_series(self):
        for runs in [self.runs[:-1], self.runs[2:], []]:
            with self.subTest(size=len(runs)):
                self.assertIs(compare_series(runs).get("complete"), False)

    def test_duplicate_slot_or_invalid_identity(self):
        for extra in [{}, dict(profile="unknown"), dict(repeat=3), dict(scene="F")]:
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                compare_series(self.runs + [self.runs[0] | extra])

    def test_missing_target_never_passes(self):
        del self.runs[2]["absoluteTargets"]["firstMotion"]
        with self.assertRaises(ValueError):
            compare_series(self.runs)

    def test_reused_run_id_across_slots(self):
        self.runs[0]["runId"] = self.runs[-1]["runId"] = "same"
        with self.assertRaises(ValueError):
            compare_series(self.runs)

    def test_unknown_coverage_is_not_a_clean_trace(self):
        self.runs[0]["coverageErrors"] = None
        self.assertIs(compare_series(self.runs)["complete"], False)
