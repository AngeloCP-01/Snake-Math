import subprocess
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
import vivo


class SafetyTest(unittest.TestCase):
    def test_budget_is_cumulative_and_reserves_play_and_restoration(self):
        self.assertEqual(1800, vivo.remaining(0,180,False))
        self.assertEqual(0, vivo.remaining(1800,180,False))
        self.assertEqual(0, vivo.remaining(1680,300,False))
        self.assertEqual(720, vivo.remaining(1800,180,False,play=True))
        self.assertEqual(0, vivo.remaining(2520,180,False,play=True))
        self.assertEqual(180, vivo.remaining(2520,180,True))
        self.assertEqual(0, vivo.remaining(2700,180,True))

    def test_skipped_or_failed_methods_never_count(self):
        root = Path(__file__).parent.parent/'T-016/receipts'
        def log(run):
            return (root/run/'runner.log').read_text(encoding='utf8')
        self.assertEqual('passed', vivo.status(log('ApiArchive01'), vivo.OLD))
        for run in ('ApiHistoriesSkip', 'ApiHistoriesRed', 'ApiSuite01'):
            self.assertEqual('invalid', vivo.status(log(run), 'diagnoseVisibleShadingParity'))
        self.assertEqual('invalid', vivo.status(log('ApiArchive01').replace('CODE: 0','CODE: -4'), vivo.OLD))

    def test_command_must_fit_before_start(self):
        self.assertTrue(hasattr(vivo, 'Device'))
        device = vivo.Device(vivo.SERIAL, lambda: 7)
        with patch.object(subprocess, 'run') as run, self.assertRaises(TimeoutError):
            device.adb('get-state',limit=8)
        run.assert_not_called()

    def test_disconnect_during_restoration_rechecks_identity_and_both_hashes(self):
        self.assertTrue(hasattr(vivo, 'Device'))
        events = []
        with TemporaryDirectory() as tmp:
            old = {}
            state = {k:'0'*64 for k in vivo.PACKAGES}
            for k in state:
                file = Path(tmp)/(k+'.apk')
                file.write_bytes(k.encode())
                old[k] = dict(path=str(file),sha256=vivo.sha(file))
            def fake(cmd, **kwargs):
                self.assertEqual(['adb','-s',vivo.SERIAL],cmd[:3])
                args = cmd[3:]
                if args[0]=='get-serialno':
                    events.append('identity')
                    reply = vivo.SERIAL
                elif args[:2]==['shell','getprop']:
                    reply='V2430'
                elif args[:3]==['shell','pm','path']:
                    k = next(k for k,v in vivo.PACKAGES.items() if v==args[3])
                    reply='package:/data/app/'+k+'/base.apk'
                elif args[:2]==['shell','sha256sum']:
                    key=args[2].split('/')[-2]
                    events.append('hash '+key)
                    reply=state[key]
                elif args[:2]==['install','-r']:
                    k=Path(args[2]).stem
                    if k=='companion' and 'disconnect' not in events:
                        events.append('disconnect')
                        raise RuntimeError('offline')
                    state[k]=vivo.sha(args[2])
                    events.append('install '+k)
                    reply='Success'
                else:
                    raise AssertionError(args)
                return subprocess.CompletedProcess(cmd,0,reply.encode(),b'')
            device = vivo.Device(vivo.SERIAL, lambda: 180)
            with patch.object(subprocess,'run',fake), patch.object(vivo.time,'sleep'):
                device.restore(old)
            self.assertEqual(state,{k:v['sha256'] for k,v in old.items()})
            self.assertEqual('identity',events[events.index('disconnect')+1])
            self.assertEqual(['hash debug','hash companion'],events[-2:])

    def test_incomplete_qualification_cannot_touch_device(self):
        self.assertTrue(hasattr(vivo, 'qualified'))
        with self.assertRaises(ValueError):
            vivo.qualified(dict(status='passed', variants={}, verified={'invalid':[]}), {})

    def test_same_writer_keeps_prior_time_and_never_reuses_attempt_ids(self):
        self.assertTrue(hasattr(vivo, 'register_series'))
        with TemporaryDirectory() as tmp:
            register = Path(tmp)/'attempts.json'
            first = vivo.register_series(register)
            second = vivo.register_series(register)
            self.assertEqual(12,len(vivo.read(register)['attempts']))
            self.assertEqual(12,len({r['runId'] for r in first+second}))
            self.assertEqual('candidate-restored',second[3]['role'])
            self.assertEqual('play-reference',second[4]['role'])

    def test_incomplete_or_skipped_native_suite_cannot_qualify(self):
        from qualify import suite_result
        old = Path(__file__).parent.parent/'T-016/receipts/ApiSuite02/runner.log'
        with self.assertRaises(ValueError):
            suite_result(old.read_text(encoding='utf8'))


    def test_failed_log_after_install_stops_sampling_but_allows_restoration(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root/'receipts'
            out.mkdir()
            register = root/'attempts.json'
            device = unittest.mock.Mock(reserve=180)
            events = []
            def write(path, ledger):
                if events:
                    raise OSError('disk full')
            def switch(pair, initial):
                events.append('install')
                device.event('installed')
            def restore(original):
                device.event('command')
                events.append('restore')
            def create(serial,left,event):
                device.event = event
                return device
            device.switch.side_effect = switch
            device.restore.side_effect = restore
            with patch.multiple(vivo, OUT=out, LEDGER=out/'ledger.json', save=write,
                                checked_pair=lambda:{}, qualified=lambda *a:None,
                                context=lambda *a:None, read=lambda *a:{},
                                originals=lambda *a:{'debug':{},'companion':{}}, Device=create), \
                    patch('builtins.print'), self.assertRaises(OSError):
                vivo.main(vivo.SERIAL,register)
            device.instrument.assert_not_called()
            self.assertEqual(['install','restore'], events)

    def test_register_rejects_wrong_serial_before_reading_metrics(self):
        from compare import compare
        with TemporaryDirectory() as tmp:
            path = Path(tmp)/'attempts.json'
            vivo.register_series(path)
            vivo.save(path,dict(vivo.read(path),serial='wrong'))
            with self.assertRaises(ValueError):
                compare(path)


    def test_smoke_retry_must_bind_to_native_run_and_role(self):
        self.assertTrue(hasattr(vivo,'smoke_id'))
        report = dict(run='Api17A02',smokes={'Api17A02Ref2':{},'Api17A02Cull':{},'Api17A02Input':{}})
        self.assertEqual('Api17A02Ref2', vivo.smoke_id(report,'Ref'))
        for other in ('Api17A01Ref','Api17A02Ref3','Api17A02Ref2/../x'):
            with self.assertRaises(ValueError):
                vivo.smoke_id(dict(report,smokes={**report['smokes'],other:{}}),'Ref')
