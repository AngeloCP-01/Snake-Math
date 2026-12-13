import copy
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from types import SimpleNamespace
from unittest.mock import patch


def write_effort(root):
    (root/'effort.json').write_text(json.dumps(dict(started_utc=c.historical.utc())))

spec = importlib.util.spec_from_file_location('t011_collect', Path(__file__).with_name('collect.py'))
c = importlib.util.module_from_spec(spec)
spec.loader.exec_module(c)


def sample(length=6):
    return dict(case='short_frames' if length == 6 else 'long_frames', run_id='fresh',
                freshness=dict(absence_confirmed=True, one_writer=True, start_run_id='fresh', final_present=True),
                readiness=dict(running=True, foreground=True, initial_length=length),
                health_before=True, health_after=True,
                fixture=dict(columns=12, rows=16, initialLength=length, finalLength=length+1,
                             tickMillis=240, committedMoves=160, elapsedMillis=60000),
                instrumentation=dict(passed=True, exit_code=0, timed_out=False),
                screenshot=dict(valid=True), counters=dict(valid=True, app_pid=123, reset_epoch_ns=2000),
                counter_reset=dict(app_pid=123, before_epoch_ns=1000, after_epoch_ns=2000),
                controls=dict(serial='emulator-5554', api=34, dimensions='1080x2400', refresh=60,
                              build='debug', seed=9, route='classicCycle', warmup_seconds=3,
                              window_seconds=30, probes='gfxinfo-only', initialLength=length),
                observed_controls=dict(dimensions='1080x2400', refresh=60, density='420', font_scale='1.0'),
                window_growth=dict(start_length=length, end_length=length+1, start_commits=10, end_commits=100),
                frames=dict(valid_count=40, p50_ms=100., p95_ms=150.), window_valid=True)


