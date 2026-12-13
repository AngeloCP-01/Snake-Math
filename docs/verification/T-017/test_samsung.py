import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import Mock, patch

import capture
import compare
import vivo


class SamsungTest(unittest.TestCase):
    def test_vivo_cannot_reuse_the_budget_spent_on_samsung(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            out = root/'receipts'
            out.mkdir()
            vivo.save(out/'samsung-ledger.json',dict(serial=compare.SAMSUNG,activeSeconds=2421))
            with patch.multiple(vivo, OUT=out, LEDGER=out/'vivo-ledger.json',
                                checked_pair=Mock(side_effect=AssertionError('budget reused'))):
                with self.assertRaises(TimeoutError):
                    vivo.main(compare.SERIAL,root/'attempts.json')

    def test_wrap_history_uses_only_the_current_snake_and_separates_nearby_moves(self):
        import wrap_report
        history = {i:0 for i in range(12)}
        history[4] = 1
        self.assertEqual('before',wrap_report.phase(history,3,4))
        self.assertEqual('crossing',wrap_report.phase(history,4,4))
        self.assertEqual('after',wrap_report.phase(history,5,4))
        self.assertEqual('body',wrap_report.phase(history,7,4))
        self.assertEqual('clear',wrap_report.phase(history,8,4))
        del history[6]
        self.assertEqual('unknown',wrap_report.phase(history,8,4))
        self.assertEqual('unknown',wrap_report.phase({},4,4))

    def test_only_two_empty_samsung_sessions_can_be_restarted_in_order(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp)/'samsung-attempts.json'
            rows = vivo.register_series(path)
            reg = vivo.read(path)
            retries = [dict(r, runId=r['runId']+'-r2', replaces=r['runId']) for r in rows[4:]]
            reg['playRetries'] = retries
            for row in rows[4:]:
                folder = path.parent/'receipts'/row['runId']
                folder.mkdir(parents=True)
                manifest = dict(row, serial=compare.SAMSUNG, scenario='ordinary', **capture.pair_hashes('t017'))
                vivo.save(folder/'manifest.json',manifest)
                vivo.save(folder/'attempt.json',dict(manifest, status='captured',
                          manifestSha256=capture.sha256(folder/'manifest.json')))
                vivo.save(folder/'qualification-failure.json',dict(status='failed',error='zero eligible exposure'))
            self.assertEqual(rows[:4]+retries,compare.selected_rows(path,reg))
            for invalid in (retries[:1], retries[::-1], [dict(retries[0],series='other'), retries[1]]):
                with self.assertRaises(ValueError):
                    compare.selected_rows(path,dict(reg,playRetries=invalid))
            with self.assertRaises(ValueError):
                compare.selected_rows(path,dict(reg,serial=compare.SERIAL))
            vivo.save(folder/'qualification-failure.json',dict(status='failed',error='trace corruption'))
            with self.assertRaises(ValueError):
                compare.selected_rows(path,reg)
            vivo.save(folder/'qualification-failure.json',dict(status='failed',error='zero eligible exposure'))
            vivo.save(folder/'metrics-parse-clean.json',dict(eligibleSeconds=1))
            with self.assertRaises(ValueError):
                compare.selected_rows(path,reg)

    def test_sixty_hz_float_format_and_wrong_modes(self):
        self.assertTrue(hasattr(capture,'sixty_hz'))
        for value in ['60.000004', '60.0']:
            self.assertTrue(capture.sixty_hz(['mActiveSfDisplayMode=DisplayMode{vsyncRate='+value+', x=1}']))
        for value in ['120.0', '60.9', '90.0', '']:
            self.assertFalse(capture.sixty_hz(['vsyncRate='+value+',']))

    def test_samsung_series_is_independent(self):
        with TemporaryDirectory() as tmp:
            samsung = Path(tmp)/'samsung-attempts.json'
            rows = vivo.register_series(samsung)
            self.assertEqual('SAMSUNG_SERIAL', vivo.read(samsung)['serial'])
            self.assertEqual(len(rows),6)
            result = compare.compare(samsung)
            self.assertEqual('inconclusive', result['pacing'])
            wrong = samsung.with_name('attempts.json')
            wrong.write_bytes(samsung.read_bytes())
            with self.assertRaises(ValueError):
                compare.compare(wrong)

    def test_fresh_device_can_have_neither_package(self):
        device = vivo.Device('SAMSUNG_SERIAL',lambda: 180)
        device.adb = Mock(return_value='')
        self.assertEqual([None,None],[item['sha256'] for item in device.installed().values()])

    def test_samsung_retains_qualified_pair_and_rechecks_identity(self):
        device = vivo.Device('SAMSUNG_SERIAL',lambda: 180)
        device.adb = Mock(side_effect=['SAMSUNG_SERIAL','SM-A366U'])
        pair = dict(debug=dict(sha256='a'*64),companion=dict(sha256='b'*64))
        device.installed = Mock(return_value=pair)
        self.assertEqual(pair,device.restore(pair))
        device.installed.assert_called()

    def test_only_verified_samsung_may_have_no_companion(self):
        device = vivo.Device('SAMSUNG_SERIAL',lambda: 180)
        def adb(*args):
            if args[:4] == ('shell','pm','list','packages'):
                return 'package:'+vivo.APP
            if args[:3] == ('shell','pm','path'):
                return 'package:/data/app/game/base.apk'
            return 'a'*64
        device.adb = adb
        self.assertIsNone(device.installed()['companion']['sha256'])
        device.serial = vivo.SERIAL
        self.assertEqual('a'*64, device.installed()['companion']['sha256'])


    def test_refresh_cap_restores_missing_and_explicit_settings(self):
        device = vivo.Device('SAMSUNG_SERIAL', lambda:180)
        self.assertTrue(hasattr(device,'set_peak'))
        for original in ('null','120.0'):
            calls = []
            state = [original]
            def adb(*args):
                calls.append(args)
                self.assertEqual(args[:2], ('shell','settings'))
                self.assertEqual(args[3:5], ('system','peak_refresh_rate'))
                if args[2] == 'put':
                    state[0] = args[5]
                elif args[2] == 'delete':
                    state[0] = 'null'
                return state[0]
            device.adb = adb
            device.set_peak('60.0')
            self.assertEqual('60.0',state[0])
            device.set_peak(original)
            self.assertEqual(original,state[0])
            self.assertEqual('get',calls[-1][2])
        device.serial = vivo.SERIAL
        with self.assertRaises(ValueError):
            device.set_peak('60.0')

    def test_timeout_restored_on_exit_without_changing_game_or_companion(self):
        device = vivo.Device('SAMSUNG_SERIAL',lambda: 180)
        device.timeout_before = '120000'
        settings = {'screen_off_timeout':'1800000'}
        def adb(*args):
            if args[0]=='get-serialno':
                return device.serial
            if args[1]=='getprop':
                return 'SM-A366U'
            if args[2]=='put':
                settings[args[4]]=args[5]
            return settings[args[4]]
        device.adb = adb
        pair = {k:dict(sha256='a'*64) for k in vivo.PACKAGES}
        device.installed = Mock(return_value=pair)
        device.restore(pair)
        self.assertEqual('120000',settings['screen_off_timeout'])

    def test_retry_keeps_failed_reference_in_the_same_series(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp)/'samsung-attempts.json'
            rows = vivo.register_series(path)
            failed = rows[3]
            folder = Path(tmp)/'receipts'/failed['runId']
            folder.mkdir(parents=True)
            attempt = dict(serial=compare.SAMSUNG,runId=failed['runId'],mode='reference',status='captured')
            vivo.save(folder/'attempt.json',attempt)
            self.assertTrue(hasattr(vivo,'register_reference_retry'))
            with self.assertRaises(ValueError):
                vivo.register_reference_retry(path)
            vivo.save(folder/'attempt.json',dict(attempt,status='failed'))
            updated = vivo.register_reference_retry(path)
            self.assertEqual(rows[:3],updated[:3])
            self.assertEqual(rows[4:], updated[4:])
            self.assertNotEqual(failed['runId'], updated[3]['runId'])
            self.assertEqual(rows, vivo.read(path)['attempts'])
            self.assertEqual(updated, compare.selected_rows(path,vivo.read(path)))
            altered = vivo.read(path)
            altered['retries'][0]['series']='other'
            with self.assertRaises(ValueError):
                compare.selected_rows(path,altered)
