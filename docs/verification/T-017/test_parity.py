import json
import unittest
from pathlib import Path
from copy import deepcopy

import verify_run

OLD = Path(__file__).resolve().parent.parent / 'T-016/receipts'


def fixture():
    # Model the rule on an archived equal API pair, omitting T-016 plumbing.
    m = json.loads((OLD / 'ApiParity02/boards/manifest.json').read_bytes())
    m['outcomes'] = {}
    m['samples'] = m['samples'][:392]
    m['comparisons'] = m['comparisons'][:224]
    m['sha256'] = {n: m['sha256'][n] for n in [s['png'] for s in m['samples']] +
                   [p['mask'] for p in m['comparisons']]}
    for s in m['samples']:
        d, = s['draws']
        for copy in d['copies']:
            if not copy['original']:
                copy['original'] = copy['returned'] = 2
                d['observed'][2] += 28
    return m


class EvidenceTest(unittest.TestCase):
    def test_rejects_original_vivo_even_with_recovery(self):
        old = json.loads((OLD / 'Vivof0a3f12f56c0/verified.json').read_bytes())
        self.assertIn(['sequenceRC1R', 'sequenceRC1C', 1], old['differences'])
        with self.assertRaisesRegex(ValueError, 'sequenceRC1R'):
            verify_run.require_clean(old)

    def test_valid_and_invalid_samples(self):
        m = fixture()
        verify_run.validate(m)
        for mutation in ('missing', 'duplicate', 'blank', 'ambiguous', 'format', 'stale', 'restore',
                         'zero', 'mode', 'pose', 'count', 'mask', 'mismatch', 'pair', 'identity', 'bad-id'):
            with self.subTest(mutation):
                bad = deepcopy(m)
                t = bad['samples'][189]
                d = t['draws'][0]
                c = bad['comparisons'][94]
                match mutation:
                    case 'missing': bad['samples'].pop()
                    case 'duplicate': d['id'] = bad['samples'][0]['draws'][0]['id']
                    case 'blank': c.update(comparable=False, problem='blank')
                    case 'ambiguous': t['draws'].append(d)
                    case 'format': t['config'] = 'HARDWARE'
                    case 'stale': bad['sha256'][t['png']] = bad['sha256']['leadRC94R.png']
                    case 'restore': t['restore'] = [None, 3]
                    case 'zero': d['copies'][0]['original'] = 0
                    case 'mode': t['mode'] = 'reference'
                    case 'pose': d['heading'] = 'UP'
                    case 'count': d['observed'][2] -= 28
                    case 'mask': d['copies'][0]['returned'] = 3
                    case 'mismatch': c.update(count=1, sameAs=False)
                    case 'pair': bad['comparisons'][94] = bad['comparisons'][93]
                    case 'identity': d['identity'] = 'run=other mode=visible_shading'
                    case 'bad-id': d['id'] = 0
                with self.assertRaises(ValueError):
                    verify_run.validate(bad)