class CollectionTest(unittest.TestCase):
    def test_finalization_cannot_erase_interleaved_reservation(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            write_effort(root)
            (root/'setup.json').write_text(json.dumps(dict(initial_host_usable=True, serial='phone')))
            original_save = c.historical.save
            entered = False
            blocked = False
            def interleaved_save(path, value):
                nonlocal entered, blocked
                if path.name == 'attempts.json' and not entered and value['cases']['short_frames'][0]['outcome'] == 'ended':
                    entered = True
                    try: c.reserve_attempt('short_frames', 'after', root/'attempts.json')
                    except FileExistsError: blocked = True
                original_save(path, value)
            def fake_collector(*args):
                target=root/args[-1]['directory'];target.mkdir(parents=True)
                return SimpleNamespace(directory=target,receipt={},collect=lambda:dict(health_before=True,health_after=True))
            argv=['collect.py','--adb',str(root/'adb.exe'),'--serial','phone','--case','short_frames','--phase','before','--output',str(root)]
            with patch.object(c,'__file__',str(root/'collect.py')), patch.object(sys,'argv',argv), \
                    patch.object(c,'Collector',side_effect=fake_collector), patch.object(c.historical,'save',side_effect=interleaved_save):
                c.main()
            if blocked: c.reserve_attempt('short_frames','after',root/'attempts.json')
            entries=json.loads((root/'attempts.json').read_text())['cases']['short_frames']
            self.assertEqual(2,len(entries))
            self.assertEqual('ended',entries[0]['outcome'])
            self.assertEqual(2,entries[1]['attempt'])

    def test_malformed_metadata_returns_invalid_instead_of_throwing(self):
        for fixture in (None, [], 'bad', dict(sample()['fixture'],elapsedMillis='60000'),
                        dict(sample()['fixture'],initialLength='6')):
            receipt=sample();receipt['fixture']=fixture
            try: result=c.validate_playback(receipt,{})
            except (TypeError,AttributeError): result={}
            self.assertIn('window_valid',result,'Malformed JSON must retain an explicit invalid result')
            self.assertFalse(result['window_valid'])
            self.assertFalse(result['fixture_passed'])

    def test_live_host_drift_and_unknown_window_growth_refuse_comparison(self):
        for key,value in [('dimensions','other'),('refresh',90),('density','560'),('font_scale','2.0')]:
            before,after=sample(96),sample(96);after['frames']['p50_ms']=80
            after['observed_controls'][key]=value
            self.assertFalse(c.compare_windows(before,after)['accepted'],key)

    def test_artifact_processing_failure_still_saves_invalid_receipt(self):
        class FakeCollector(c.Collector):
            def health(self, stage): return True
            def provenance(self): pass
            def playback(self): pass
            def finish_instrumentation(self): pass
            def pull_final_fixture(self): pass
        with tempfile.TemporaryDirectory() as directory:
            collector=object.__new__(FakeCollector)
            collector.directory=Path(directory)
            collector.receipt=sample()
            collector.receipt['counters'].update(path=str(Path(directory)/'missing'),app_pid=1)
            try: collector.collect()
            except OSError: pass
            target=Path(directory)/'receipt.json'
            self.assertTrue(target.exists(),'Artifact failure must not abandon final receipt')
            self.assertFalse(json.loads(target.read_text())['window_valid'])

    def test_provenance_uses_live_settings_instead_of_setup_snapshot(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            (root/'setup.json').write_text(json.dumps(dict(dimensions='old',refresh=60,density='old',font_scale='1.0')))
            commands=[]
            for name,text in [('size','Physical size: 1440x3120'),('density','Physical density: 560'),
                              ('font-scale','2.0'),('display','mActiveSfDisplayMode=DisplayMode{id=0, width=1440, height=3120, refreshRate=90.0}')]:
                target=root/name;target.write_text(text)
                commands.append(dict(name=name,stdout_path=str(target),exit_code=0,timed_out=False))
            collector=object.__new__(c.Collector)
            collector.output=root;collector.serial='phone';collector.case_id='long_frames';collector.receipt={'commands':commands}
            with patch.object(c.historical.Collector,'provenance',lambda self:None): collector.provenance()
            self.assertEqual('2.0',collector.receipt.get('observed_controls',{}).get('font_scale'))
            self.assertEqual(90.,collector.receipt['observed_controls']['refresh'])
        for key in ('observed_controls','window_growth'):
            before,after=sample(96),sample(96);after['frames']['p50_ms']=80
            before.pop(key);after.pop(key)
            self.assertFalse(c.compare_windows(before,after)['accepted'],key)

    def test_cpu_fallback_is_sampled_bounded_and_separate_from_frames(self):
        with tempfile.TemporaryDirectory() as directory:
            commands = []
            def command(name, argv, timeout=10):
                commands.append((name, argv, timeout))
                path = Path(directory)/name
                path.write_bytes(b'profile start --sampling' if name == 'cpu-profile-help' else b'trace bytes')
                if name == 'cpu-profile-pull': Path(argv[-1]).write_bytes(b'trace bytes')
                # API34 am help returns 255 despite printing complete syntax.
                return SimpleNamespace(ok=name != 'cpu-profile-help', stdout_path=path)
            waits = []
            fake = SimpleNamespace(case_id='long_cpu', receipt={'run_id':'one'}, command=command,
                                   sleep=waits.append, directory=Path(directory),
                                   text=lambda result: result.stdout_path.read_text())
            c.Collector.trace_start(fake, 30)
            self.assertTrue(fake.receipt['profiler']['exported'])
            self.assertIn(('cpu-profile-start', ['shell','am','profile','start','--sampling','1000',
                                                c.historical.APP,'/data/local/tmp/t011-one.trace'], 10), commands)
            self.assertEqual([10], waits)
            self.assertIn(('cpu-profile-stop',['shell','am','profile','stop',c.historical.APP],10),commands)

    def test_recent_frames_exclude_flagged_invalid_and_other_pid_rows(self):
        text = '''** Graphics info for pid 123 [com.acp.snakemath] **
Total frames rendered: 4
Stats since: 1000000ns
Janky frames: 2 (50%)
50th percentile: 10ms
95th percentile: 20ms
HISTOGRAM: 10ms=2 20ms=2
---PROFILEDATA---
Flags,IntendedVsync,FrameCompleted,
0,1000000,11000000,
1,1000000,91000000,
0,12000000,10000000,
0,1000000,21000000,
0,1000,990000000,
---PROFILEDATA---
** Graphics info for pid 999 [another.app] **
---PROFILEDATA---
Flags,IntendedVsync,FrameCompleted,
0,1000000,900000000,
---PROFILEDATA---'''
        result = c.summarize_frames(text, 123)
        self.assertEqual(2, result['valid_count'])
        self.assertEqual(15., result['p50_ms'])

    def test_active_cap_refuses_new_attempt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root/'effort.json').write_text(json.dumps(dict(started_utc='2000-01-01T00:00:00Z', cap_active_minutes=120)))
            with self.assertRaises(RuntimeError):
                c.reserve_attempt('long_cpu', 'diagnostic', root/'attempts.json')

    def test_timeout_retains_emitted_bytes(self):
        with tempfile.TemporaryDirectory() as directory:
            result = c.run_bounded([sys.executable, '-u', '-c',
                                   'import time; print("emitted"); time.sleep(5)'], .15, Path(directory)/'command')
            self.assertTrue(result.get('timed_out'))
            self.assertIn(b'emitted', Path(result['stdout_path']).read_bytes())

    def test_reservation_consumes_precheck_failure_and_refuses_four(self):
        with tempfile.TemporaryDirectory() as directory:
            ledger = Path(directory)/'attempts.json'
            write_effort(Path(directory))
            for number in (1, 2, 3):
                self.assertEqual(number, c.reserve_attempt('short_frames', 'before', ledger).get('attempt'))
            with self.assertRaises(RuntimeError):
                c.reserve_attempt('short_frames', 'after', ledger)
            self.assertEqual(1, c.reserve_attempt('long_frames', 'before', ledger)['attempt'])

    def test_interrupted_write_preserves_prior_receipts(self):
        with tempfile.TemporaryDirectory() as directory:
            ledger = Path(directory)/'attempts.json'
            write_effort(Path(directory))
            c.reserve_attempt('long_cpu', 'diagnostic', ledger)
            self.assertTrue(ledger.exists())
            original = ledger.read_bytes()
            with patch.object(c.historical.os, 'replace', side_effect=OSError('interrupted')):
                with self.assertRaises(OSError):
                    c.reserve_attempt('long_cpu', 'diagnostic', ledger)
            self.assertEqual(original, ledger.read_bytes())

    def test_unknown_case_cannot_allocate(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):
                c.reserve_attempt('fifth_case', 'before', Path(directory)/'attempts.json')

    def test_failed_screenshot_keeps_movement_window_without_fixture_pass(self):
        receipt = sample()
        receipt['screenshot']['valid'] = False
        receipt['instrumentation']['passed'] = False
        result = c.validate_playback(receipt, {})
        self.assertTrue(result.get('window_valid'))
        self.assertFalse(result.get('fixture_passed'))

    def test_stale_metadata_and_wrong_lengths_fail(self):
        for mutation in ('stale', 'wrong_start', 'wrong_final', 'not_absent', 'multiple_writers', 'no_commits', 'final_run_id'):
            r = sample()
            if mutation == 'stale': r['freshness']['start_run_id'] = 'old'
            if mutation == 'wrong_start': r['fixture']['initialLength'] = 3
            if mutation == 'wrong_final': r['fixture']['finalLength'] = 2
            if mutation == 'not_absent': r['freshness']['absence_confirmed'] = False
            if mutation == 'multiple_writers': r['freshness']['one_writer'] = False
            if mutation == 'no_commits': r['fixture']['committedMoves'] = 0
            if mutation == 'final_run_id': r['fixture']['runId'] = 'old'
            with self.subTest(mutation=mutation):
                self.assertFalse(c.validate_playback(r, {}).get('window_valid'))

    def test_valid_fixture_is_accepted(self):
        result = c.validate_playback(sample(96), {})
        self.assertTrue(result.get('window_valid'))
        self.assertTrue(result.get('fixture_passed'))

    def test_comparison_rejects_controls_and_three_cell_substitution(self):
        for key, value in [('serial', 'other'), ('initialLength', 3), ('seed', 10),
                           ('probes', 'cpu-sampling'), ('refresh', 90), ('window_seconds', 20)]:
            before, after = sample(), sample()
            after['controls'][key] = value
            with self.subTest(key=key):
                self.assertFalse(c.compare_windows(before, after).get('accepted'))
        before, after = sample(), sample()
        before['controls']['initialLength'] = after['controls']['initialLength'] = 3
        self.assertFalse(c.compare_windows(before, after).get('accepted'))

    def test_comparison_requires_30_valid_frames_and_valid_windows(self):
        for key in ('frames', 'window_valid'):
            before, after = sample(96), sample(96)
            if key == 'frames': after['frames']['valid_count'] = 29
            else: after['window_valid'] = False
            self.assertFalse(c.compare_windows(before, after).get('accepted'))

    def test_growth_cannot_masquerade_as_optimization(self):
        before, after = sample(96), sample(96)
        after['fixture']['finalLength'] = 96
        self.assertFalse(c.compare_windows(before, after).get('accepted'))

    def test_exact_long_and_short_boundaries(self):
        for length, after_ms, expected in [(96, 90., True), (96, 90.01, False),
                                           (6, 110., True), (6, 110.01, False)]:
            before, after = sample(length), sample(length)
            after['frames']['p50_ms'] = after_ms
            self.assertEqual(expected, c.compare_windows(before, after)['accepted'])


if __name__ == '__main__':
    unittest.main()
