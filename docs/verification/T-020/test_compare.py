import unittest

from compare import active_refresh, complete_series, eligible_ratio, summarize_run, timing_summary


class CompareTest(unittest.TestCase):
    def fixtures(self):
        return [
            dict(run_id="fresh", mode="canvas_mesh", session=1, upid=6, head=head,
                 phase=phase, presented=stamp, eligible=1, copies=1, paths=0, calls=2, triangles=10)
            for head, phase, stamp in [(31, 1000, 1), (31, 5000, 17), (32, 1000, 34), (32, 5000, 51)]
        ]

    def evaluate(self, frames):
        return summarize_run(frames, run_id="fresh", mode="canvas_mesh", session=1, upid=6,
                             start=0, end=60, first_head=31, moves=2, refresh=16.666667)

    def test_matching_frames_measure_motion(self):
        data = self.evaluate(self.fixtures())
        self.assertEqual([], data["coverageErrors"])
        self.assertEqual(3, data["intervals"]["count"])

    def test_detects_wrong_or_stale_renderer_and_session(self):
        for key, invalid in [("run_id", "stale"), ("mode", "reference"), ("session", 2), ("upid", 7)]:
            with self.subTest(key=key):
                frames = self.fixtures()
                frames[1][key] = invalid
                data = self.evaluate(frames)
                self.assertTrue(data["coverageErrors"])
                self.assertEqual(1, data["intervals"]["count"])

    def test_missing_and_frozen_positions_fail_coverage(self):
        self.assertTrue(self.evaluate(self.fixtures()[:2])["coverageErrors"])
        frames = self.fixtures()
        frames[1]["phase"] = frames[0]["phase"]
        frames[3]["phase"] = frames[2]["phase"]
        self.assertEqual(2, self.evaluate(frames)["repeatedPoses"])
        self.assertTrue(self.evaluate(frames)["coverageErrors"])

    def test_duplicate_presentations_do_not_make_motion_smooth(self):
        frames = [dict(self.fixtures()[0], head=31 + tick, phase=min(step + 1, 2),
                       presented=tick * 240_000_000 + step * 16_666_666 + 1)
                  for tick in range(2) for step in range(14)]
        data = summarize_run(frames, run_id="fresh", mode="canvas_mesh", session=1, upid=6,
                             start=0, end=480_000_000, first_head=31, moves=2, refresh=16_666_666)
        self.assertEqual(0, data["intervals"]["above100ms"])
        self.assertEqual(1, data["motionIntervals"]["above100ms"])
        self.assertEqual(24, data["repeatedPoses"])

    def test_absent_work_does_not_hide_stall(self):
        frames = self.fixtures()
        frames[-1]["presented"] = 101_000_061
        frames[-1]["calls"] = None
        data = summarize_run(frames, run_id="fresh", mode="canvas_mesh", session=1, upid=6,
                             start=0, end=102_000_000, first_head=31, moves=2, refresh=16_666_667)
        self.assertTrue(data["coverageErrors"])
        self.assertEqual(1, data["intervals"]["above100ms"])

    def test_unmatched_draw_does_not_hide_actual_presentation(self):
        frames = self.fixtures()
        frames[1].update(run_id=None, mode=None, head=None, session=None, phase=None, eligible=None)
        frames[1]["presented"] = 100_000_010
        frames[2]["presented"] = 200_000_020
        frames[3]["presented"] = 200_000_030
        data = summarize_run(frames, run_id="fresh", mode="canvas_mesh", session=1, upid=6,
                             start=0, end=310_000_031, first_head=31, moves=2, refresh=16_666_667)
        self.assertEqual(2, data["intervals"]["above100ms"])
        self.assertGreater(data["unpresentedEndMs"], 100)
        self.assertTrue(data["coverageErrors"])

    def test_reads_active_api34_and_api36_display_rate(self):
        self.assertEqual(60.000004, active_refresh(
            "mActiveSfDisplayMode=DisplayMode{id=0, width=1440, height=3120, refreshRate=60.000004, dpiX=420.0}"))
        self.assertEqual(60.0, active_refresh(
            "mActiveModeId=2\n{ id=1, width=2560, vsyncRate=90.0 } {id=2, width=2560, vsyncRate=60.0}"))

    def test_complete_series_demands_both_profiles_and_one_build(self):
        from compare import MODES, PLACEMENTS, PROFILES
        results = [dict(profile=profile, placement=placement, repeat=repeat, mode=mode,
                        runId=str(index), build="same", hardware=profile, coverageErrors=[])
                   for index, (profile, placement, repeat, mode) in enumerate(
                       (p, r, i, m) for p in PROFILES for r in PLACEMENTS for i in (1, 2) for m in MODES)]
        self.assertTrue(complete_series(results))
        self.assertFalse(complete_series(results[:16] * 2))
        self.assertFalse(complete_series([dict(results[0], build="other"), *results[1:]]))

    def test_refresh_rounding_and_strict_stall_boundaries(self):
        refresh = 16_666_667
        durations = [refresh - 1, refresh, refresh + 100_000, refresh + 100_001,
                     2 * refresh - 1, 2 * refresh + 100_000, 2 * refresh + 100_001,
                     100_000_000, 100_000_001, 500_000_000, 500_000_001]
        data = timing_summary(durations, refresh)
        self.assertEqual(3, data["oneRefresh"])
        self.assertEqual(6, data["twoRefreshes"])
        self.assertEqual(3, data["above100ms"])
        self.assertEqual(1, data["above500ms"])

    def test_only_two_matched_nonzero_baselines_can_establish_tenfold(self):
        def sample(repeat, count, exposure=60e9, mode="reference", placement="wrap_xy"):
            return dict(repeat=repeat, mode=mode, profile="phone", placement=placement, coverageErrors=[],
                        build="same-pair", hardware="same-emulator", activeNs=exposure,
                        intervals=dict(above100ms=count))

        a, b = [sample(i, 10) for i in (1, 2)]
        c, d = [sample(i, 1, mode="canvas_mesh") for i in (1, 2)]
        self.assertTrue(eligible_ratio([a, b, c, d])["tenfold"])
        self.assertFalse(eligible_ratio([a, b, c, dict(d, intervals=dict(above100ms=2))])["tenfold"])
        for invalid in [dict(b, intervals=dict(above100ms=0)), dict(b, activeNs=0),
                        dict(b, build="other"), dict(b, coverageErrors=["missing"])]:
            self.assertIsNone(eligible_ratio([a, invalid, c, d]))
        self.assertIsNone(eligible_ratio([a, c, d]))


if __name__ == "__main__":
    unittest.main()
