from pathlib import Path
import sys,unittest
root=Path('docs/verification/T-016')
sys.path.insert(0,str(root))
import vivo
class TestDevice(unittest.TestCase):
    def test_stale_opposite_mode_and_ambiguous_draw(self):
        samples = {n:dict(png=n+'.png') for n in ('leadRC94R','leadRC94C','sequenceRC1R')}
        capture = samples['sequenceRC1R']
        capture.update(previous='leadRC94R',name='sequenceRC1R',valid=True,draws=[dict(sample='sequenceRC1R')])
        hashes = {'leadRC94R.png':'r','leadRC94C.png':'c','sequenceRC1R.png':'c'}
        check = vivo.verify_run.valid_association
        self.assertFalse(check(capture, samples, hashes))
        hashes['sequenceRC1R.png'] = 'fresh'
        self.assertTrue(check(capture, samples, hashes))
        capture['draws'].append(dict(sample='leadRC94C'))
        self.assertFalse(check(capture, samples, hashes))

    def test_deadlines(self):
        self.assertEqual(719,vivo.remaining(1,180,False))
        self.assertLessEqual(vivo.remaining(720,180,False),0)
        self.assertLessEqual(vivo.remaining(600,300,False),0)
        self.assertEqual(179,vivo.remaining(721,180,True))
        self.assertLessEqual(vivo.remaining(900,180,True),0)
    def test_summary(self):
        def log(run): return (root/'receipts'/run/'runner.log').read_text(encoding='utf-8')
        self.assertEqual('passed',vivo.status(log('ApiArchive01'),vivo.OLD))
        self.assertEqual('invalid',vivo.status(log('ApiHistoriesSkip'),vivo.DIAG))
        self.assertEqual('invalid',vivo.status(log('ApiHistoriesRed'),vivo.DIAG))
        self.assertEqual('invalid',vivo.status(log('ApiArchive01'),vivo.DIAG))
        self.assertEqual('invalid',vivo.status(log('ApiSuite01'),vivo.OLD))
        self.assertEqual('invalid',vivo.status('',vivo.OLD))
        bad=log('ApiHistoriesRed').replace(vivo.DIAG,vivo.OLD).replace('Missing target','Pixel mismatch at width=268.0.dp')
        self.assertEqual('pixel mismatch',vivo.status(bad,vivo.OLD))

from unittest.mock import patch
import json
import subprocess
from tempfile import TemporaryDirectory

class RecoveryTest(unittest.TestCase):
    def simulate(self, disconnect=False):
        with TemporaryDirectory() as tmp:
            base=Path(tmp)/'T-016'
            out=base/'receipts'
            out.mkdir(parents=True)
            (base/'local').mkdir()
            pairs=[]
            for label in ('T-015','T-016'):
                folder=base.parent/label/'receipts'
                folder.mkdir(parents=True,exist_ok=True)
                pair={}
                for key in vivo.PACKAGES:
                    p=folder/(key+'.apk')
                    p.write_bytes((label+key).encode())
                    pair[key]=dict(path=str(p),sha256=vivo.sha(p))
                (folder/'apk-identities.json').write_text(json.dumps(dict(variants=pair)))
                pairs.append(pair)
            old,new=pairs
            (out/'api34-qualification.json').write_text(json.dumps(dict(variants=new,verified=dict(invalid=[]))))
            state=old.copy()
            events=[]
            def fake(cmd,**kwargs):
                nonlocal disconnect
                args=cmd[3:]
                self.assertEqual(cmd[:3],['adb','-s',vivo.SERIAL])
                self.assertTrue(0 < kwargs['timeout'] <= 530)
                reply=''
                if args[0]=='get-state': reply='device'
                elif args[0]=='get-serialno': reply=vivo.SERIAL
                elif args[:2]==['shell','getprop']:
                    reply={'ro.product.model':'V2430','ro.product.manufacturer':'vivo','ro.build.version.sdk':'35'}[args[2]]
                elif args[:3]==['shell','pm','path']:
                    key=next(k for k,p in vivo.PACKAGES.items() if p==args[3])
                    reply='package:/data/app/'+key+'/base.apk'
                elif args[:2]==['shell','sha256sum']: reply=state[args[2].split('/')[-2]]['sha256']
                elif args[0]=='install':
                    self.assertEqual(args[1],'-r')
                    path=Path(args[2])
                    key=path.stem
                    if disconnect and args[2]==old[key]['path']:
                        disconnect=False
                        events.append('disconnect')
                        raise RuntimeError('offline')
                    state[key]=dict(path=args[2],sha256=vivo.sha(path))
                    reply='Success'
                    if state==old: events.append('restored')
                elif args[:3]==['shell','am','instrument']:
                    method=vivo.DIAG if 'parityRunId' in args else vivo.OLD
                    reply=(root/'receipts/ApiArchive01/runner.log').read_text().replace(vivo.OLD,method)
                elif args[0]=='exec-out': events.append('transfer')
                else: raise AssertionError(args)
                return subprocess.CompletedProcess(cmd,0,reply.encode(),b'')
            def offline(run,path):
                events.append('offline')
                return dict(manifestSHA256='fake',pngs=621)
            with patch.multiple(vivo,ROOT=base,OUT=out,LEDGER=out/'ledger.json'), \
                    patch.object(vivo.subprocess,'run',fake), patch.object(vivo.verify_run,'unpack',offline), \
                    patch('builtins.print'),patch.object(vivo.time,'sleep'):
                vivo.main()
            self.assertEqual(state,old)
            self.assertTrue(vivo.read(out/'ledger.json')['attempts'][0]['restored'])
            return events

    def test_restore_before_offline_verification(self):
        self.assertEqual(['transfer','restored','offline'], self.simulate())

    def test_temporary_disconnect_during_restoration(self):
        self.assertEqual(['transfer','disconnect','restored','offline'], self.simulate(True))

if __name__=='__main__': unittest.main()
