import unittest

from compare import evaluate_candidate, matched_down, upload_signature


class ComparisonTest(unittest.TestCase):
    def test_upload_needs_a_strict_majority_and_over_500_ms(self):
        self.assertFalse(upload_signature(500_000_000, 499_000_000, 1))
        self.assertFalse(upload_signature(600_000_000, 300_000_000, 1))
        self.assertTrue(upload_signature(600_000_000, 301_000_000, 1))
        self.assertFalse(upload_signature(600_000_000, 301_000_000, 2))
        self.assertFalse(upload_signature(1_729_281_691, 0, 1))

    def test_matched_exposure_keeps_the_whole_straddling_gap(self):
        gaps = [(24_500_000_000, False), (600_000_000, True), (100_000_000, False)]
        result = matched_down(gaps)
        self.assertEqual(25.1, result["seconds"])
        self.assertEqual(1, result["uploadCount"])
        self.assertTrue(result["qualified"])
        self.assertFalse(matched_down(gaps[:1])["qualified"])

    def test_quiet_restored_control_and_failed_candidate_are_inconclusive(self):
        run = dict(qualified=True, gaps=dict(p95Ms=40, p99Ms=50, over100PerMinute=1, over500=0),
                   matchedDown=dict(uploadCount=0, qualified=True))
        control = dict(run, gaps=dict(run["gaps"], over100PerMinute=4),
                       matchedDown=dict(uploadCount=2, qualified=True))
        result = evaluate_candidate(control, [run, run], dict(control, matchedDown=run["matchedDown"]))
        self.assertEqual("inconclusive", result["upload"])
        self.assertEqual("pass", result["pacing"])
        self.assertEqual("inconclusive", evaluate_candidate(control, [run, None], control)["pacing"])

    def test_candidate_upload_outside_matched_window_and_ambiguous_freeze(self):
        clean = dict(qualified=True, gaps=dict(p95Ms=40, p99Ms=50, over100PerMinute=1, over500=0),
                     matchedDown=dict(uploadCount=0, qualified=True), uploadSignatureCount=0)
        control = dict(clean, gaps=dict(clean["gaps"], over100PerMinute=4),
                       matchedDown=dict(uploadCount=1, qualified=True))
        outside_window = dict(clean, uploadSignatureCount=1)
        self.assertEqual("fail", evaluate_candidate(control, [clean, outside_window], control)["upload"])
        uncertain = dict(clean, longGaps=[dict(gapNs=600_000_000, nextDraw=dict(render_associations="2"))])
        self.assertEqual("inconclusive", evaluate_candidate(control, [uncertain, clean], control)["upload"])
