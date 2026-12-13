"""Verify one board-only archive and emit indexes. Run on the host, never during drawing."""
import hashlib
import json
from pathlib import Path
import re
import struct
import sys
import tarfile

HERE = Path(__file__).resolve().parent


def unpack(run, archive):
    assert re.fullmatch('[A-Za-z0-9]{1,32}', run)
    out = HERE / 'receipts' / run / 'boards'
    out.mkdir()
    with tarfile.open(archive, 'r:') as tar:
        for item in tar:
            if item.isdir() and item.name.rstrip('/') == run:
                continue
            if not item.isfile() or not re.fullmatch(run + r'/(manifest\.json|[a-zA-Z0-9]+\.png)', item.name):
                raise ValueError(item.name)
            with (out / Path(item.name).name).open('xb') as dest:
                dest.write(tar.extractfile(item).read())
    return verify(run)


def valid_association(sample, samples, hashes):
    draws = sample['draws']
    if not sample['valid'] or len(draws) != 1 or draws[0]['sample'] != sample['name']:
        return False
    previous = sample.get('previous')
    if previous:
        for mode in 'RC':
            prior = samples[previous[:-1]+mode]
            if hashes[prior['png']] == hashes[sample['png']]:
                return False
    return True


def verify(run):
    out = HERE / 'receipts' / run
    folder = out / 'boards'
    m = json.loads((folder / 'manifest.json').read_bytes())
    assert m['runId'] == run
    assert {f.name for f in folder.iterdir()} == set(m['sha256']) | {'manifest.json'}
    sizes = {}
    for name, sha in m['sha256'].items():
        data = (folder / name).read_bytes()
        assert hashlib.sha256(data).hexdigest() == sha and data.startswith(b'\x89PNG\r\n\x1a\n')
        sizes[name] = list(struct.unpack('>II', data[16:24]))
    samples = {s['name']:s for s in m['samples']}
    assert len(samples) == len(m['samples'])
    ids = set()
    invalid = []
    rows = ['|Sample|Mode|Draw IDs|Restore|Skipped copies (x,y,mask)|Valid|',
            '|---|---|---|---|---|---|']
    for name, s in samples.items():
        draws = s['draws']
        valid = valid_association(s, samples, m['sha256'])
        if not valid:
            invalid.append(name)
        assert s['size'] == sizes[s['png']]
        skips = []
        for d in draws:
            assert d['id'] not in ids and d['countsMatch']
            ids.add(d['id'])
            if valid:
                assert d['identity'] == 'run=test-shading mode=' + s['mode']
                assert d['head'] == s['ordinal'] and d['phase'] == s['phase']
                assert d['size'] == s['size'] and d['apples'] == [[6, 8]]
            assert d['observed'] == [len(d['copies'])] + [
                28 * sum(bool(c['returned'] & bit) for c in d['copies']) for bit in (1, 2)]
            for c in d['copies']:
                rest = s.get('restore')
                bits = rest[1] if rest and rest[0] in (None, c['offset']) else 0
                if valid:
                    assert c['returned'] == c['original'] | bits
                if d['identity'].endswith(' mode=reference'):
                    assert c['returned'] == c['original'] == 3
                if c['returned'] != 3:
                    skips.append([*c['offset'], 3 ^ c['returned']])
        rows.append(f"|[{name}](boards/{s['png']})|{s['mode']}|{[d['id'] for d in draws]}|"
                    f"{s.get('restore') or '-'}|{skips or '-'}|{valid}|")
    rows += ['', '|Boards|sameAs|Count|Bounds|First x,y,ARGB,ARGB|Mask or problem|','|---|---|---|---|---|---|']
    pairs = {}
    different = []
    for c in m['comparisons']:
        a,b = c['a'],c['b']
        assert a in samples and b in samples
        pairs[a,b] = c
        if c['comparable']:
            assert c['sameAs'] == (c['count'] == 0)
            assert sizes[c['mask']] == samples[a]['size'] == samples[b]['size']
        if (a != samples[b].get('previous') and not c['sameAs']) or not c['comparable']:
            different.append([a,b,c['count']])
        mask = f"[mask](boards/{c['mask']})" if c.get('mask') else c.get('problem')
        rows.append(f"|{a} / {b}|{c['sameAs']}|{c['count']}|{c.get('bounds')}|{c.get('first')}|{mask}|")
    targets = []
    for history in ('sequence','isolated'):
        for order in ('RC','CR'):
            target = [history+order+str(i)+k for i in (1,2) for k in order]
            assert [n for n in samples if n in target] == target
            for n in target:
                s = samples[n]
                assert s['ordinal'] == 50 and s['phase'] == 0 and s['widthDp'] == 268
                prev = samples[s['previous']]
                assert prev['ordinal'] == 41 and prev['phase'] == 1 and (prev['name'],n) in pairs
                assert (n[:-1]+'R', n[:-1]+'C') in pairs
            targets.extend(target)
    (out/'index.md').write_text('\n'.join(rows)+'\n', encoding='utf-8')
    outcomes = m['outcomes'].copy()
    for history in ('sequence','isolated'):
        relevant = [n for n in samples if n.startswith(history)]
        if any(n in invalid or samples[n].get('previous') in invalid for n in relevant) or any(
                not c['comparable'] for (a,b),c in pairs.items() if a in relevant or b in relevant):
            outcomes[history] = 'inconclusive (invalid or unsupported control)'
    result = dict(run=run, pngs=len(sizes), samples=len(samples), draws=len(ids), targets=len(targets),
                  comparisons=len(pairs), differences=different, invalid=invalid, outcomes=outcomes,
                  manifestSHA256=hashlib.sha256((folder/'manifest.json').read_bytes()).hexdigest())
    (out/'verified.json').write_text(json.dumps(result,indent=2)+'\n')
    print(str(result)[:1200])
    return result


if __name__ == '__main__':
    if len(sys.argv) == 3:
        unpack(sys.argv[1], sys.argv[2])
    else:
        verify(sys.argv[1])
