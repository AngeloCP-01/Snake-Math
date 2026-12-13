import unittest

from compare import evaluate_candidate, matched_down, upload_signature


class ComparisonTest(unittest.TestCase):
    def test_exposure_alone_cannot_qualify_missing_or_wrong_shading(self):
        import compare
        good = dict(eligibleSeconds=101, matchedDown=dict(qualified=True, seconds=25),
                    mode="visible_shading", exposureByStratumSeconds={"DOWN:turn:head_crossing":1,
                    "LEFT:straight:head_crossing":1, compare.DOWN:25},
                    shading=dict(a=112, f=84, m=112, fs=28, ms=0, draws=1, missingDraws=0))
        self.assertTrue(compare.qualify(good))
        for change in (dict(eligibleSeconds=99), dict(shading={}), dict(mode="reference"),
                       dict(shading=dict(good['shading'], f=112, fs=0)),
                       dict(matchedDown=dict(qualified=True, seconds=24))):
            with self.subTest(change=change):
                self.assertFalse(compare.qualify(dict(good, **change)))

    def test_real_turns_take_equal_chronological_counts_in_matching_bands_only(self):
        import compare
        def turn(length, depth, time):
            return dict(length=length, queueDepth=depth, recognitionNs=time,
                        recognitionToAcceptance=time, acceptanceToPlan=100-time,
                        recognitionToDisplay=200)
        a = [turn(24, 0, 20), turn(19, 0, 10), turn(25, 1, 40), turn(32, 0, 50)]
        b = [turn(19, 0, 30), turn(25, 0, 35), turn(31, 1, 38)]
        self.assertTrue(hasattr(compare, 'match_turns'))
        result = compare.match_turns(a, b)
        self.assertFalse(result['qualified'])
        self.assertEqual([10,40], [t['recognitionNs'] for t in result['reference']['matched']])
        self.assertEqual(4, len(result['reference']['eligible']))
        self.assertEqual(.0001, result['reference']['timing']['recognitionToPlan']['p95Ms'])
        self.assertTrue(compare.match_turns(a*5,b*5)['qualified'])

    def test_rejects_unregistered_pair_and_reordered_runs(self):
        import compare
        self.assertTrue(hasattr(compare, 'validate_series'))
        rows = [dict(runId=f't017-aaaaaaaaaaaa-{i}', role=role, mode=mode, series='aaaaaaaaaaaa',pair='t017')
                for i,(role,mode) in enumerate(compare.ROLES,1)]
        compare.validate_series(rows)
        for wrong in (rows[::-1], rows[:-1], [*rows[:-1], dict(rows[-1], series='b')],
                      [*rows[:-1], dict(rows[-1], runId='t017-bbbbbbbbbbbb-6')],
                      [*rows[:-1], dict(rows[-1], pair='t015')]):
            with self.assertRaises(ValueError):
                compare.validate_series(wrong)
        with self.assertRaises(ValueError):
            compare.check_build(dict(mode='visible_shading',pair='t017', appSha256='old', companionSha256='old'),
                                dict(appSha256='new',companionSha256='new'))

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

    def test_absent_phone_reports_inconclusive_without_a_registered_series(self):
        import compare
        import json
        from pathlib import Path
        from tempfile import TemporaryDirectory
        with TemporaryDirectory() as tmp:
            register = Path(tmp)/'attempts.json'
            register.write_text(json.dumps(dict(serial=compare.SERIAL,attempts=[])))
            result = compare.compare(register)
            self.assertEqual("inconclusive", result["pacing"])
            self.assertEqual("inconclusive", result["upload"])
            self.assertFalse(result["turns"]["qualified"])
